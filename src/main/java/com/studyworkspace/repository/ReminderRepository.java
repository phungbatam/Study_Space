package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.model.Reminder;
import com.studyworkspace.model.ReminderStatus;
import com.studyworkspace.utils.DateUtils;

public class ReminderRepository extends JdbcRepository {
    private static final String SELECT = "SELECT r.*, t.title AS task_title, t.due_at " +
            "FROM reminders r JOIN tasks t ON t.id = r.task_id";

    public void setForTask(Connection connection, int taskId, LocalDateTime remindAt) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM reminders WHERE task_id = ?")) {
            ps.setInt(1, taskId);
            ps.executeUpdate();
        }
        if (remindAt == null) {
            return;
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO reminders(task_id, remind_at, status, created_at, sent_at) VALUES (?, ?, 'PENDING', ?, NULL)")) {
            ps.setInt(1, taskId);
            ps.setString(2, DateUtils.toStorage(remindAt));
            ps.setString(3, LocalDateTime.now().toString());
            ps.executeUpdate();
        }
    }

    public void setForTask(int taskId, LocalDateTime remindAt) {
        execute(connection -> setForTask(connection, taskId, remindAt));
    }

    public List<Reminder> findDue(LocalDateTime from, LocalDateTime to) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    SELECT + " WHERE r.status IN ('PENDING', 'SNOOZED') AND r.remind_at BETWEEN ? AND ? " +
                            "ORDER BY r.remind_at")) {
                ps.setString(1, DateUtils.toStorage(from));
                ps.setString(2, DateUtils.toStorage(to));
                return collect(ps);
            }
        });
    }

    public Integer leadForTask(int taskId) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT t.due_at, r.remind_at FROM reminders r JOIN tasks t ON t.id = r.task_id " +
                            "WHERE r.task_id = ? AND r.status IN ('PENDING', 'SNOOZED')")) {
                ps.setInt(1, taskId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    java.time.LocalDateTime due = DateUtils.parseDateTime(rs.getString("due_at"));
                    java.time.LocalDateTime remind = DateUtils.parseDateTime(rs.getString("remind_at"));
                    if (due == null || remind == null) {
                        return null;
                    }
                    return (int) java.time.Duration.between(remind, due).toMinutes();
                }
            }
        });
    }

    public List<Reminder> findAll(int limit) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY r.remind_at DESC LIMIT ?")) {
                ps.setInt(1, limit);
                return collect(ps);
            }
        });
    }

    public void updateStatus(int id, ReminderStatus status) {
        execute(connection -> {
            String sentAt = status == ReminderStatus.SENT ? LocalDateTime.now().toString() : null;
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE reminders SET status = ?, sent_at = COALESCE(?, sent_at) WHERE id = ?")) {
                ps.setString(1, status.name());
                ps.setString(2, sentAt);
                ps.setInt(3, id);
                ps.executeUpdate();
            }
        });
    }

    public void reschedule(int id, LocalDateTime remindAt) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE reminders SET remind_at = ?, status = 'SNOOZED' WHERE id = ?")) {
                ps.setString(1, DateUtils.toStorage(remindAt));
                ps.setInt(2, id);
                ps.executeUpdate();
            }
        });
    }

    private List<Reminder> collect(PreparedStatement ps) throws SQLException {
        List<Reminder> result = new ArrayList<Reminder>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Reminder reminder = new Reminder();
                reminder.setId(rs.getInt("id"));
                reminder.setTaskId(rs.getInt("task_id"));
                reminder.setTaskTitle(nullableString(rs, "task_title"));
                reminder.setDueAt(DateUtils.parseDateTime(rs.getString("due_at")));
                reminder.setRemindAt(DateUtils.parseDateTime(rs.getString("remind_at")));
                reminder.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
                reminder.setSentAt(DateUtils.parseDateTime(rs.getString("sent_at")));
                try {
                    reminder.setStatus(ReminderStatus.valueOf(nullableString(rs, "status")));
                } catch (IllegalArgumentException e) {
                    reminder.setStatus(ReminderStatus.PENDING);
                }
                result.add(reminder);
            }
        }
        return result;
    }
}
