package com.studyworkspace.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class MigrationBackup {
    private static final byte[] SQLITE_HEADER = "SQLite format 3\u0000".getBytes(StandardCharsets.US_ASCII);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private MigrationBackup() {
    }

    public static Path create(Path databasePath, Path backupDir, int fromVersion, int toVersion) throws IOException, SQLException {
        Files.createDirectories(backupDir);
        String baseName = "studyspace-pre-v" + toVersion + "-" + LocalDateTime.now().format(STAMP);
        Path target = null;
        int suffix = 0;
        while (target == null) {
            String name = suffix == 0 ? baseName + ".db" : baseName + "-" + suffix + ".db";
            Path candidate = backupDir.resolve(name);
            try {
                Files.copy(databasePath, candidate, StandardCopyOption.COPY_ATTRIBUTES);
                target = candidate;
            } catch (FileAlreadyExistsException e) {
                suffix++;
            }
        }
        try {
            verify(target, fromVersion);
            return target;
        } catch (IOException | SQLException e) {
            Files.deleteIfExists(target);
            throw e;
        }
    }

    static void verify(Path backupPath, int expectedVersion) throws IOException, SQLException {
        if (!Files.isRegularFile(backupPath) || Files.size(backupPath) < SQLITE_HEADER.length) {
            throw new IOException("Backup file is missing or truncated: " + backupPath);
        }
        byte[] header = new byte[SQLITE_HEADER.length];
        try (InputStream input = Files.newInputStream(backupPath)) {
            int read = input.read(header);
            if (read != SQLITE_HEADER.length) {
                throw new IOException("Backup header is incomplete");
            }
        }
        for (int i = 0; i < SQLITE_HEADER.length; i++) {
            if (header[i] != SQLITE_HEADER[i]) {
                throw new IOException("Backup is not a SQLite database");
            }
        }
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + backupPath.toAbsolutePath());
             Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA query_only = ON");
            try (ResultSet rs = statement.executeQuery("PRAGMA integrity_check")) {
                if (!rs.next() || !"ok".equalsIgnoreCase(rs.getString(1))) {
                    throw new SQLException("Backup integrity check failed");
                }
            }
            try (ResultSet rs = statement.executeQuery("PRAGMA foreign_key_check")) {
                if (rs.next()) {
                    throw new SQLException("Backup foreign key check failed at table " + rs.getString(1));
                }
            }
            int version = version(connection);
            if (version != expectedVersion) {
                throw new SQLException("Backup schema version is " + version + ", expected " + expectedVersion);
            }
        }
    }

    private static int version(Connection connection) throws SQLException {
        try (ResultSet rs = connection.createStatement().executeQuery(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'schema_version'")) {
            if (!rs.next()) {
                return 0;
            }
        }
        try (ResultSet rs = connection.createStatement().executeQuery("SELECT MAX(version) FROM schema_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
