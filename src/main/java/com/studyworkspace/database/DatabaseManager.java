package com.studyworkspace.database;

import com.studyworkspace.config.AppConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseManager {
    private static DatabaseManager instance;
    private final Path databasePath;

    private DatabaseManager(Path databasePath) {
        this.databasePath = databasePath;
    }

    public static synchronized DatabaseManager initialize(Path path) {
        if (instance != null) {
            return instance;
        }
        DatabaseManager manager = new DatabaseManager(path);
        try {
            DatabaseBootstrap.initialize(path, AppConfig.getBackupDir());
            instance = manager;
            return instance;
        } catch (RuntimeException e) {
            instance = null;
            throw e;
        }
    }

    public static DatabaseManager get() {
        if (instance == null) {
            return initialize(com.studyworkspace.config.AppConfig.getDatabasePath());
        }
        return instance;
    }

    public Path getDatabasePath() {
        return databasePath;
    }

    public Connection newConnection() {
        try {
            Path parent = databasePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath.toAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA busy_timeout = 5000");
            }
            return connection;
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("Cannot open database connection: " + e.getMessage(), e);
        }
    }

    public <T> T inTransaction(DbWork<T> work) {
        try (Connection connection = newConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.execute(connection);
                connection.commit();
                return result;
            } catch (Exception e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot manage transaction: " + e.getMessage(), e);
        }
    }

    public void inTransaction(DbConsumer work) {
        inTransaction(connection -> {
            work.execute(connection);
            return null;
        });
    }
}
