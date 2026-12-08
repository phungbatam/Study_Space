package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.model.PomodoroMode;
import com.studyworkspace.model.PomodoroSession;
import com.studyworkspace.utils.DateUtils;

public class PomodoroSessionRepository extends JdbcRepository {
    private static final String SELECT = "SELECT ps.*, COALESCE(sub.name, '') AS subject_name, " +
            "COALESCE(top.name, '') AS topic_name, COALESCE(t.title, '') AS task_title FROM pomodoro_sessions ps " +
            "LEFT JOIN subjects sub ON sub.id = ps.subject_id " +
            "LEFT JOIN subject_topics top ON top.id = ps.topic_id " +
            "LEFT JOIN tasks t ON t.id = ps.task_id";

    public int insert(PomodoroSession session) {
        return update(connection -> insert(connection, session));
    }

    public int insert(Connection connection, PomodoroSession session) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO pomodoro_sessions(subject_id, topic_id, task_id, mode, start_ts, end_ts, duration_minutes, " +
                        "completed, notes, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            if (session.getSubjectId() == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
            } else {
                ps.setInt(1, session.getSubjectId());
            }
            if (session.getTopicId() == null) {
                ps.setNull(2, java.sql.Types.INTEGER);
            } else {
                ps.setInt(2, session.getTopicId());
            }
            if (session.getTaskId() == null) {
                ps.setNull(3, java.sql.Types.INTEGER);
            } else {
                ps.setInt(3, session.getTaskId());
            }
            ps.setString(4, session.getMode().name());
            ps.setString(5, DateUtils.toStorage(session.getStart()));
            ps.setString(6, DateUtils.toStorage(session.getEnd()));
            ps.setInt(7, session.getDurationMinutes());
            ps.setInt(8, session.isCompleted() ? 1 : 0);
            ps.setString(9, session.getNotes());
            ps.setString(10, LocalDateTime.now().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void delete(int id) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM pomodoro_sessions WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        });
    }

    public List<PomodoroSession> findBetween(LocalDateTime from, LocalDateTime to) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    SELECT + " WHERE ps.start_ts BETWEEN ? AND ? ORDER BY ps.start_ts DESC")) {
                ps.setString(1, DateUtils.toStorage(from));
                ps.setString(2, DateUtils.toStorage(to));
                return collect(ps);
            }
        });
    }

    public List<PomodoroSession> findRecent(int limit) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY ps.start_ts DESC LIMIT ?")) {
                ps.setInt(1, limit);
                return collect(ps);
            }
        });
    }

    public long focusMinutesBetween(LocalDateTime from, LocalDateTime to) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COALESCE(SUM(duration_minutes), 0) FROM pomodoro_sessions " +
                            "WHERE mode = 'FOCUS' AND completed = 1 AND start_ts BETWEEN ? AND ?")) {
                ps.setString(1, DateUtils.toStorage(from));
                ps.setString(2, DateUtils.toStorage(to));
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getLong(1) : 0;
                }
            }
        });
    }

    private List<PomodoroSession> collect(PreparedStatement ps) throws SQLException {
        List<PomodoroSession> result = new ArrayList<PomodoroSession>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                PomodoroSession session = new PomodoroSession();
                session.setId(rs.getInt("id"));
                int subjectId = rs.getInt("subject_id");
                session.setSubjectId(rs.wasNull() ? null : subjectId);
                int taskId = rs.getInt("task_id");
                session.setTaskId(rs.wasNull() ? null : taskId);
                int topicId = rs.getInt("topic_id");
                session.setTopicId(rs.wasNull() ? null : topicId);
                session.setSubjectName(nullableString(rs, "subject_name"));
                session.setTopicName(nullableString(rs, "topic_name"));
                session.setTaskTitle(nullableString(rs, "task_title"));
                try {
                    session.setMode(PomodoroMode.valueOf(nullableString(rs, "mode")));
                } catch (IllegalArgumentException e) {
                    session.setMode(PomodoroMode.FOCUS);
                }
                session.setStart(DateUtils.parseDateTime(rs.getString("start_ts")));
                session.setEnd(DateUtils.parseDateTime(rs.getString("end_ts")));
                session.setDurationMinutes(rs.getInt("duration_minutes"));
                session.setCompleted(rs.getInt("completed") != 0);
                session.setNotes(nullableString(rs, "notes"));
                session.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
                result.add(session);
            }
        }
        return result;
    }
}
