package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.model.StudySession;
import com.studyworkspace.utils.DateUtils;

public class StudySessionRepository extends JdbcRepository {
    private static final String SELECT = "SELECT ss.*, COALESCE(sub.name, '') AS subject_name FROM study_sessions ss " +
            "LEFT JOIN subjects sub ON sub.id = ss.subject_id";

    public List<StudySession> findBetween(LocalDateTime from, LocalDateTime to) {
        return query(connection -> findBetween(connection, from, to));
    }

    public List<StudySession> findBetween(Connection connection, LocalDateTime from, LocalDateTime to) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE ss.start_ts BETWEEN ? AND ? ORDER BY ss.start_ts")) {
            ps.setString(1, DateUtils.toStorage(from));
            ps.setString(2, DateUtils.toStorage(to));
            return collect(ps);
        }
    }

    public long minutesBetween(LocalDateTime from, LocalDateTime to) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COALESCE(SUM(duration_minutes), 0) FROM study_sessions WHERE start_ts BETWEEN ? AND ?")) {
                ps.setString(1, DateUtils.toStorage(from));
                ps.setString(2, DateUtils.toStorage(to));
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getLong(1) : 0;
                }
            }
        });
    }

    public int insert(StudySession session) {
        return insert(session, null);
    }

    public int insert(StudySession session, Integer pomodoroId) {
        return update(connection -> insert(connection, session, pomodoroId));
    }

    public void deleteForOccurrence(int scheduleId, LocalDateTime occurrenceStart) {
        execute(connection -> deleteForOccurrence(connection, scheduleId, occurrenceStart));
    }

    public void deleteForPomodoro(int pomodoroId) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM study_sessions WHERE pomodoro_id = ?")) {
                ps.setInt(1, pomodoroId);
                ps.executeUpdate();
            }
        });
    }

    public int insert(Connection connection, StudySession session) throws SQLException {
        return insert(connection, session, null);
    }

    public int insert(Connection connection, StudySession session, Integer pomodoroId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO study_sessions(subject_id, schedule_id, pomodoro_id, occurrence_start, start_ts, " +
                        "end_ts, duration_minutes, notes, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            if (session.getSubjectId() == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
            } else {
                ps.setInt(1, session.getSubjectId());
            }
            if (session.getScheduleId() == null) {
                ps.setNull(2, java.sql.Types.INTEGER);
            } else {
                ps.setInt(2, session.getScheduleId());
            }
            if (pomodoroId == null) {
                ps.setNull(3, java.sql.Types.INTEGER);
            } else {
                ps.setInt(3, pomodoroId.intValue());
            }
            ps.setString(4, DateUtils.toStorage(session.getOccurrenceStart()));
            ps.setString(5, DateUtils.toStorage(session.getStart()));
            ps.setString(6, DateUtils.toStorage(session.getEnd()));
            ps.setInt(7, session.getDurationMinutes());
            ps.setString(8, session.getNotes());
            ps.setString(9, LocalDateTime.now().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void deleteForOccurrence(Connection connection, int scheduleId, LocalDateTime occurrenceStart) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM study_sessions WHERE schedule_id = ? AND occurrence_start = ?")) {
            ps.setInt(1, scheduleId);
            ps.setString(2, DateUtils.toStorage(occurrenceStart));
            ps.executeUpdate();
        }
    }

    private List<StudySession> collect(PreparedStatement ps) throws SQLException {
        List<StudySession> result = new ArrayList<StudySession>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StudySession session = new StudySession();
                session.setId(rs.getInt("id"));
                int subjectId = rs.getInt("subject_id");
                session.setSubjectId(rs.wasNull() ? null : subjectId);
                session.setSubjectName(nullableString(rs, "subject_name"));
                int scheduleId = rs.getInt("schedule_id");
                session.setScheduleId(rs.wasNull() ? null : scheduleId);
                session.setOccurrenceStart(DateUtils.parseDateTime(rs.getString("occurrence_start")));
                session.setStart(DateUtils.parseDateTime(rs.getString("start_ts")));
                session.setEnd(DateUtils.parseDateTime(rs.getString("end_ts")));
                session.setDurationMinutes(rs.getInt("duration_minutes"));
                session.setNotes(nullableString(rs, "notes"));
                session.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
                result.add(session);
            }
        }
        return result;
    }
}
