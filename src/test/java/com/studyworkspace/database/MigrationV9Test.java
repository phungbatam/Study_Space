package com.studyworkspace.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigrationV9Test {
    @TempDir
    Path tempDir;

    @Test
    void migratesV8PreservesDataAndCreatesVerifiedBackup() throws Exception {
        Path database = tempDir.resolve("studyspace.db");
        createV8(database);
        int tasksBefore = count(database, "tasks");
        int schedulesBefore = count(database, "schedules");
        int sessionsBefore = count(database, "study_sessions");
        int activityBefore = count(database, "activity_logs");

        Path backup = DatabaseBootstrap.initialize(database, tempDir.resolve("backups"), upTo(9));

        assertNotNull(backup);
        assertTrue(Files.isRegularFile(backup));
        assertTrue(backup.getFileName().toString().startsWith("studyspace-pre-v9-"));
        MigrationBackup.verify(backup, 8);
        assertEquals(8, DatabaseBootstrap.version(backup));
        assertEquals(9, DatabaseBootstrap.version(database));
        assertEquals(8, version(backup));
        assertEquals(tasksBefore, count(database, "tasks"));
        assertEquals(schedulesBefore, count(database, "schedules"));
        assertEquals(sessionsBefore, count(database, "study_sessions"));
        assertEquals(activityBefore, count(database, "activity_logs"));
        assertEquals(1, count(database, "reminders"));
        assertEquals(1, count(database, "notification_jobs"));
        assertTrue(hasColumn(database, "schedules", "timetable_id"));
        assertTrue(hasColumn(database, "schedules", "room"));
        assertTrue(hasColumn(database, "schedules", "teacher"));
        assertTrue(hasColumn(database, "schedules", "period_start"));
        assertTrue(hasColumn(database, "schedules", "period_end"));
        assertTrue(hasColumn(database, "tasks", "plan_date"));
        assertTrue(hasColumn(database, "tasks", "start_at"));
        assertTrue(hasColumn(database, "tasks", "reminder_lead_minutes"));
        assertTrue(hasColumn(database, "tasks", "reminder_reference"));
        assertTrue(hasColumn(database, "schedule_exceptions", "override_start_ts"));
        assertTrue(hasColumn(database, "schedule_exceptions", "override_title"));
        assertTrue(hasColumn(database, "notification_jobs", "dedupe_key"));
        assertTrue(hasColumn(database, "timetables", "active"));
        assertTrue(hasColumn(database, "timetable_periods", "start_time"));
        assertEquals("10", setting(database, "notifications.graceMinutes"));
        try (Connection connection = open(database)) {
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery(
                         "SELECT kind, entity_type, entity_id, title, status, dedupe_key FROM notification_jobs")) {
                assertTrue(rs.next());
                assertEquals("TASK_DEADLINE", rs.getString("kind"));
                assertEquals("TASK", rs.getString("entity_type"));
                assertEquals(1, rs.getInt("entity_id"));
                assertEquals("Homework", rs.getString("title"));
                assertEquals("PENDING", rs.getString("status"));
                assertEquals("task:1:deadline", rs.getString("dedupe_key"));
            }
            assertTrue(foreignKeyCheck(connection).isEmpty());
            assertEquals("ok", integrityCheck(connection));
        }
    }

    @Test
    void failedMigrationRollsBackAndKeepsVerifiedBackup() throws Exception {
        Path database = tempDir.resolve("rollback.db");
        createV8(database);
        int tasksBefore = count(database, "tasks");
        Path backups = tempDir.resolve("rollback-backups");
        Map<Integer, String[]> migrations = new LinkedHashMap<Integer, String[]>(Migrations.all());
        migrations.put(9, new String[]{
                "ALTER TABLE tasks ADD COLUMN plan_date TEXT",
                "ALTER TABLE missing_table ADD COLUMN broken TEXT"
        });

        assertThrows(IllegalStateException.class,
                () -> DatabaseBootstrap.initialize(database, backups, migrations));

        assertEquals(8, DatabaseBootstrap.version(database));
        assertEquals(tasksBefore, count(database, "tasks"));
        assertFalse(hasColumn(database, "tasks", "plan_date"));
        try (java.util.stream.Stream<Path> files = Files.list(backups)) {
            Path backup = files.filter(Files::isRegularFile).findFirst().orElse(null);
            assertNotNull(backup);
            MigrationBackup.verify(backup, 8);
        }
    }

    @Test
    void backupNamesNeverOverwriteEachOther() throws Exception {
        Path database = tempDir.resolve("unique.db");
        createV8(database);
        Path backups = tempDir.resolve("unique-backups");

        Path first = MigrationBackup.create(database, backups, 8, 9);
        Path second = MigrationBackup.create(database, backups, 8, 9);

        assertNotEquals(first, second);
        assertTrue(Files.isRegularFile(first));
        assertTrue(Files.isRegularFile(second));
        MigrationBackup.verify(first, 8);
        MigrationBackup.verify(second, 8);
    }

    @Test
    void migratesCopyOfActualDatabaseWhenAvailable() throws Exception {
        Path actual = actualDatabasePath();
        assumeTrue(actual != null && Files.isRegularFile(actual), "Actual database is unavailable");
        assumeTrue(DatabaseBootstrap.version(actual) == 8, "Actual database is not at schema v8");

        Path database = tempDir.resolve("actual-copy.db");
        Files.copy(actual, database);
        int tasksBefore = count(database, "tasks");
        int schedulesBefore = count(database, "schedules");
        int sessionsBefore = count(database, "study_sessions");
        int activityBefore = count(database, "activity_logs");
        int remindersBefore = count(database, "reminders");

        Path backup = DatabaseBootstrap.initialize(database, tempDir.resolve("actual-backups"), upTo(9));

        assertNotNull(backup);
        MigrationBackup.verify(backup, 8);
        assertEquals(9, DatabaseBootstrap.version(database));
        assertEquals(8, DatabaseBootstrap.version(actual));
        assertEquals(tasksBefore, count(database, "tasks"));
        assertEquals(schedulesBefore, count(database, "schedules"));
        assertEquals(sessionsBefore, count(database, "study_sessions"));
        assertEquals(activityBefore, count(database, "activity_logs"));
        assertEquals(remindersBefore, count(database, "reminders"));
        assertTrue(count(database, "notification_jobs") >= remindersBefore);
        try (Connection connection = open(database)) {
            assertTrue(foreignKeyCheck(connection).isEmpty());
            assertEquals("ok", integrityCheck(connection));
        }
    }

    private void createV8(Path database) throws Exception {
        try (Connection connection = open(database)) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS schema_version " +
                        "(version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL)");
            }
            Map<Integer, String[]> migrations = Migrations.all();
            for (int version = 1; version <= 8; version++) {
                for (String sql : migrations.get(version)) {
                    try (Statement statement = connection.createStatement()) {
                        statement.execute(sql);
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO schema_version(version, applied_at) VALUES (?, ?)")) {
                    ps.setInt(1, version);
                    ps.setString(2, LocalDateTime.now().toString());
                    ps.executeUpdate();
                }
            }
            String now = LocalDateTime.now().toString();
            execute(connection, "INSERT INTO subjects(id, name, description, color, goal, notes, created_at, updated_at) " +
                    "VALUES (1, 'Mathematics', '', '#6366F1', '', '', ?, ?)", now, now);
            execute(connection, "INSERT INTO tasks(id, subject_id, title, description, notes, created_at, due_at, " +
                            "priority, status, completed_at, updated_at) VALUES (1, 1, 'Homework', '', '', ?, ?, " +
                            "'HIGH', 'NOT_STARTED', NULL, ?)",
                    now, LocalDateTime.now().plusDays(2).toString(), now);
            execute(connection, "INSERT INTO schedules(id, subject_id, title, description, notes, start_ts, end_ts, " +
                            "color, priority, status, recurrence, recurrence_interval, custom_days, recurrence_end, " +
                            "created_at, updated_at) VALUES (1, 1, 'Algebra', '', '', ?, ?, '#6366F1', 'MEDIUM', " +
                            "'UPCOMING', 'WEEKLY', 1, '', NULL, ?, ?)",
                    LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).toString(),
                    LocalDateTime.now().plusDays(1).withHour(9).withMinute(30).toString(), now, now);
            execute(connection, "INSERT INTO schedule_exceptions(schedule_id, occurrence_start, status, notes, is_deleted) " +
                            "VALUES (1, ?, 'UPCOMING', 'keep', 0)",
                    LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).toString());
            execute(connection, "INSERT INTO reminders(id, task_id, remind_at, status, created_at, sent_at) " +
                            "VALUES (1, 1, ?, 'PENDING', ?, NULL)",
                    LocalDateTime.now().plusDays(1).toString(), now);
            execute(connection, "INSERT INTO study_sessions(id, subject_id, schedule_id, occurrence_start, start_ts, end_ts, " +
                            "duration_minutes, notes, created_at) VALUES (1, 1, 1, ?, ?, ?, 90, 'session', ?)",
                    LocalDateTime.now().minusDays(1).withHour(8).withMinute(0).toString(),
                    LocalDateTime.now().minusDays(1).withHour(8).withMinute(0).toString(),
                    LocalDateTime.now().minusDays(1).withHour(9).withMinute(30).toString(), now);
            execute(connection, "INSERT INTO activity_logs(entity_type, entity_id, action, summary, created_at) " +
                    "VALUES ('TASK', 1, 'CREATE', 'Homework', ?)", now);
            connection.commit();
        }
    }

    private Connection open(Path database) throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
        return connection;
    }

    private void execute(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            ps.executeUpdate();
        }
    }

    private int count(Path database, String table) throws SQLException {
        try (Connection connection = open(database);
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private int version(Path database) throws SQLException {
        try (Connection connection = open(database);
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT MAX(version) FROM schema_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private String setting(Path database, String key) throws SQLException {
        try (Connection connection = open(database);
             PreparedStatement ps = connection.prepareStatement("SELECT value FROM settings WHERE key = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private boolean hasColumn(Path database, String table, String column) throws SQLException {
        try (Connection connection = open(database);
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    return true;
                }
            }
            return false;
        }
    }

    private String foreignKeyCheck(Connection connection) throws SQLException {
        StringBuilder result = new StringBuilder();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA foreign_key_check")) {
            while (rs.next()) {
                result.append(rs.getString(1)).append(':').append(rs.getString(2)).append(' ');
            }
        }
        return result.toString();
    }

    private String integrityCheck(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA integrity_check")) {
            return rs.next() ? rs.getString(1) : "missing";
        }
    }

    static Map<Integer, String[]> upTo(int maxVersion) {
        Map<Integer, String[]> migrations = new LinkedHashMap<Integer, String[]>(Migrations.all());
        for (Integer version : new java.util.ArrayList<Integer>(migrations.keySet())) {
            if (version.intValue() > maxVersion) {
                migrations.remove(version);
            }
        }
        return migrations;
    }

    private Path actualDatabasePath() {
        String override = System.getProperty("studyspace.actualDb");
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override);
        }
        String profile = System.getenv("USERPROFILE");
        if (profile != null && !profile.trim().isEmpty()) {
            return Paths.get(profile, ".studyspace", "studyspace.db");
        }
        String home = System.getProperty("user.home");
        return home == null ? null : Paths.get(home, ".studyspace", "studyspace.db");
    }
}
