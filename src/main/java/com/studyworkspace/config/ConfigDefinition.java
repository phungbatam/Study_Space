package com.studyworkspace.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ConfigDefinition {
    private final String key;
    private final ConfigType type;
    private final Object defaultValue;
    private final String category;
    private final String title;
    private final String description;
    private final List<String> options;
    private final Integer min;
    private final Integer max;
    private final String legacyKey;
    private final boolean secret;
    private final String pluginId;

    public ConfigDefinition(String key, ConfigType type, Object defaultValue, String category, String title,
            String description, List<String> options, Integer min, Integer max, String legacyKey,
            boolean secret, String pluginId) {
        this.key = key;
        this.type = type;
        this.defaultValue = defaultValue;
        this.category = category == null ? "General" : category;
        this.title = title == null ? key : title;
        this.description = description == null ? "" : description;
        this.options = options == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(options));
        this.min = min;
        this.max = max;
        this.legacyKey = legacyKey;
        this.secret = secret;
        this.pluginId = pluginId;
    }

    public String key() {
        return key;
    }

    public ConfigType type() {
        return type;
    }

    public Object defaultValue() {
        return defaultValue;
    }

    @SuppressWarnings("unchecked")
    public Object copyDefault() {
        if (defaultValue instanceof List) {
            return new ArrayList<Object>((List<Object>) defaultValue);
        }
        return defaultValue;
    }

    public String category() {
        return category;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public List<String> options() {
        return options;
    }

    public Integer min() {
        return min;
    }

    public Integer max() {
        return max;
    }

    public String legacyKey() {
        return legacyKey;
    }

    public boolean secret() {
        return secret;
    }

    public String pluginId() {
        return pluginId;
    }
}
