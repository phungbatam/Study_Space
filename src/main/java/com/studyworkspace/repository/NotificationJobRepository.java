package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studyworkspace.model.NotificationEntityType;
import com.studyworkspace.model.NotificationJob;
import com.studyworkspace.model.NotificationKind;
import com.studyworkspace.model.NotificationStatus;
import com.studyworkspace.utils.DateUtils;

public class NotificationJobRepository extends JdbcRepository {
    private static final String SELECT = "SELECT * FROM notification_jobs";

    public Optional<NotificationJob> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<NotificationJob> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<NotificationJob> findByDedupeKey(String dedupeKey) {
        return query(connection -> findByDedupeKey(connection, dedupeKey));
    }

    public Optional<NotificationJob> findByDedupeKey(Connection connection, String dedupeKey) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE dedupe_key = ?")) {
            ps.setString(1, dedupeKey);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<NotificationJob> findDue(LocalDateTime from, LocalDateTime to) {
        return query(connection -> findDue(connection, from, to));
    }

    public List<NotificationJob> findDue(Connection connection, LocalDateTime from, LocalDateTime to) throws SQLException {
        List<NotificationJob> result = new ArrayList<NotificationJob>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE (status = 'PENDING' AND fire_at BETWEEN ? AND ?) " +
                "OR (status = 'SNOOZED' AND snooze_until BETWEEN ? AND ?) " +
                "ORDER BY CASE WHEN status = 'SNOOZED' THEN snooze_until ELSE fire_at END")) {
            ps.setString(1, DateUtils.toStorage(from));
            ps.setString(2, DateUtils.toStorage(to));
            ps.setString(3, DateUtils.toStorage(from));
            ps.setString(4, DateUtils.toStorage(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public List<NotificationJob> findByEntity(NotificationEntityType entityType, int entityId) {
        return query(connection -> findByEntity(connection, entityType, entityId));
    }

    public List<NotificationJob> findByEntity(Connection connection, NotificationEntityType entityType, int entityId)
            throws SQLException {
        List<NotificationJob> result = new ArrayList<NotificationJob>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE entity_type = ? AND entity_id = ? ORDER BY id")) {
            ps.setString(1, entityType.name());
            ps.setInt(2, entityId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public List<NotificationJob> findStale(LocalDateTime before, int limit) {
        return query(connection -> findStale(connection, before, limit));
    }

    public List<NotificationJob> findStale(Connection connection, LocalDateTime before, int limit) throws SQLException {
        List<NotificationJob> result = new ArrayList<NotificationJob>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE (status = 'PENDING' AND fire_at < ?) " +
                "OR (status = 'SNOOZED' AND snooze_until < ?) ORDER BY id LIMIT ?")) {
            ps.setString(1, DateUtils.toStorage(before));
            ps.setString(2, DateUtils.toStorage(before));
            ps.setInt(3, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public List<NotificationJob> findAll(int limit) {
        return query(connection -> findAll(connection, limit));
    }

    public List<NotificationJob> findAll(Connection connection, int limit) throws SQLException {
        List<NotificationJob> result = new ArrayList<NotificationJob>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY id DESC LIMIT ?")) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public int insert(NotificationJob job) {
        return update(connection -> insert(connection, job, false));
    }

    public int insert(Connection connection, NotificationJob job) throws SQLException {
        return insert(connection, job, false);
    }

    public int insertOrIgnore(NotificationJob job) {
        return update(connection -> insert(connection, job, true));
    }

    public int insertOrIgnore(Connection connection, NotificationJob job) throws SQLException {
        return insert(connection, job, true);
    }

    private int insert(Connection connection, NotificationJob job, boolean ignoreDuplicates) throws SQLException {
        String sql = (ignoreDuplicates ? "INSERT OR IGNORE" : "INSERT") +
                " INTO notification_jobs(kind, entity_type, entity_id, occurrence_key, fire_at, status, title, body, " +
                "dedupe_key, created_at, sent_at, snooze_until) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, job.getKind().name());
            ps.setString(2, job.getEntityType().name());
            ps.setInt(3, job.getEntityId());
            ps.setString(4, job.getOccurrenceKey());
            ps.setString(5, DateUtils.toStorage(job.getFireAt()));
            ps.setString(6, job.getStatus().name());
            ps.setString(7, job.getTitle());
            ps.setString(8, job.getBody());
            ps.setString(9, job.getDedupeKey());
            ps.setString(10, DateUtils.toStorage(job.getCreatedAt() == null ? LocalDateTime.now() : job.getCreatedAt()));
            ps.setString(11, DateUtils.toStorage(job.getSentAt()));
            ps.setString(12, DateUtils.toStorage(job.getSnoozeUntil()));
            int changed = ps.executeUpdate();
            if (changed == 0) {
                return 0;
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void updateStatus(int id, NotificationStatus status) {
        execute(connection -> updateStatus(connection, id, status));
    }

    public void updateStatus(Connection connection, int id, NotificationStatus status) throws SQLException {
        if (status == NotificationStatus.SENT) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE notification_jobs SET status = ?, sent_at = ? WHERE id = ?")) {
                ps.setString(1, status.name());
                ps.setString(2, LocalDateTime.now().toString());
                ps.setInt(3, id);
                ps.executeUpdate();
            }
            return;
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE notification_jobs SET status = ? WHERE id = ?")) {
            ps.setString(1, status.name());
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void reschedule(int id, LocalDateTime fireAt) {
        execute(connection -> reschedule(connection, id, fireAt));
    }

    public void reschedule(Connection connection, int id, LocalDateTime fireAt) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE notification_jobs SET status = 'PENDING', fire_at = ?, snooze_until = NULL WHERE id = ?")) {
            ps.setString(1, DateUtils.toStorage(fireAt));
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void snooze(int id, LocalDateTime until) {
        execute(connection -> snooze(connection, id, until));
    }

    public void snooze(Connection connection, int id, LocalDateTime until) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE notification_jobs SET status = 'SNOOZED', snooze_until = ? WHERE id = ?")) {
            ps.setString(1, DateUtils.toStorage(until));
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    private NotificationJob map(ResultSet rs) throws SQLException {
        NotificationJob job = new NotificationJob();
        job.setId(rs.getInt("id"));
        job.setKind(parseKind(rs.getString("kind")));
        job.setEntityType(parseEntityType(rs.getString("entity_type")));
        job.setEntityId(rs.getInt("entity_id"));
        job.setOccurrenceKey(nullableString(rs, "occurrence_key"));
        job.setFireAt(DateUtils.parseDateTime(rs.getString("fire_at")));
        job.setStatus(parseStatus(rs.getString("status")));
        job.setTitle(nullableString(rs, "title"));
        job.setBody(nullableString(rs, "body"));
        job.setDedupeKey(nullableString(rs, "dedupe_key"));
        job.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        job.setSentAt(DateUtils.parseDateTime(rs.getString("sent_at")));
        job.setSnoozeUntil(DateUtils.parseDateTime(rs.getString("snooze_until")));
        return job;
    }

    private static NotificationKind parseKind(String value) {
        try {
            return NotificationKind.valueOf(value == null ? "TASK_DEADLINE" : value);
        } catch (IllegalArgumentException e) {
            return NotificationKind.TASK_DEADLINE;
        }
    }

    private static NotificationEntityType parseEntityType(String value) {
        try {
            return NotificationEntityType.valueOf(value == null ? "TASK" : value);
        } catch (IllegalArgumentException e) {
            return NotificationEntityType.TASK;
        }
    }

    private static NotificationStatus parseStatus(String value) {
        try {
            return NotificationStatus.valueOf(value == null ? "PENDING" : value);
        } catch (IllegalArgumentException e) {
            return NotificationStatus.PENDING;
        }
    }
}
