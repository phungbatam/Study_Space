package com.studyworkspace.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigrationV10Test {
    @TempDir
    Path tempDir;

    @Test
    void migratesV9PreservesDataAndAddsPlannerSchema() throws Exception {
        Path database = tempDir.resolve("studyspace.db");
        createV9(database);
        Path backups = tempDir.resolve("backups");

        Path backup = DatabaseBootstrap.initialize(database, backups, MigrationV9Test.upTo(10));

        assertNotNull(backup);
        assertTrue(Files.isRegularFile(backup));
        assertTrue(backup.getFileName().toString().startsWith("studyspace-pre-v10-"));
        MigrationBackup.verify(backup, 9);
        assertEquals(9, DatabaseBootstrap.version(backup));
        assertEquals(10, DatabaseBootstrap.version(database));

        assertEquals(1, count(database, "subjects"));
        assertEquals(1, count(database, "tasks"));
        assertEquals(1, count(database, "study_sessions"));

        assertTrue(hasColumn(database, "tasks", "estimated_minutes"));
        assertTrue(hasColumn(database, "tasks", "actual_minutes"));
        assertTrue(hasColumn(database, "tasks", "sort_order"));
        assertTrue(hasColumn(database, "tasks", "parent_task_id"));
        assertTrue(hasColumn(database, "subjects", "teacher"));
        assertTrue(hasColumn(database, "subjects", "icon"));
        assertTrue(hasColumn(database, "subjects", "objectives"));
        assertTrue(hasColumn(database, "study_sessions", "goal"));
        assertTrue(hasColumn(database, "study_sessions", "rating"));
        assertTrue(hasColumn(database, "study_sessions", "mood"));
        assertTrue(tableExists(database, "task_dependencies"));
        assertTrue(tableExists(database, "subject_topics"));

        try (Connection connection = open(database)) {
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery(
                         "SELECT sort_order, estimated_minutes, parent_task_id FROM tasks WHERE id = 1")) {
                assertTrue(rs.next());
                assertEquals(0, rs.getInt("sort_order"));
                assertEquals(0, rs.getInt("estimated_minutes"));
                assertTrue(rs.wasNull());
                assertEquals(0, rs.getInt("parent_task_id"));
                assertTrue(rs.wasNull());
            }
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT icon FROM subjects WHERE id = 1")) {
                assertTrue(rs.next());
                assertEquals("book", rs.getString("icon"));
            }
            assertTrue(foreignKeyCheck(connection).isEmpty());
            assertEquals("ok", integrityCheck(connection));
        }
    }

    private void createV9(Path database) throws Exception {
        try (Connection connection = open(database)) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS schema_version " +
                        "(version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL)");
            }
            Map<Integer, String[]> migrations = MigrationV9Test.upTo(9);
            for (int version = 1; version <= 9; version++) {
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
            execute(connection, "INSERT INTO study_sessions(id, subject_id, start_ts, end_ts, duration_minutes, " +
                            "notes, created_at) VALUES (1, 1, ?, ?, 45, 'focus', ?)",
                    LocalDateTime.now().minusHours(2).toString(),
                    LocalDateTime.now().minusHours(1).toString(), now);
            connection.commit();
        }
    }

    private Connection open(Path database) throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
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

    private boolean tableExists(Path database, String table) throws SQLException {
        try (Connection connection = open(database);
             PreparedStatement ps = connection.prepareStatement(
                     "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            ps.setString(1, table);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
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
}
