package com.studyworkspace.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

import org.sqlite.SQLiteConfig;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.repository.SettingsRepository;

public class SettingsService {
    private static final String[] CONFIG_KEYS = {
            "appearance.theme", "appearance.accent", "appearance.density", "appearance.fontScale",
            "general.userName", "general.language", "general.dateFormat", "general.startupPage",
            "storage.path", "backup.path", "home.focusMode", "focus.preset",
            "focus.minutes", "focus.shortBreakMinutes", "focus.longBreakMinutes", "focus.longBreakEvery",
            "focus.dailyGoalMinutes", "focus.countdownMinutes",
            "music.folder", "music.volume", "music.shuffle", "music.repeat", "music.focusSound",
            "music.autoStartOnFocus",
            "backup.autoOnExit", "backup.retentionCount",
            "reminders.enabled", "reminders.leadMinutes",
            "notifications.graceMinutes", "notifications.scheduleLeadMinutes"
    };

    private final SettingsRepository repository;
    private final AppEventBus eventBus;

    public SettingsService(SettingsRepository repository, AppEventBus eventBus) {
        this.repository = repository;
        this.eventBus = eventBus;
    }

    public String get(String key, String fallback) {
        return repository.get(key, fallback);
    }

    public void set(String key, String value) {
        repository.set(key, value);
        for (String configKey : CONFIG_KEYS) {
            if (configKey.equals(key)) {
                AppConfig.set(key, value);
                break;
            }
        }
        eventBus.publish(DataEvents.SETTINGS);
    }

    public void syncToConfig() {
        for (String key : CONFIG_KEYS) {
            String value = repository.get(key, null);
            if (value != null && !value.isEmpty()) {
                AppConfig.set(key, value);
            }
        }
    }

    public boolean autoBackupOnExit() {
        return Boolean.parseBoolean(get("backup.autoOnExit", "false"));
    }

    public int backupRetentionCount() {
        return intSetting("backup.retentionCount", 5, 1, 50);
    }

    public Path backup() throws IOException {
        Path directory = AppConfig.getBackupDir();
        Files.createDirectories(directory);
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path target = directory.resolve("studyspace-" + stamp + ".db");
        Files.copy(DatabaseManager.get().getDatabasePath(), target, StandardCopyOption.REPLACE_EXISTING);
        verifyBackup(target);
        set("backup.lastAt", LocalDateTime.now().toString());
        pruneBackups();
        return target;
    }

    public List<Path> backups() {
        List<Path> result = new ArrayList<Path>();
        Path directory = AppConfig.getBackupDir();
        if (!Files.exists(directory)) {
            return result;
        }
        try (java.util.stream.Stream<Path> stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".db"))
                    .forEach(result::add);
            result.sort(Comparator.reverseOrder());
        } catch (IOException e) {
            return result;
        }
        return result;
    }

    public int pruneBackups() {
        List<Path> managed = new ArrayList<Path>();
        for (Path path : backups()) {
            String name = path.getFileName().toString();
            if (name.startsWith("studyspace-") && name.endsWith(".db")) {
                managed.add(path);
            }
        }
        int keep = backupRetentionCount();
        int deleted = 0;
        for (int i = keep; i < managed.size(); i++) {
            try {
                deleteBackup(managed.get(i));
                deleted++;
            } catch (IOException | ValidationException e) {
                System.err.println("Cannot prune backup " + managed.get(i).getFileName() + ": " + e.getMessage());
            }
        }
        return deleted;
    }

    public void deleteBackup(Path backupFile) throws IOException {
        if (backupFile == null) {
            throw new ValidationException("Select a backup to delete.");
        }
        Path directory = AppConfig.getBackupDir().toAbsolutePath().normalize();
        Path target = backupFile.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent == null || !parent.equals(directory)) {
            throw new ValidationException("Only backups inside the backup folder can be deleted.");
        }
        if (!Files.isRegularFile(target) || !target.getFileName().toString().endsWith(".db")) {
            throw new ValidationException("Backup file does not exist.");
        }
        Path database = DatabaseManager.get().getDatabasePath().toAbsolutePath().normalize();
        if (Files.exists(database) && Files.isSameFile(target, database)) {
            throw new ValidationException("The active database cannot be deleted.");
        }
        Files.delete(target);
        eventBus.publish(DataEvents.SETTINGS);
    }

    public String verifyBackup(Path backupFile) {
        if (backupFile == null || !Files.isRegularFile(backupFile)) {
            throw new ValidationException("Backup file does not exist.");
        }
        byte[] header = new byte[16];
        try (java.io.InputStream in = Files.newInputStream(backupFile)) {
            if (in.read(header) != header.length ||
                    !new String(header, StandardCharsets.US_ASCII).startsWith("SQLite format 3")) {
                throw new ValidationException("Selected file is not a valid SQLite database.");
            }
        } catch (IOException e) {
            throw new ValidationException("Cannot read backup: " + e.getMessage());
        }
        SQLiteConfig config = new SQLiteConfig();
        config.setReadOnly(true);
        Properties properties = config.toProperties();
        StringBuilder report = new StringBuilder();
        try (Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + backupFile.toAbsolutePath(), properties);
             Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA query_only = ON");
            try (ResultSet rs = statement.executeQuery("PRAGMA integrity_check")) {
                while (rs.next()) {
                    String line = rs.getString(1);
                    if (!"ok".equalsIgnoreCase(line)) {
                        if (report.length() > 0) {
                            report.append("; ");
                        }
                        report.append(line);
                    }
                }
            }
        } catch (java.sql.SQLException e) {
            throw new ValidationException("Cannot read backup: " + e.getMessage());
        }
        if (report.length() > 0) {
            throw new ValidationException("Backup file failed the integrity check: " + report);
        }
        return "Backup verified: " + backupFile.getFileName();
    }

    public void restore(Path backupFile) throws IOException {
        verifyBackup(backupFile);
        Files.copy(backupFile, DatabaseManager.get().getDatabasePath(), StandardCopyOption.REPLACE_EXISTING);
        for (String key : CONFIG_KEYS) {
            String value = repository.get(key, null);
            if (value != null && !value.isEmpty()) {
                AppConfig.set(key, value);
            }
        }
        eventBus.publish(DataEvents.SETTINGS);
        publishAll();
    }

    private int intSetting(String key, int fallback, int min, int max) {
        try {
            int value = Integer.parseInt(get(key, String.valueOf(fallback)).trim());
            return Math.max(min, Math.min(max, value));
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private void publishAll() {
        String[] entities = {DataEvents.SUBJECTS, DataEvents.SCHEDULES, DataEvents.TASKS, DataEvents.GOALS,
                DataEvents.FOLDERS, DataEvents.DOCUMENTS, DataEvents.TAGS, DataEvents.POMODORO,
                DataEvents.REMINDERS};
        for (String entity : entities) {
            eventBus.publish(entity);
        }
    }
}
