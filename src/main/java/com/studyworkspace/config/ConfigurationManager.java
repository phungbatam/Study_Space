package com.studyworkspace.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class ConfigurationManager implements AutoCloseable {
    public static final int SCHEMA_VERSION = ConfigurationMigration.CURRENT_VERSION;

    private static final String DEFAULT_PROFILE = "default";
    private static final String SETTINGS_FILE = "settings.json";
    private static final String KEYBINDINGS_FILE = "keybindings.json";
    private static final String ACTIVE_PROFILE_FILE = "active-profile.txt";
    private static final String PROFILES_DIR = "profiles";
    private static final String PLUGINS_DIR = "plugins";

    private final Path baseDir;
    private final ConfigurationRegistry registry;
    private final ConfigurationValidator validator = new ConfigurationValidator();
    private final ConfigurationMigration migration = new ConfigurationMigration();
    private final ConfigurationProfileManager profileManager;
    private final List<ConfigurationLegacyBridge> legacyBridges =
            new CopyOnWriteArrayList<ConfigurationLegacyBridge>();
    private final List<Consumer<ConfigurationSnapshot>> listeners =
            new CopyOnWriteArrayList<Consumer<ConfigurationSnapshot>>();
    private final Object lock = new Object();

    private volatile Map<String, Object> values = new LinkedHashMap<String, Object>();
    private volatile Map<String, String> keybindings = new LinkedHashMap<String, String>();
    private volatile List<ConfigError> loadErrors = new ArrayList<ConfigError>();
    private volatile String activeProfile = DEFAULT_PROFILE;
    private volatile boolean dirty;
    private volatile String lastAppliedSignature = "";

    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> pendingSave;
    private ConfigurationWatcher watcher;

    public ConfigurationManager(Path baseDir) {
        this(baseDir, ConfigurationRegistry.createDefault());
    }

    public ConfigurationManager(Path baseDir, ConfigurationRegistry registry) {
        this.baseDir = baseDir.toAbsolutePath().normalize();
        this.registry = registry;
        this.profileManager = new ConfigurationProfileManager(this);
        ensureDirectories();
    }

    public ConfigurationRegistry registry() {
        return registry;
    }

    public ConfigurationProfileManager profiles() {
        return profileManager;
    }

    public Path configDir() {
        return baseDir;
    }

    public Path settingsPath() {
        return baseDir.resolve(SETTINGS_FILE);
    }

    public Path keybindingsPath() {
        return baseDir.resolve(KEYBINDINGS_FILE);
    }

    public Path profilesDir() {
        return baseDir.resolve(PROFILES_DIR);
    }

    public Path pluginsDir() {
        return baseDir.resolve(PLUGINS_DIR);
    }

    public Path activeProfilePath() {
        return baseDir.resolve(ACTIVE_PROFILE_FILE);
    }

    public Path profilePath(String id) {
        return profilesDir().resolve(id + ".json");
    }

    public Path activeFilePath() {
        return isDefaultProfile() ? settingsPath() : profilePath(activeProfile);
    }

    public String activeProfile() {
        return activeProfile;
    }

    public boolean isDefaultProfile() {
        return DEFAULT_PROFILE.equals(activeProfile);
    }

    public void addLegacyBridge(ConfigurationLegacyBridge bridge) {
        if (bridge != null && !legacyBridges.contains(bridge)) {
            legacyBridges.add(bridge);
        }
    }

    public void addListener(Consumer<ConfigurationSnapshot> listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(Consumer<ConfigurationSnapshot> listener) {
        listeners.remove(listener);
    }

    public void load() {
        synchronized (lock) {
            ensureDirectories();
            activeProfile = readActiveProfile();
            if (!isDefaultProfile() && !Files.isRegularFile(profilePath(activeProfile))) {
                activeProfile = DEFAULT_PROFILE;
                writeActiveProfile();
            }
            loadActive(true);
        }
        notifyListeners();
    }

    public void reload() {
        String before = lastAppliedSignature;
        synchronized (lock) {
            loadActive(false);
        }
        String after = signature();
        if (!after.equals(before)) {
            lastAppliedSignature = after;
            notifyListeners();
        }
    }

    public void save() {
        synchronized (lock) {
            saveLocked();
        }
    }

    public void flush() {
        synchronized (lock) {
            if (pendingSave != null) {
                pendingSave.cancel(false);
                pendingSave = null;
            }
            if (dirty) {
                saveLocked();
            }
        }
    }

    public ConfigurationSnapshot snapshot() {
        return new ConfigurationSnapshot(values, keybindings, loadErrors, activeProfile, baseDir,
                activeFilePath(), SCHEMA_VERSION);
    }

    public List<ConfigError> errors() {
        return Collections.unmodifiableList(new ArrayList<ConfigError>(loadErrors));
    }

    public Map<String, Object> values() {
        return Collections.unmodifiableMap(new LinkedHashMap<String, Object>(values));
    }

    public String getString(String key, String fallback) {
        Object value = values.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    public boolean getBoolean(String key, boolean fallback) {
        Object value = values.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value));
    }

    public int getInteger(String key, int fallback) {
        Object value = values.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return value == null ? fallback : Integer.parseInt(String.valueOf(value).trim());
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    @SuppressWarnings("unchecked")
    public List<String> getList(String key) {
        Object value = values.get(key);
        if (value instanceof List) {
            List<String> result = new ArrayList<String>();
            for (Object item : (List<Object>) value) {
                result.add(String.valueOf(item));
            }
            return result;
        }
        return new ArrayList<String>();
    }

    public Object get(String key) {
        return values.get(key);
    }

    public void set(String key, Object value) {
        ConfigDefinition definition = registry.get(key);
        if (definition == null) {
            throw new ConfigurationException("Unknown configuration key: " + key);
        }
        Object coerced = validator.coerce(definition, value);
        synchronized (lock) {
            Map<String, Object> copy = new LinkedHashMap<String, Object>(values);
            copy.put(key, coerced);
            values = copy;
        }
        changed();
    }

    public void setMany(Map<String, Object> updates) {
        Map<String, Object> copy;
        synchronized (lock) {
            copy = new LinkedHashMap<String, Object>(values);
        }
        for (Map.Entry<String, Object> entry : updates.entrySet()) {
            ConfigDefinition definition = registry.get(entry.getKey());
            if (definition == null) {
                throw new ConfigurationException("Unknown configuration key: " + entry.getKey());
            }
            copy.put(entry.getKey(), validator.coerce(definition, entry.getValue()));
        }
        synchronized (lock) {
            values = copy;
        }
        changed();
    }

    public void reset(String key) {
        ConfigDefinition definition = registry.get(key);
        if (definition == null) {
            throw new ConfigurationException("Unknown configuration key: " + key);
        }
        set(key, fallbackValue(definition));
    }

    public void resetAll() {
        Map<String, Object> candidate = new LinkedHashMap<String, Object>();
        for (ConfigDefinition definition : registry.definitions()) {
            candidate.put(definition.key(), definition.copyDefault());
        }
        applyLegacyFallback(candidate);
        ValidationResult result = validator.validate(candidate, registry);
        if (!result.errors().isEmpty()) {
            for (ConfigError error : result.errors()) {
                ConfigDefinition definition = registry.get(error.key());
                if (definition != null) {
                    candidate.put(definition.key(), definition.copyDefault());
                }
            }
            result = validator.validate(candidate, registry);
        }
        synchronized (lock) {
            values = new LinkedHashMap<String, Object>(result.values());
        }
        changed();
    }

    public Map<String, String> keybindings() {
        return Collections.unmodifiableMap(new LinkedHashMap<String, String>(keybindings));
    }

    public void setKeybindings(Map<String, String> bindings) {
        synchronized (lock) {
            keybindings = cleanKeybindings(bindings);
        }
        changed();
    }

    public void setKeybinding(String commandId, String chord) {
        Map<String, String> copy = new LinkedHashMap<String, String>(keybindings);
        if (chord == null || chord.trim().isEmpty()) {
            copy.remove(commandId);
        } else {
            copy.put(commandId, chord.trim());
        }
        setKeybindings(copy);
    }

    public List<String> listProfiles() {
        List<String> profiles = new ArrayList<String>();
        profiles.add(DEFAULT_PROFILE);
        if (Files.isDirectory(profilesDir())) {
            try (java.util.stream.Stream<Path> stream = Files.list(profilesDir())) {
                List<String> custom = new ArrayList<String>();
                stream.filter(Files::isRegularFile)
                        .map(item -> item.getFileName().toString())
                        .filter(name -> name.endsWith(".json"))
                        .map(name -> name.substring(0, name.length() - 5))
                        .filter(name -> !DEFAULT_PROFILE.equals(name))
                        .forEach(custom::add);
                Collections.sort(custom);
                profiles.addAll(custom);
            } catch (IOException ignored) {
            }
        }
        return profiles;
    }

    public boolean profileExists(String id) {
        if (DEFAULT_PROFILE.equals(id)) {
            return true;
        }
        return Files.isRegularFile(profilePath(id));
    }

    public void switchProfile(String id) {
        String target = validateProfileId(id);
        if (target.equals(activeProfile)) {
            return;
        }
        if (!profileExists(target)) {
            throw new ConfigurationException("Profile not found: " + target);
        }
        synchronized (lock) {
            saveLocked();
            activeProfile = target;
            writeActiveProfile();
            loadActive(false);
            lastAppliedSignature = signature();
            dirty = false;
        }
        notifyListeners();
    }

    public void createProfile(String id) {
        String target = validateNewProfileId(id);
        synchronized (lock) {
            if (Files.exists(profilePath(target))) {
                throw new ConfigurationException("Profile already exists: " + target);
            }
            Map<String, Object> copy = new LinkedHashMap<String, Object>(values);
            Map<String, String> bindings = new LinkedHashMap<String, String>(keybindings);
            writeProfileSnapshot(target, copy, bindings);
        }
        notifyListeners();
    }

    public void duplicateProfile(String source, String id) {
        String target = validateNewProfileId(id);
        ProfileData data = readProfileData(source);
        synchronized (lock) {
            if (Files.exists(profilePath(target))) {
                throw new ConfigurationException("Profile already exists: " + target);
            }
            writeProfileSnapshot(target, data.values, data.keybindings);
        }
        notifyListeners();
    }

    public void renameProfile(String id, String newId) {
        String source = validateProfileId(id);
        String target = validateNewProfileId(newId);
        if (DEFAULT_PROFILE.equals(source)) {
            throw new ConfigurationException("The default profile cannot be renamed.");
        }
        synchronized (lock) {
            if (!Files.isRegularFile(profilePath(source))) {
                throw new ConfigurationException("Profile not found: " + source);
            }
            if (Files.exists(profilePath(target))) {
                throw new ConfigurationException("Profile already exists: " + target);
            }
            boolean wasActive = source.equals(activeProfile);
            if (wasActive) {
                saveLocked();
            }
            try {
                Files.move(profilePath(source), profilePath(target));
            } catch (IOException e) {
                throw new ConfigurationException("Unable to rename profile: " + e.getMessage(), e);
            }
            if (wasActive) {
                activeProfile = target;
                writeActiveProfile();
            }
        }
        notifyListeners();
    }

    public void deleteProfile(String id) {
        String target = validateProfileId(id);
        if (DEFAULT_PROFILE.equals(target)) {
            throw new ConfigurationException("The default profile cannot be deleted.");
        }
        if (target.equals(activeProfile)) {
            switchProfile(DEFAULT_PROFILE);
        }
        synchronized (lock) {
            if (!Files.isRegularFile(profilePath(target))) {
                return;
            }
            try {
                JsonFileProvider provider = new JsonFileProvider("profile:" + target, profilePath(target));
                provider.backup();
                Files.deleteIfExists(profilePath(target));
            } catch (IOException e) {
                throw new ConfigurationException("Unable to delete profile: " + e.getMessage(), e);
            }
        }
        notifyListeners();
    }

    public void exportProfile(String id, Path target) {
        ProfileData data = readProfileData(id);
        Map<String, Object> root = ConfigTree.unflatten(data.values);
        root.put("schemaVersion", Integer.valueOf(SCHEMA_VERSION));
        root.put("keybindings", new LinkedHashMap<String, String>(data.keybindings));
        try {
            JsonFileProvider.writeJson(target, root);
        } catch (IOException e) {
            throw new ConfigurationException("Unable to export profile: " + e.getMessage(), e);
        }
    }

    public void importProfile(Path source, String id) {
        String target = validateNewProfileId(id);
        Map<String, Object> raw;
        try {
            raw = new JsonFileProvider("import", source).read();
        } catch (IOException e) {
            throw new ConfigurationException("Unable to read profile: " + e.getMessage(), e);
        }
        if (raw == null) {
            throw new ConfigurationException("Profile file is empty.");
        }
        ProfileData data = parseProfile(raw, source);
        synchronized (lock) {
            if (Files.exists(profilePath(target))) {
                throw new ConfigurationException("Profile already exists: " + target);
            }
            writeProfileSnapshot(target, data.values, data.keybindings);
        }
        notifyListeners();
    }

    public void exportBundle(Path target) {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("format", "studyspace-config");
        root.put("schemaVersion", Integer.valueOf(SCHEMA_VERSION));
        root.put("profile", activeProfile);
        Map<String, Object> settings = ConfigTree.unflatten(new LinkedHashMap<String, Object>(values));
        settings.put("schemaVersion", Integer.valueOf(SCHEMA_VERSION));
        root.put("settings", settings);
        root.put("keybindings", new LinkedHashMap<String, String>(keybindings));
        try {
            JsonFileProvider.writeJson(target, root);
        } catch (IOException e) {
            throw new ConfigurationException("Unable to export configuration: " + e.getMessage(), e);
        }
    }

    public void importBundle(Path source) {
        Map<String, Object> root;
        try {
            root = new JsonFileProvider("import", source).read();
        } catch (IOException e) {
            throw new ConfigurationException("Unable to read configuration: " + e.getMessage(), e);
        }
        if (root == null) {
            throw new ConfigurationException("Configuration file is empty.");
        }
        Object settingsValue = root.get("settings");
        if (!(settingsValue instanceof Map)) {
            throw new ConfigurationException("Configuration bundle is missing a settings object.");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> settings = (Map<String, Object>) settingsValue;
        ProfileData data = parseProfile(settings, source);
        Map<String, String> bindings = readKeybindings(root);
        if (bindings.isEmpty()) {
            bindings = readKeybindings(settings);
        }
        synchronized (lock) {
            values = new LinkedHashMap<String, Object>(data.values);
            keybindings = cleanKeybindings(bindings);
            dirty = true;
            saveLocked();
        }
        lastAppliedSignature = signature();
        notifyListeners();
    }

    public List<Path> backups() {
        return activeProvider().backups();
    }

    public Path restoreLatestBackup() {
        JsonFileProvider provider = activeProvider();
        Path latest = provider.latestBackup();
        try {
            provider.restoreLatest();
        } catch (IOException e) {
            throw new ConfigurationException("Unable to restore backup: " + e.getMessage(), e);
        }
        reload();
        return latest;
    }

    public void startWatching() {
        if (watcher != null) {
            return;
        }
        if (!getBoolean("behavior.hotReload", true)) {
            return;
        }
        scheduler().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    synchronized (lock) {
                        if (watcher != null) {
                            return;
                        }
                        watcher = new ConfigurationWatcher(baseDir, new ConfigurationWatcher.Listener() {
                            @Override
                            public void onConfigurationChanged() {
                                reload();
                            }
                        });
                        watcher.start();
                    }
                } catch (IOException e) {
                    System.err.println("Cannot watch configuration files: " + e.getMessage());
                }
            }
        });
    }

    public void stopWatching() {
        synchronized (lock) {
            if (watcher != null) {
                watcher.close();
                watcher = null;
            }
        }
    }

    @Override
    public void close() {
        stopWatching();
        synchronized (lock) {
            if (pendingSave != null) {
                pendingSave.cancel(false);
                pendingSave = null;
            }
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    private void changed() {
        dirty = true;
        lastAppliedSignature = signature();
        notifyListeners();
        scheduleSave();
    }

    private void loadActive(boolean createMissing) {
        List<ConfigError> errors = new ArrayList<ConfigError>();
        Map<String, Object> rawSettings;
        Map<String, Object> rawKeyRoot;
        boolean settingsMissing;
        boolean profileMissing = false;

        if (isDefaultProfile()) {
            ConfigurationProvider settings = settingsProvider();
            settingsMissing = !Files.exists(settings.path());
            rawSettings = readProvider(settings, errors);
            rawKeyRoot = readProvider(keybindingsProvider(), errors);
        } else {
            ConfigurationProvider profile = new JsonFileProvider("profile:" + activeProfile,
                    profilePath(activeProfile));
            settingsMissing = !Files.exists(profile.path());
            if (settingsMissing) {
                errors.add(new ConfigError("profiles", "Profile '" + activeProfile
                        + "' was not found. Falling back to the default profile.", profile.path()));
                profileMissing = true;
                rawSettings = null;
                rawKeyRoot = null;
            } else {
                Map<String, Object> raw = readProvider(profile, errors);
                rawSettings = raw;
                rawKeyRoot = raw;
            }
        }

        boolean parseFailed = !errors.isEmpty();
        if (parseFailed && !values.isEmpty() && !profileMissing) {
            loadErrors = errors;
            return;
        }

        if (rawSettings == null && !isDefaultProfile()) {
            rawSettings = readProvider(settingsProvider(), errors);
            rawKeyRoot = readProvider(keybindingsProvider(), errors);
            settingsMissing = !Files.exists(settingsPath());
        }

        Map<String, Object> settingsRoot = rawSettings == null
                ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(rawSettings);
        int version = migration.version(settingsRoot);
        settingsRoot.remove("schemaVersion");
        settingsRoot.remove("keybindings");
        settingsRoot.remove("bindings");
        Map<String, Object> flat = ConfigTree.flatten(settingsRoot);
        flat = migration.migrate(flat, version);

        Map<String, Object> candidate = new LinkedHashMap<String, Object>();
        for (ConfigDefinition definition : registry.definitions()) {
            candidate.put(definition.key(), definition.copyDefault());
        }
        applyLegacyFallback(candidate);
        candidate.putAll(flat);
        ValidationResult result = validator.validate(candidate, registry);
        if (!result.errors().isEmpty()) {
            errors.addAll(result.errors());
            for (ConfigError error : result.errors()) {
                ConfigDefinition definition = registry.get(error.key());
                if (definition != null) {
                    candidate.put(definition.key(), fallbackValue(definition));
                }
            }
            result = validator.validate(candidate, registry);
        }

        values = new LinkedHashMap<String, Object>(result.values());
        keybindings = readKeybindings(rawKeyRoot);
        loadErrors = errors;
        lastAppliedSignature = signature();

        if (createMissing && settingsMissing && errors.isEmpty()) {
            try {
                writeActiveFiles();
                seedProfilesIfEmpty();
            } catch (IOException e) {
                loadErrors = new ArrayList<ConfigError>(errors);
                loadErrors.add(new ConfigError(null, "Unable to create configuration files: " + e.getMessage(),
                        activeFilePath()));
            }
        }
    }

    private void applyLegacyFallback(Map<String, Object> candidate) {
        for (ConfigDefinition definition : registry.definitions()) {
            if (definition.legacyKey() == null) {
                continue;
            }
            String legacy = legacyGet(definition.legacyKey(), null);
            if (legacy != null && !legacy.trim().isEmpty()) {
                candidate.put(definition.key(), legacy);
            }
        }
    }

    private Object fallbackValue(ConfigDefinition definition) {
        if (definition.legacyKey() != null) {
            String legacy = legacyGet(definition.legacyKey(), null);
            if (legacy != null && !legacy.trim().isEmpty()) {
                try {
                    return validator.coerce(definition, legacy);
                } catch (ConfigurationException ignored) {
                }
            }
        }
        return definition.copyDefault();
    }

    private String legacyGet(String key, String fallback) {
        for (int i = legacyBridges.size() - 1; i >= 0; i--) {
            String value = legacyBridges.get(i).get(key, null);
            if (value != null) {
                return value;
            }
        }
        return fallback;
    }

    private void bridgeLegacy() {
        if (legacyBridges.isEmpty()) {
            return;
        }
        for (ConfigDefinition definition : registry.definitions()) {
            if (definition.legacyKey() == null || !values.containsKey(definition.key())) {
                continue;
            }
            String text = formatLegacyValue(values.get(definition.key()));
            for (ConfigurationLegacyBridge bridge : legacyBridges) {
                bridge.set(definition.legacyKey(), text);
            }
        }
    }

    private String formatLegacyValue(Object value) {
        if (value instanceof List) {
            StringBuilder result = new StringBuilder();
            for (Object item : (List<?>) value) {
                if (result.length() > 0) {
                    result.append(',');
                }
                result.append(String.valueOf(item));
            }
            return result.toString();
        }
        return value == null ? "" : String.valueOf(value);
    }

    private void saveLocked() {
        try {
            writeActiveFiles();
            bridgeLegacy();
            dirty = false;
            if (!loadErrors.isEmpty()) {
                loadErrors = new ArrayList<ConfigError>();
            }
        } catch (IOException e) {
            throw new ConfigurationException("Unable to save configuration: " + e.getMessage(), e);
        }
    }

    private void writeActiveFiles() throws IOException {
        Map<String, Object> nested = ConfigTree.unflatten(new LinkedHashMap<String, Object>(values));
        nested.put("schemaVersion", Integer.valueOf(SCHEMA_VERSION));
        if (isDefaultProfile()) {
            settingsProvider().write(nested);
            Map<String, Object> keyRoot = new LinkedHashMap<String, Object>();
            keyRoot.put("schemaVersion", Integer.valueOf(SCHEMA_VERSION));
            keyRoot.put("bindings", new LinkedHashMap<String, String>(keybindings));
            keybindingsProvider().write(keyRoot);
        } else {
            nested.put("keybindings", new LinkedHashMap<String, String>(keybindings));
            activeProvider().write(nested);
        }
    }

    private void writeProfileSnapshot(String id, Map<String, Object> profileValues,
            Map<String, String> profileKeybindings) {
        Map<String, Object> nested = ConfigTree.unflatten(new LinkedHashMap<String, Object>(profileValues));
        nested.put("schemaVersion", Integer.valueOf(SCHEMA_VERSION));
        nested.put("keybindings", new LinkedHashMap<String, String>(profileKeybindings));
        try {
            new JsonFileProvider("profile:" + id, profilePath(id)).write(nested);
        } catch (IOException e) {
            throw new ConfigurationException("Unable to write profile: " + e.getMessage(), e);
        }
    }

    private ProfileData readProfileData(String id) {
        String target = validateProfileId(id);
        if (target.equals(activeProfile)) {
            return new ProfileData(new LinkedHashMap<String, Object>(values),
                    new LinkedHashMap<String, String>(keybindings));
        }
        JsonFileProvider provider;
        if (DEFAULT_PROFILE.equals(target)) {
            provider = new JsonFileProvider("settings", settingsPath());
        } else {
            provider = new JsonFileProvider("profile:" + target, profilePath(target));
        }
        Map<String, Object> raw;
        try {
            raw = provider.read();
        } catch (IOException e) {
            throw new ConfigurationException("Unable to read profile: " + e.getMessage(), e);
        }
        if (raw == null) {
            throw new ConfigurationException("Profile not found: " + target);
        }
        ProfileData data = parseProfile(raw, provider.path());
        if (DEFAULT_PROFILE.equals(target)) {
            data.keybindings = readKeybindings(readRoot(keybindingsPath()));
        }
        return data;
    }

    private Map<String, Object> readRoot(Path path) {
        try {
            return new JsonFileProvider("read", path).read();
        } catch (IOException e) {
            return null;
        }
    }

    private ProfileData parseProfile(Map<String, Object> raw, Path source) {
        Map<String, Object> root = new LinkedHashMap<String, Object>(raw);
        int version = migration.version(root);
        Map<String, String> bindings = readKeybindings(root);
        root.remove("schemaVersion");
        root.remove("keybindings");
        root.remove("bindings");
        Map<String, Object> flat = migration.migrate(ConfigTree.flatten(root), version);

        Map<String, Object> candidate = new LinkedHashMap<String, Object>();
        for (ConfigDefinition definition : registry.definitions()) {
            candidate.put(definition.key(), definition.copyDefault());
        }
        applyLegacyFallback(candidate);
        candidate.putAll(flat);
        ValidationResult result = validator.validate(candidate, registry);
        if (!result.errors().isEmpty()) {
            List<ConfigError> errors = new ArrayList<ConfigError>(result.errors());
            for (ConfigError error : errors) {
                error = new ConfigError(error.key(), error.message(), source);
            }
            throw new ConfigurationException(errors);
        }
        return new ProfileData(new LinkedHashMap<String, Object>(result.values()), bindings);
    }

    private Map<String, String> readKeybindings(Map<String, Object> root) {
        if (root == null) {
            return new LinkedHashMap<String, String>();
        }
        Object value = root.get("keybindings");
        if (!(value instanceof Map)) {
            value = root.get("bindings");
        }
        if (!(value instanceof Map)) {
            return new LinkedHashMap<String, String>();
        }
        Map<String, String> result = new LinkedHashMap<String, String>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                result.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
            }
        }
        return cleanKeybindings(result);
    }

    private Map<String, String> cleanKeybindings(Map<String, String> source) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (source == null) {
            return result;
        }
        for (Map.Entry<String, String> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String value = entry.getValue() == null ? "" : entry.getValue().trim();
            if (!value.isEmpty()) {
                result.put(entry.getKey(), value);
            }
        }
        return result;
    }

    private Map<String, Object> readProvider(ConfigurationProvider provider, List<ConfigError> errors) {
        try {
            return provider.read();
        } catch (ConfigurationParseException e) {
            errors.add(e.toError());
        } catch (IOException e) {
            errors.add(new ConfigError(null, e.getMessage(), provider.path()));
        }
        return null;
    }

    private JsonFileProvider settingsProvider() {
        return new JsonFileProvider("settings", settingsPath());
    }

    private JsonFileProvider keybindingsProvider() {
        return new JsonFileProvider("keybindings", keybindingsPath());
    }

    private JsonFileProvider activeProvider() {
        return isDefaultProfile() ? settingsProvider()
                : new JsonFileProvider("profile:" + activeProfile, profilePath(activeProfile));
    }

    private String readActiveProfile() {
        Path file = activeProfilePath();
        if (!Files.isRegularFile(file)) {
            return DEFAULT_PROFILE;
        }
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (String line : lines) {
                String value = line.trim();
                if (!value.isEmpty()) {
                    return validateProfileId(value);
                }
            }
        } catch (IOException | RuntimeException e) {
            return DEFAULT_PROFILE;
        }
        return DEFAULT_PROFILE;
    }

    private void writeActiveProfile() {
        try {
            Files.createDirectories(baseDir);
            Files.write(activeProfilePath(), (activeProfile + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new ConfigurationException("Unable to save active profile: " + e.getMessage(), e);
        }
    }

    private String validateProfileId(String id) {
        String value = id == null ? "" : id.trim();
        if (!value.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
            throw new ConfigurationException("Invalid profile name: " + id);
        }
        return value;
    }

    private String validateNewProfileId(String id) {
        String value = validateProfileId(id);
        if (DEFAULT_PROFILE.equalsIgnoreCase(value)) {
            throw new ConfigurationException("The default profile cannot be overwritten.");
        }
        return value;
    }

    private void ensureDirectories() {
        try {
            Files.createDirectories(baseDir);
            Files.createDirectories(profilesDir());
            Files.createDirectories(pluginsDir());
        } catch (IOException e) {
            throw new ConfigurationException("Unable to create configuration directory: " + e.getMessage(), e);
        }
    }

    private void seedProfilesIfEmpty() {
        if (!listProfiles().isEmpty() && listProfiles().size() > 1) {
            return;
        }
        Map<String, Object> study = new LinkedHashMap<String, Object>(values);
        study.put("workspace.defaultPage", "study");
        writeProfileSnapshot("study", study, keybindings);

        Map<String, Object> research = new LinkedHashMap<String, Object>(values);
        research.put("workspace.defaultPage", "insights");
        List<String> hidden = new ArrayList<String>();
        hidden.add("music");
        research.put("workspace.navHidden", hidden);
        writeProfileSnapshot("research", research, keybindings);

        Map<String, Object> minimal = new LinkedHashMap<String, Object>(values);
        minimal.put("appearance.density", "Compact");
        List<String> minimalHidden = new ArrayList<String>();
        minimalHidden.add("music");
        minimalHidden.add("insights");
        minimal.put("workspace.navHidden", minimalHidden);
        writeProfileSnapshot("minimal", minimal, keybindings);
    }

    private void scheduleSave() {
        if (!getBoolean("behavior.autoSave", true)) {
            return;
        }
        try {
            ScheduledFuture<?> previous;
            synchronized (lock) {
                previous = pendingSave;
            }
            if (previous != null) {
                previous.cancel(false);
            }
            ScheduledFuture<?> next = scheduler().schedule(new Runnable() {
                @Override
                public void run() {
                    try {
                        save();
                    } catch (RuntimeException e) {
                        System.err.println("Cannot persist configuration: " + e.getMessage());
                    }
                }
            }, 300, TimeUnit.MILLISECONDS);
            synchronized (lock) {
                pendingSave = next;
            }
        } catch (RejectedExecutionException ignored) {
        }
    }

    private ScheduledExecutorService scheduler() {
        synchronized (lock) {
            if (scheduler == null) {
                scheduler = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
                    @Override
                    public Thread newThread(Runnable runnable) {
                        Thread thread = new Thread(runnable, "studyspace-config");
                        thread.setDaemon(true);
                        return thread;
                    }
                });
            }
            return scheduler;
        }
    }

    private String signature() {
        StringBuilder result = new StringBuilder();
        result.append(activeProfile).append('|');
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            result.append(entry.getKey()).append('=').append(entry.getValue()).append(';');
        }
        result.append('|');
        for (Map.Entry<String, String> entry : keybindings.entrySet()) {
            result.append(entry.getKey()).append('=').append(entry.getValue()).append(';');
        }
        return result.toString();
    }

    private void notifyListeners() {
        if (listeners.isEmpty()) {
            return;
        }
        ConfigurationSnapshot snapshot = snapshot();
        for (Consumer<ConfigurationSnapshot> listener : listeners) {
            try {
                listener.accept(snapshot);
            } catch (RuntimeException e) {
                System.err.println("Configuration listener failed: " + e.getMessage());
            }
        }
    }

    private static final class ProfileData {
        final Map<String, Object> values;
        Map<String, String> keybindings;

        ProfileData(Map<String, Object> values, Map<String, String> keybindings) {
            this.values = values;
            this.keybindings = keybindings;
        }
    }
}
