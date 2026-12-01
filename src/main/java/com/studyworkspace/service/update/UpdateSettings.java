package com.studyworkspace.service.update;

import com.studyworkspace.service.SettingsService;

public final class UpdateSettings {
    public static final String AUTO_CHECK = "update.autoCheck";
    public static final String BETA = "update.beta";
    public static final String LAST_CHECK = "update.lastCheck";
    public static final String SNOOZED_VERSION = "update.snoozedVersion";
    public static final long CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L;

    private final SettingsService settings;

    public UpdateSettings(SettingsService settings) {
        this.settings = settings;
    }

    public boolean autoCheck() {
        String value = settings.get(AUTO_CHECK, "true");
        return value == null || !"false".equalsIgnoreCase(value.trim());
    }

    public void setAutoCheck(boolean value) {
        settings.set(AUTO_CHECK, String.valueOf(value));
    }

    public boolean beta() {
        return Boolean.parseBoolean(settings.get(BETA, "false"));
    }

    public void setBeta(boolean value) {
        settings.set(BETA, String.valueOf(value));
    }

    public long lastCheck() {
        try {
            return Long.parseLong(settings.get(LAST_CHECK, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public void setLastCheck(long value) {
        settings.set(LAST_CHECK, String.valueOf(value));
    }

    public String snoozedVersion() {
        return settings.get(SNOOZED_VERSION, "");
    }

    public void snooze(String version) {
        settings.set(SNOOZED_VERSION, version == null ? "" : version);
    }

    public boolean dueForCheck() {
        return System.currentTimeMillis() - lastCheck() > CHECK_INTERVAL_MS;
    }
}
