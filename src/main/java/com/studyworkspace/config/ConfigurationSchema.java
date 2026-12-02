package com.studyworkspace.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigurationSchema {
    private final String namespace;
    private final Map<String, ConfigDefinition> definitions = new LinkedHashMap<String, ConfigDefinition>();

    public ConfigurationSchema(String namespace) {
        this.namespace = namespace;
    }

    public String namespace() {
        return namespace;
    }

    public ConfigDefinition add(ConfigDefinition definition) {
        definitions.put(definition.key(), definition);
        return definition;
    }

    public ConfigDefinition string(String key, String value, String category, String title, String description,
            String legacyKey) {
        return add(new ConfigDefinition(key, ConfigType.STRING, value, category, title, description,
                null, null, null, legacyKey, false, namespace));
    }

    public ConfigDefinition bool(String key, boolean value, String category, String title, String description,
            String legacyKey) {
        return add(new ConfigDefinition(key, ConfigType.BOOLEAN, Boolean.valueOf(value), category, title, description,
                null, null, null, legacyKey, false, namespace));
    }

    public ConfigDefinition integer(String key, int value, int min, int max, String category, String title,
            String description, String legacyKey) {
        return add(new ConfigDefinition(key, ConfigType.INTEGER, Integer.valueOf(value), category, title, description,
                null, Integer.valueOf(min), Integer.valueOf(max), legacyKey, false, namespace));
    }

    public ConfigDefinition enumeration(String key, String value, String[] options, String category, String title,
            String description, String legacyKey) {
        return add(new ConfigDefinition(key, ConfigType.ENUM, value, category, title, description,
                Arrays.asList(options), null, null, legacyKey, false, namespace));
    }

    public ConfigDefinition color(String key, String value, String category, String title, String description,
            String legacyKey) {
        return add(new ConfigDefinition(key, ConfigType.COLOR, value, category, title, description,
                null, null, null, legacyKey, false, namespace));
    }

    public ConfigDefinition list(String key, List<String> value, String category, String title, String description,
            String legacyKey) {
        return add(new ConfigDefinition(key, ConfigType.LIST, new ArrayList<String>(value), category, title,
                description, null, null, null, legacyKey, false, namespace));
    }

    public ConfigDefinition get(String key) {
        return definitions.get(key);
    }

    public boolean contains(String key) {
        return definitions.containsKey(key);
    }

    public Collection<ConfigDefinition> definitions() {
        return new ArrayList<ConfigDefinition>(definitions.values());
    }

    public Collection<String> categories() {
        List<String> categories = new ArrayList<String>();
        for (ConfigDefinition definition : definitions.values()) {
            if (!categories.contains(definition.category())) {
                categories.add(definition.category());
            }
        }
        return categories;
    }
}
