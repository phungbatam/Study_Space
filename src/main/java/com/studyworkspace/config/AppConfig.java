package com.studyworkspace.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public final class AppConfig {
    public static final String APP_NAME = "StudySpace";
    public static final String PAGE_HOME = "home";
    public static final String PAGE_CALENDAR = "calendar";
    public static final String PAGE_TIMETABLE = "timetable";
    public static final String PAGE_STUDY = "study";
    public static final String PAGE_FOCUS = "focus";
    public static final String PAGE_INSIGHTS = "insights";
    public static final String PAGE_MUSIC = "music";
    public static final String PAGE_SESSIONS = "sessions";
    public static final String PAGE_NOTES = "notes";
    public static final String PAGE_HABITS = "habits";
    public static final String PAGE_SETTINGS = "settings";

    private static final String CONFIG_FILE = "app.properties";
    private static final Properties properties = new Properties();

    private AppConfig() {
    }

    public static void load() {
        Path file = getUserDataDir().resolve(CONFIG_FILE);
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                properties.load(in);
            } catch (IOException e) {
                System.err.println("Cannot read configuration: " + e.getMessage());
            }
        }
        createDirectories();
    }

    public static void save() {
        try (OutputStream out = Files.newOutputStream(getUserDataDir().resolve(CONFIG_FILE))) {
            properties.store(out, APP_NAME + " configuration");
        } catch (IOException e) {
            System.err.println("Cannot save configuration: " + e.getMessage());
        }
    }

    public static String get(String key, String fallback) {
        return properties.getProperty(key, fallback);
    }

    public static void set(String key, String value) {
        if (value == null) {
            properties.remove(key);
        } else {
            properties.setProperty(key, value);
        }
        save();
    }

    public static Path getUserDataDir() {
        return Paths.get(System.getProperty("user.home"), ".studyspace");
    }

    public static Path getConfigDir() {
        String override = System.getProperty("studyspace.config");
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override);
        }
        return getUserDataDir().resolve("config");
    }

    public static Path getDatabasePath() {
        String override = System.getProperty("studyspace.db");
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override);
        }
        return Paths.get(get("database.path", getUserDataDir().resolve("studyspace.db").toString()));
    }

    public static Path getStorageDir() {
        return Paths.get(get("storage.path", getUserDataDir().resolve("documents").toString()));
    }

    public static Path getBackupDir() {
        return Paths.get(get("backup.path", getUserDataDir().resolve("backups").toString()));
    }

    public static String getTheme() {
        return get("appearance.theme", "light");
    }

    public static String getAccent() {
        return get("appearance.accent", "Indigo");
    }

    public static String getDensity() {
        return get("appearance.density", "Comfortable");
    }

    public static int getFontScale() {
        try {
            int value = Integer.parseInt(get("appearance.fontScale", "100").trim());
            return Math.max(90, Math.min(120, value));
        } catch (RuntimeException e) {
            return 100;
        }
    }

    public static boolean isFocusMode() {
        return Boolean.parseBoolean(get("home.focusMode", "false"));
    }

    public static Path getExportsDir() {
        return getUserDataDir().resolve("exports");
    }

    public static Path getMusicDir() {
        return Paths.get(get("music.folder", getUserDataDir().resolve("music").toString()));
    }

    public static int getMusicVolume() {
        try {
            int value = Integer.parseInt(get("music.volume", "70").trim());
            return Math.max(0, Math.min(100, value));
        } catch (RuntimeException e) {
            return 70;
        }
    }

    public static String getFocusSound() {
        return get("music.focusSound", "Rain");
    }

    public static String getDateFormat() {
        return get("general.dateFormat", "dd/MM/yyyy");
    }

    public static String getLanguage() {
        return get("general.language", "Vietnamese");
    }

    public static String getStartupPage() {
        return get("general.startupPage", PAGE_HOME);
    }

    public static String getUserName() {
        return get("general.userName", System.getProperty("user.name", "Student"));
    }

    private static void createDirectories() {
        try {
            Files.createDirectories(getUserDataDir());
            Files.createDirectories(getStorageDir());
            Files.createDirectories(getBackupDir());
            Files.createDirectories(getExportsDir());
            Files.createDirectories(getMusicDir());
            Files.createDirectories(getDatabasePath().getParent());
        } catch (IOException e) {
            System.err.println("Cannot create application directories: " + e.getMessage());
        }
    }
}
