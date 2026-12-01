package com.studyworkspace.database;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface DbConsumer {
    void execute(Connection connection) throws SQLException;
}
