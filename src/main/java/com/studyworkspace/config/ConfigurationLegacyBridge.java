package com.studyworkspace.config;

public interface ConfigurationLegacyBridge {
    String get(String key, String fallback);

    void set(String key, String value);
}
