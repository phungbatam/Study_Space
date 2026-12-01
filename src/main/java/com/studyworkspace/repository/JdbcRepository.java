package com.studyworkspace.repository;

import java.sql.Connection;

import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.database.DbConsumer;
import com.studyworkspace.database.DbWork;

public abstract class JdbcRepository {
    protected <T> T query(DbWork<T> work) {
        try (Connection connection = DatabaseManager.get().newConnection()) {
            return work.execute(connection);
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException("Database query failed: " + e.getMessage(), e);
        }
    }

    protected <T> T update(DbWork<T> work) {
        return DatabaseManager.get().inTransaction(work);
    }

    protected void execute(DbConsumer work) {
        DatabaseManager.get().inTransaction(work);
    }

    protected static String nullableString(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        String value = rs.getString(column);
        return value == null ? "" : value;
    }
}
