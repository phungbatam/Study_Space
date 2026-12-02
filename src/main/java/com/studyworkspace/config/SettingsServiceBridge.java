package com.studyworkspace.config;

import com.studyworkspace.service.SettingsService;

public final class SettingsServiceBridge implements ConfigurationLegacyBridge {
    private final SettingsService settings;

    public SettingsServiceBridge(SettingsService settings) {
        this.settings = settings;
    }

    @Override
    public String get(String key, String fallback) {
        return settings.get(key, fallback);
    }

    @Override
    public void set(String key, String value) {
        settings.set(key, value);
    }
}
