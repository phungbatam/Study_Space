package com.studyworkspace.config.plugin;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import com.studyworkspace.config.ConfigDefinition;
import com.studyworkspace.config.ConfigError;
import com.studyworkspace.config.ConfigTree;
import com.studyworkspace.config.ConfigType;
import com.studyworkspace.config.ConfigurationException;
import com.studyworkspace.config.ConfigurationValidator;
import com.studyworkspace.config.JsonFileProvider;

public final class PluginConfigStore implements AutoCloseable {
    private static final int SCHEMA_VERSION = 1;

    private final String pluginId;
    private final Path file;
    private final String prefix;
    private final Map<String, ConfigDefinition> definitions = new LinkedHashMap<String, ConfigDefinition>();
    private final Map<String, Object> values = new LinkedHashMap<String, Object>();
    private final List<ConfigError> errors = new ArrayList<ConfigError>();
    private final ConfigurationValidator validator = new ConfigurationValidator();
    private final Object lock = new Object();

    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> pendingSave;
    private boolean dirty;
    private boolean loaded;

    public PluginConfigStore(String pluginId, Path file) {
        this.pluginId = pluginId;
        this.file = file;
        this.prefix = "plugin." + pluginId + ".";
        load();
    }

    public String pluginId() {
        return pluginId;
    }

    public Path file() {
        return file;
    }

    public String key(String relativeKey) {
        String key = relativeKey == null ? "" : relativeKey.trim();
        if (key.startsWith(prefix)) {
            return key;
        }
        return prefix + key;
    }

    public String define(ConfigDefinition definition) {
        if (definition == null) {
            return null;
        }
        if (!definition.key().startsWith(prefix)) {
            throw new IllegalArgumentException("Plugin '" + pluginId + "' may only define keys starting with '"
                    + prefix + "'.");
        }
        synchronized (lock) {
            definitions.put(definition.key(), definition);
            if (!values.containsKey(definition.key())) {
                values.put(definition.key(), definition.copyDefault());
            } else {
                try {
                    values.put(definition.key(), validator.coerce(definition, values.get(definition.key())));
                } catch (ConfigurationException e) {
                    errors.add(new ConfigError(definition.key(), e.getMessage(), file));
                    values.put(definition.key(), definition.copyDefault());
                }
            }
        }
        return definition.key();
    }

    public String defineString(String relativeKey, String defaultValue, String title, String description) {
        return define(definition(relativeKey, ConfigType.STRING, defaultValue == null ? "" : defaultValue, title,
                description, null, null, null));
    }

    public String defineBoolean(String relativeKey, boolean defaultValue, String title, String description) {
        return define(definition(relativeKey, ConfigType.BOOLEAN, Boolean.valueOf(defaultValue), title, description,
                null, null, null));
    }

    public String defineInteger(String relativeKey, int defaultValue, int min, int max, String title,
            String description) {
        return define(definition(relativeKey, ConfigType.INTEGER, Integer.valueOf(defaultValue), title, description,
                null, Integer.valueOf(min), Integer.valueOf(max)));
    }

    public String defineEnum(String relativeKey, String defaultValue, String[] options, String title,
            String description) {
        List<String> values = new ArrayList<String>();
        if (options != null) {
            Collections.addAll(values, options);
        }
        return define(definition(relativeKey, ConfigType.ENUM, defaultValue, title, description, values, null, null));
    }

    public String defineColor(String relativeKey, String defaultValue, String title, String description) {
        return define(definition(relativeKey, ConfigType.COLOR, defaultValue == null ? "" : defaultValue, title,
                description, null, null, null));
    }

    public Object get(String key) {
        return values.get(fullKey(key));
    }

    public String getString(String key, String fallback) {
        Object value = values.get(fullKey(key));
        return value == null ? fallback : String.valueOf(value);
    }

    public boolean getBoolean(String key, boolean fallback) {
        Object value = values.get(fullKey(key));
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value));
    }

    public int getInteger(String key, int fallback) {
        Object value = values.get(fullKey(key));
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
        Object value = values.get(fullKey(key));
        if (value instanceof List) {
            List<String> result = new ArrayList<String>();
            for (Object item : (List<Object>) value) {
                result.add(String.valueOf(item));
            }
            return result;
        }
        return new ArrayList<String>();
    }

    public void set(String key, Object value) {
        String fullKey = fullKey(key);
        Object coerced = value;
        synchronized (lock) {
            ConfigDefinition definition = definitions.get(fullKey);
            if (definition != null) {
                coerced = validator.coerce(definition, value);
            } else if (value instanceof Map) {
                throw new ConfigurationException("Unsupported value for plugin setting " + fullKey);
            }
            values.put(fullKey, coerced);
            dirty = true;
        }
        scheduleSave();
    }

    public Map<String, Object> values() {
        return Collections.unmodifiableMap(new LinkedHashMap<String, Object>(values));
    }

    public List<ConfigError> errors() {
        return Collections.unmodifiableList(new ArrayList<ConfigError>(errors));
    }

    public void saveNow() {
        Map<String, Object> copy;
        synchronized (lock) {
            if (!dirty) {
                return;
            }
            copy = new LinkedHashMap<String, Object>(values);
            dirty = false;
        }
        Map<String, Object> root = ConfigTree.unflatten(copy);
        root.put("schemaVersion", Integer.valueOf(SCHEMA_VERSION));
        try {
            new JsonFileProvider("plugin:" + pluginId, file).write(root);
        } catch (IOException e) {
            synchronized (lock) {
                dirty = true;
                errors.add(new ConfigError(null, "Unable to save plugin configuration: " + e.getMessage(), file));
            }
        }
    }

    public void flush() {
        synchronized (lock) {
            if (pendingSave != null) {
                pendingSave.cancel(false);
                pendingSave = null;
            }
        }
        saveNow();
    }

    @Override
    public void close() {
        flush();
        synchronized (lock) {
            if (scheduler != null) {
                scheduler.shutdownNow();
                scheduler = null;
            }
        }
    }

    private void load() {
        synchronized (lock) {
            if (loaded) {
                return;
            }
            loaded = true;
            try {
                Map<String, Object> root = new JsonFileProvider("plugin:" + pluginId, file).read();
                if (root != null) {
                    root.remove("schemaVersion");
                    values.putAll(ConfigTree.flatten(root));
                }
            } catch (IOException e) {
                errors.add(new ConfigError(null, "Unable to read plugin configuration: " + e.getMessage(), file));
            }
        }
    }

    private void scheduleSave() {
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
                    saveNow();
                }
            }, 250L, TimeUnit.MILLISECONDS);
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
                        Thread thread = new Thread(runnable, "studyspace-plugin-" + pluginId);
                        thread.setDaemon(true);
                        return thread;
                    }
                });
            }
            return scheduler;
        }
    }

    private String fullKey(String key) {
        String value = key == null ? "" : key.trim();
        return value.startsWith(prefix) ? value : prefix + value;
    }

    private ConfigDefinition definition(String relativeKey, ConfigType type, Object defaultValue, String title,
            String description, List<String> options, Integer min, Integer max) {
        return new ConfigDefinition(fullKey(relativeKey), type, defaultValue, "Plugins", title, description,
                options, min, max, null, false, pluginId);
    }
}
