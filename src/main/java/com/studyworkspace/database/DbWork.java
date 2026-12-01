package com.studyworkspace.database;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface DbWork<T> {
    T execute(Connection connection) throws SQLException;
}
