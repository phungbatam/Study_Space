package com.studyworkspace.database;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class DatabaseInitializer {
    private DatabaseInitializer() {
    }

    public static void initialize(Connection connection) throws SQLException {
        applyMigrations(connection, Migrations.all());
    }

    static void applyMigrations(Connection connection, Map<Integer, String[]> migrations) throws SQLException {
        try (java.sql.Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS schema_version (version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL)");
        }
        int current = currentVersion(connection);
        verifyIntegrity(connection);
        List<Integer> versions = new ArrayList<Integer>(migrations.keySet());
        Collections.sort(versions);
        for (Integer version : versions) {
            if (version == null || version.intValue() <= current) {
                continue;
            }
            connection.setAutoCommit(false);
            try {
                for (String sql : migrations.get(version)) {
                    try (java.sql.Statement statement = connection.createStatement()) {
                        statement.execute(sql);
                    }
                }
                try (java.sql.PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO schema_version(version, applied_at) VALUES (?, ?)")) {
                    ps.setInt(1, version.intValue());
                    ps.setString(2, LocalDateTime.now().toString());
                    ps.executeUpdate();
                }
                verifyIntegrity(connection);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public static int currentVersion(Connection connection) throws SQLException {
        try (java.sql.PreparedStatement ps = connection.prepareStatement("SELECT MAX(version) FROM schema_version");
             java.sql.ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void verifyIntegrity(Connection connection) throws SQLException {
        try (java.sql.Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA foreign_key_check")) {
            if (rs.next()) {
                throw new SQLException("Foreign key check failed at table " + rs.getString(1)
                        + ", row " + rs.getString(2) + ", parent " + rs.getString(3));
            }
        }
        try (java.sql.Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA integrity_check")) {
            if (!rs.next()) {
                throw new SQLException("Integrity check returned no result");
            }
            String result = rs.getString(1);
            if (!"ok".equalsIgnoreCase(result)) {
                throw new SQLException("Integrity check failed: " + result);
            }
        }
    }
}
