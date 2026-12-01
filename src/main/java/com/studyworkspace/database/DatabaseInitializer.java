package com.studyworkspace.database;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DatabaseInitializer {
    private DatabaseInitializer() {
    }

    public static void initialize(Connection connection) throws SQLException {
        try (java.sql.Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS schema_version (version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL)");
        }
        Map<Integer, String[]> migrations = Migrations.all();
        int current = currentVersion(connection);
        for (Map.Entry<Integer, String[]> entry : migrations.entrySet()) {
            if (entry.getKey() <= current) {
                continue;
            }
            connection.setAutoCommit(false);
            try {
                for (String sql : entry.getValue()) {
                    try (java.sql.Statement statement = connection.createStatement()) {
                        statement.execute(sql);
                    }
                }
                try (java.sql.PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO schema_version(version, applied_at) VALUES (?, ?)")) {
                    ps.setInt(1, entry.getKey());
                    ps.setString(2, LocalDateTime.now().toString());
                    ps.executeUpdate();
                }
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
}
