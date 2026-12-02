package com.studyworkspace.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

public final class DatabaseBootstrap {
    private DatabaseBootstrap() {
    }

    public static Path initialize(Path databasePath, Path backupDir) {
        return initialize(databasePath, backupDir, Migrations.all());
    }

    static Path initialize(Path databasePath, Path backupDir, Map<Integer, String[]> migrations) {
        try {
            Path parent = databasePath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            int current = version(databasePath);
            int latest = latestVersion(migrations);
            if (current > latest) {
                throw new IllegalStateException("Database schema v" + current
                        + " is newer than this application supports (v" + latest + ")");
            }
            Path backup = null;
            boolean hasExistingData = Files.isRegularFile(databasePath) && Files.size(databasePath) > 0;
            if (current < latest && hasExistingData) {
                Path targetDir = backupDir != null ? backupDir : databasePath.toAbsolutePath().getParent().resolve("backups");
                backup = MigrationBackup.create(databasePath, targetDir, current, latest);
            }
            try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath.toAbsolutePath())) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys = ON");
                    statement.execute("PRAGMA busy_timeout = 5000");
                }
                DatabaseInitializer.applyMigrations(connection, migrations);
            }
            return backup;
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("Cannot initialize database: " + e.getMessage(), e);
        }
    }

    private static int latestVersion(Map<Integer, String[]> migrations) {
        int latest = 0;
        for (Integer version : migrations.keySet()) {
            if (version != null && version.intValue() > latest) {
                latest = version.intValue();
            }
        }
        return latest;
    }

    public static int version(Path databasePath) throws SQLException, IOException {
        if (!Files.isRegularFile(databasePath) || Files.size(databasePath) == 0) {
            return 0;
        }
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath.toAbsolutePath());
             Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA query_only = ON");
            try (ResultSet rs = statement.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'schema_version'")) {
                if (!rs.next()) {
                    return 0;
                }
            }
            try (ResultSet rs = statement.executeQuery("SELECT MAX(version) FROM schema_version")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }
}
