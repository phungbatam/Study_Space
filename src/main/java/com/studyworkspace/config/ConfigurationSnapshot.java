package com.studyworkspace.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigurationSnapshot {
    private final Map<String, Object> values;
    private final Map<String, String> keybindings;
    private final List<ConfigError> errors;
    private final String activeProfile;
    private final Path configDir;
    private final Path activeFile;
    private final int schemaVersion;

    public ConfigurationSnapshot(Map<String, Object> values, Map<String, String> keybindings,
            List<ConfigError> errors, String activeProfile, Path configDir, Path activeFile, int schemaVersion) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<String, Object>(values));
        this.keybindings = Collections.unmodifiableMap(new LinkedHashMap<String, String>(keybindings));
        this.errors = Collections.unmodifiableList(new ArrayList<ConfigError>(errors));
        this.activeProfile = activeProfile;
        this.configDir = configDir;
        this.activeFile = activeFile;
        this.schemaVersion = schemaVersion;
    }

    public Map<String, Object> values() {
        return values;
    }

    public Map<String, String> keybindings() {
        return keybindings;
    }

    public List<ConfigError> errors() {
        return errors;
    }

    public String activeProfile() {
        return activeProfile;
    }

    public Path configDir() {
        return configDir;
    }

    public Path activeFile() {
        return activeFile;
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    public Object value(String key) {
        return values.get(key);
    }

    public String string(String key, String fallback) {
        Object value = values.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    public boolean bool(String key, boolean fallback) {
        Object value = values.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value));
    }

    public int integer(String key, int fallback) {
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
    public List<String> list(String key) {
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
}
