package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.model.ActivityLog;
import com.studyworkspace.utils.DateUtils;

public class ActivityRepository extends JdbcRepository {
    public void log(String entityType, int entityId, String action, String summary) {
        execute(connection -> log(connection, entityType, entityId, action, summary));
    }

    public void log(Connection connection, String entityType, int entityId, String action, String summary) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO activity_logs(entity_type, entity_id, action, summary, created_at) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, entityType);
            ps.setInt(2, entityId);
            ps.setString(3, action);
            ps.setString(4, summary == null ? "" : summary);
            ps.setString(5, LocalDateTime.now().toString());
            ps.executeUpdate();
        }
    }

    public List<ActivityLog> recent(int limit) {
        return query(connection -> {
            List<ActivityLog> result = new ArrayList<ActivityLog>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT * FROM activity_logs ORDER BY created_at DESC, id DESC LIMIT ?")) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ActivityLog log = new ActivityLog();
                        log.setId(rs.getInt("id"));
                        log.setEntityType(nullableString(rs, "entity_type"));
                        log.setEntityId(rs.getInt("entity_id"));
                        log.setAction(nullableString(rs, "action"));
                        log.setSummary(nullableString(rs, "summary"));
                        log.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
                        result.add(log);
                    }
                }
            }
            return result;
        });
    }

    public void deleteById(int id) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM activity_logs WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        });
    }

    public void clear() {
        execute(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("DELETE FROM activity_logs");
            }
        });
    }
}
