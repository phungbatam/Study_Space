package com.studyworkspace.config;

public final class AppConfigBridge implements ConfigurationLegacyBridge {
    @Override
    public String get(String key, String fallback) {
        return AppConfig.get(key, fallback);
    }

    @Override
    public void set(String key, String value) {
        AppConfig.set(key, value);
    }
}
