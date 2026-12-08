package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.model.StudySession;
import com.studyworkspace.utils.DateUtils;

public class StudySessionRepository extends JdbcRepository {
    private static final String SELECT = "SELECT ss.*, COALESCE(sub.name, '') AS subject_name, " +
            "COALESCE(top.name, '') AS topic_name FROM study_sessions ss " +
            "LEFT JOIN subjects sub ON sub.id = ss.subject_id " +
            "LEFT JOIN subject_topics top ON top.id = ss.topic_id";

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

    public int countBetween(LocalDateTime from, LocalDateTime to) {
        return query(connection -> {
            StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM study_sessions WHERE 1=1");
            java.util.ArrayList<Object> params = new java.util.ArrayList<Object>();
            if (from != null) { sql.append(" AND start_ts >= ?"); params.add(DateUtils.toStorage(from)); }
            if (to != null) { sql.append(" AND start_ts <= ?"); params.add(DateUtils.toStorage(to)); }
            try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
                for (int i=0;i<params.size();i++) ps.setObject(i+1, params.get(i));
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
            }
        });
    }

    public com.studyworkspace.model.StudySessionPage findPage(com.studyworkspace.model.StudySessionQuery q) {
        return query(connection -> findPage(connection, q));
    }

    public com.studyworkspace.model.StudySessionPage findPage(Connection connection, com.studyworkspace.model.StudySessionQuery q) throws SQLException {
        com.studyworkspace.model.StudySessionQuery query = q == null ? new com.studyworkspace.model.StudySessionQuery() : q;
        Where where = buildWhere(query);
        com.studyworkspace.model.StudySessionPage page = new com.studyworkspace.model.StudySessionPage();
        page.setOffset(query.getOffset());
        page.setLimit(query.getLimit());

        String countSql = "SELECT COUNT(*), COALESCE(SUM(ss.duration_minutes),0), " +
                "COALESCE(SUM(CASE WHEN sr.id IS NULL THEN 0 ELSE 1 END),0) " +
                "FROM study_sessions ss " +
                "LEFT JOIN subjects sub ON sub.id = ss.subject_id " +
                "LEFT JOIN subject_topics top ON top.id = ss.topic_id " +
                "LEFT JOIN session_reflections sr ON sr.study_session_id = ss.id " + where.sql;
        try (PreparedStatement ps = connection.prepareStatement(countSql)) {
            bind(ps, where.params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    page.setTotalCount(rs.getInt(1));
                    page.setTotalMinutes(rs.getLong(2));
                    page.setReflectionCount(rs.getInt(3));
                }
            }
        }

        String order = orderBy(query.getSort());
        String sql = "SELECT ss.*, COALESCE(sub.name,'') AS subject_name, COALESCE(top.name,'') AS topic_name, " +
                "CASE WHEN sr.id IS NULL THEN 0 ELSE 1 END AS has_reflection " +
                "FROM study_sessions ss " +
                "LEFT JOIN subjects sub ON sub.id = ss.subject_id " +
                "LEFT JOIN subject_topics top ON top.id = ss.topic_id " +
                "LEFT JOIN session_reflections sr ON sr.study_session_id = ss.id " +
                where.sql + " ORDER BY " + order + " LIMIT ? OFFSET ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            int idx = bind(ps, where.params);
            ps.setInt(idx++, query.getLimit());
            ps.setInt(idx, query.getOffset());
            page.setItems(collectWithReflection(ps));
        }
        return page;
    }

    private static String orderBy(com.studyworkspace.model.StudySessionQuery.Sort sort) {
        if (sort == null) return "ss.start_ts DESC, ss.id DESC";
        switch (sort) {
            case OLDEST: return "ss.start_ts ASC, ss.id ASC";
            case LONGEST: return "ss.duration_minutes DESC, ss.start_ts DESC";
            case SHORTEST: return "ss.duration_minutes ASC, ss.start_ts DESC";
            case SUBJECT: return "LOWER(COALESCE(sub.name,'')) ASC, ss.start_ts DESC";
            case REFLECTION: return "CASE WHEN sr.id IS NULL THEN 1 ELSE 0 END ASC, ss.start_ts DESC";
            case NEWEST:
            default: return "ss.start_ts DESC, ss.id DESC";
        }
    }

    private static final class Where {
        final String sql;
        final java.util.List<Object> params;
        Where(String sql, java.util.List<Object> params) { this.sql = sql; this.params = params; }
    }

    private static Where buildWhere(com.studyworkspace.model.StudySessionQuery q) {
        StringBuilder sql = new StringBuilder(" WHERE 1=1");
        java.util.ArrayList<Object> params = new java.util.ArrayList<Object>();
        if (q.getSubjectId() != null) { sql.append(" AND ss.subject_id = ?"); params.add(q.getSubjectId()); }
        if (q.getTopicId() != null) { sql.append(" AND ss.topic_id = ?"); params.add(q.getTopicId()); }
        if (q.getFromDate() != null) { sql.append(" AND ss.start_ts >= ?"); params.add(DateUtils.toStorage(q.getFromDate().atStartOfDay())); }
        if (q.getToDate() != null) { sql.append(" AND ss.start_ts <= ?"); params.add(DateUtils.toStorage(q.getToDate().plusDays(1).atStartOfDay().minusNanos(1))); }
        if (q.getMinMinutes() != null) { sql.append(" AND ss.duration_minutes >= ?"); params.add(q.getMinMinutes()); }
        if (q.getMaxMinutes() != null) { sql.append(" AND ss.duration_minutes <= ?"); params.add(q.getMaxMinutes()); }
        String src = q.getSourceType();
        if (src != null && !"ALL".equalsIgnoreCase(src)) {
            if ("POMODORO".equalsIgnoreCase(src) || "FOCUS".equalsIgnoreCase(src)) {
                sql.append(" AND (ss.pomodoro_id IS NOT NULL OR LOWER(COALESCE(ss.notes,'')) LIKE '%pomodoro%')");
            } else if ("SCHEDULE".equalsIgnoreCase(src)) {
                sql.append(" AND ss.schedule_id IS NOT NULL AND ss.pomodoro_id IS NULL AND LOWER(COALESCE(ss.notes,'')) NOT LIKE '%pomodoro%'");
            } else if ("MANUAL".equalsIgnoreCase(src) || "STUDY".equalsIgnoreCase(src)) {
                sql.append(" AND ss.pomodoro_id IS NULL AND ss.schedule_id IS NULL AND LOWER(COALESCE(ss.notes,'')) NOT LIKE '%pomodoro%'");
            }
        }
        String refl = q.getReflectionStatus();
        if ("WITH".equalsIgnoreCase(refl)) { sql.append(" AND sr.id IS NOT NULL"); }
        else if ("WITHOUT".equalsIgnoreCase(refl)) { sql.append(" AND sr.id IS NULL"); }

        String search = q.getSearch() == null ? "" : q.getSearch().trim().toLowerCase();
        if (!search.isEmpty()) {
            sql.append(" AND (LOWER(COALESCE(sub.name,'')) LIKE ? OR LOWER(COALESCE(top.name,'')) LIKE ? OR LOWER(COALESCE(ss.notes,'')) LIKE ? ")
               .append("OR LOWER(COALESCE(sr.studied_content,'')) LIKE ? OR LOWER(COALESCE(sr.accomplishments,'')) LIKE ? ")
               .append("OR LOWER(COALESCE(sr.difficulties,'')) LIKE ? OR LOWER(COALESCE(sr.next_steps,'')) LIKE ?")
               .append(")");
            String like = "%" + search + "%";
            for (int i=0;i<7;i++) params.add(like);
        }
        return new Where(sql.toString(), params);
    }

    private static int bind(PreparedStatement ps, java.util.List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) {
            ps.setObject(idx++, p);
        }
        return idx;
    }

    private List<StudySession> collectWithReflection(PreparedStatement ps) throws SQLException {
        List<StudySession> result = new ArrayList<StudySession>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StudySession session = new StudySession();
                session.setId(rs.getInt("id"));
                int subjectId = rs.getInt("subject_id");
                session.setSubjectId(rs.wasNull() ? null : subjectId);
                session.setSubjectName(nullableString(rs, "subject_name"));
                int topicId = rs.getInt("topic_id");
                session.setTopicId(rs.wasNull() ? null : topicId);
                session.setTopicName(nullableString(rs, "topic_name"));
                int scheduleId = rs.getInt("schedule_id");
                session.setScheduleId(rs.wasNull() ? null : scheduleId);
                session.setOccurrenceStart(DateUtils.parseDateTime(rs.getString("occurrence_start")));
                session.setStart(DateUtils.parseDateTime(rs.getString("start_ts")));
                session.setEnd(DateUtils.parseDateTime(rs.getString("end_ts")));
                session.setDurationMinutes(rs.getInt("duration_minutes"));
                int planned = rs.getInt("planned_duration_minutes");
                session.setPlannedDurationMinutes(rs.wasNull() ? null : Integer.valueOf(planned));
                session.setNotes(nullableString(rs, "notes"));
                session.setGoal(nullableString(rs, "goal"));
                int rating = rs.getInt("rating");
                session.setRating(rs.wasNull() ? null : Integer.valueOf(rating));
                session.setMood(nullableString(rs, "mood"));
                session.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
                session.setReflectionPresent(rs.getInt("has_reflection") != 0);
                result.add(session);
            }
        }
        return result;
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
                "INSERT INTO study_sessions(subject_id, topic_id, schedule_id, pomodoro_id, occurrence_start, start_ts, " +
                        "end_ts, duration_minutes, planned_duration_minutes, notes, goal, rating, mood, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
            if (session.getScheduleId() == null) {
                ps.setNull(3, java.sql.Types.INTEGER);
            } else {
                ps.setInt(3, session.getScheduleId());
            }
            if (pomodoroId == null) {
                ps.setNull(4, java.sql.Types.INTEGER);
            } else {
                ps.setInt(4, pomodoroId.intValue());
            }
            ps.setString(5, DateUtils.toStorage(session.getOccurrenceStart()));
            ps.setString(6, DateUtils.toStorage(session.getStart()));
            ps.setString(7, DateUtils.toStorage(session.getEnd()));
            ps.setInt(8, session.getDurationMinutes());
            if (session.getPlannedDurationMinutes() == null) {
                ps.setNull(9, java.sql.Types.INTEGER);
            } else {
                ps.setInt(9, session.getPlannedDurationMinutes().intValue());
            }
            ps.setString(10, session.getNotes());
            ps.setString(11, session.getGoal());
            if (session.getRating() == null) {
                ps.setNull(12, java.sql.Types.INTEGER);
            } else {
                ps.setInt(12, session.getRating().intValue());
            }
            ps.setString(13, session.getMood());
            ps.setString(14, LocalDateTime.now().toString());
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
                int topicId = rs.getInt("topic_id");
                session.setTopicId(rs.wasNull() ? null : topicId);
                session.setTopicName(nullableString(rs, "topic_name"));
                int scheduleId = rs.getInt("schedule_id");
                session.setScheduleId(rs.wasNull() ? null : scheduleId);
                session.setOccurrenceStart(DateUtils.parseDateTime(rs.getString("occurrence_start")));
                session.setStart(DateUtils.parseDateTime(rs.getString("start_ts")));
                session.setEnd(DateUtils.parseDateTime(rs.getString("end_ts")));
                session.setDurationMinutes(rs.getInt("duration_minutes"));
                int planned = rs.getInt("planned_duration_minutes");
                session.setPlannedDurationMinutes(rs.wasNull() ? null : Integer.valueOf(planned));
                session.setNotes(nullableString(rs, "notes"));
                session.setGoal(nullableString(rs, "goal"));
                int rating = rs.getInt("rating");
                session.setRating(rs.wasNull() ? null : Integer.valueOf(rating));
                session.setMood(nullableString(rs, "mood"));
                session.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
                result.add(session);
            }
        }
        return result;
    }

    public List<com.studyworkspace.model.TopicStudyStats> topicStudyStats(LocalDateTime from, LocalDateTime to,
                                                                          Integer subjectId, Integer topicId) {
        return query(connection -> {
            StringBuilder sql = new StringBuilder(
                    "SELECT ss.topic_id, MAX(ss.subject_id) AS subject_id, " +
                    "COALESCE(top.name,'') AS topic_name, COALESCE(sub.name,'') AS subject_name, " +
                    "COALESCE(SUM(ss.duration_minutes),0) AS total_minutes, COUNT(*) AS session_count, " +
                    "MAX(ss.start_ts) AS last_studied " +
                    "FROM study_sessions ss " +
                    "LEFT JOIN subject_topics top ON top.id = ss.topic_id " +
                    "LEFT JOIN subjects sub ON sub.id = ss.subject_id " +
                    "WHERE ss.topic_id IS NOT NULL");
            java.util.ArrayList<Object> params = new java.util.ArrayList<Object>();
            if (from != null) { sql.append(" AND ss.start_ts >= ?"); params.add(DateUtils.toStorage(from)); }
            if (to != null) { sql.append(" AND ss.start_ts <= ?"); params.add(DateUtils.toStorage(to)); }
            if (subjectId != null) { sql.append(" AND ss.subject_id = ?"); params.add(subjectId); }
            if (topicId != null) { sql.append(" AND ss.topic_id = ?"); params.add(topicId); }
            sql.append(" GROUP BY ss.topic_id, COALESCE(top.name,''), COALESCE(sub.name,'') ORDER BY total_minutes DESC");
            try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                java.util.ArrayList<com.studyworkspace.model.TopicStudyStats> out = new java.util.ArrayList<com.studyworkspace.model.TopicStudyStats>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        com.studyworkspace.model.TopicStudyStats row = new com.studyworkspace.model.TopicStudyStats();
                        row.setTopicId(rs.getInt("topic_id"));
                        int sid = rs.getInt("subject_id");
                        row.setSubjectId(rs.wasNull() ? null : Integer.valueOf(sid));
                        row.setTopicName(nullableString(rs, "topic_name"));
                        row.setSubjectName(nullableString(rs, "subject_name"));
                        row.setTotalMinutes(rs.getLong("total_minutes"));
                        row.setSessionCount(rs.getInt("session_count"));
                        row.setLastStudiedAt(DateUtils.parseDateTime(rs.getString("last_studied")));
                        row.setAverageMinutes(row.getSessionCount() == 0 ? 0 : row.getTotalMinutes() / row.getSessionCount());
                        out.add(row);
                    }
                }
                return out;
            }
        });
    }

    public List<com.studyworkspace.model.StudyTimePoint> studyTimeSeries(LocalDate from, LocalDate to,
                                                                         Integer subjectId, Integer topicId, String bucket) {
        return query(connection -> {
            String expr;
            if ("month".equals(bucket)) {
                expr = "substr(ss.start_ts,1,7)";
            } else if ("week".equals(bucket)) {
                expr = "strftime('%Y-W%W', ss.start_ts)";
            } else {
                expr = "substr(ss.start_ts,1,10)";
            }
            StringBuilder sql = new StringBuilder(
                    "SELECT " + expr + " AS bucket, COALESCE(SUM(ss.duration_minutes),0) AS minutes, COUNT(*) AS sessions " +
                    "FROM study_sessions ss WHERE 1=1");
            java.util.ArrayList<Object> params = new java.util.ArrayList<Object>();
            if (from != null) { sql.append(" AND ss.start_ts >= ?"); params.add(DateUtils.toStorage(from.atStartOfDay())); }
            if (to != null) { sql.append(" AND ss.start_ts <= ?"); params.add(DateUtils.toStorage(to.plusDays(1).atStartOfDay().minusNanos(1))); }
            if (subjectId != null) { sql.append(" AND ss.subject_id = ?"); params.add(subjectId); }
            if (topicId != null) { sql.append(" AND ss.topic_id = ?"); params.add(topicId); }
            sql.append(" GROUP BY bucket ORDER BY bucket");
            try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                java.util.ArrayList<com.studyworkspace.model.StudyTimePoint> out = new java.util.ArrayList<com.studyworkspace.model.StudyTimePoint>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        com.studyworkspace.model.StudyTimePoint p = new com.studyworkspace.model.StudyTimePoint();
                        String b = rs.getString("bucket");
                        if (b != null && b.length() == 10) {
                            p.setDate(LocalDate.parse(b));
                        } else if (b != null && b.length() == 7) {
                            p.setDate(LocalDate.parse(b + "-01"));
                        } else {
                            p.setDate(from != null ? from : LocalDate.now());
                        }
                        p.setMinutes(rs.getLong("minutes"));
                        p.setSessions(rs.getInt("sessions"));
                        out.add(p);
                    }
                }
                return out;
            }
        });
    }

    public StudySession findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public StudySession findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE ss.id = ?")) {
            ps.setInt(1, id);
            List<StudySession> rows = collect(ps);
            return rows.isEmpty() ? null : rows.get(0);
        }
    }

    public StudySession findByPomodoroId(int pomodoroId) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE ss.pomodoro_id = ? ORDER BY ss.id DESC LIMIT 1")) {
                ps.setInt(1, pomodoroId);
                List<StudySession> rows = collect(ps);
                return rows.isEmpty() ? null : rows.get(0);
            }
        });
    }

    public List<StudySession> findRecent(int limit) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY ss.start_ts DESC LIMIT ?")) {
                ps.setInt(1, Math.max(1, limit));
                return collect(ps);
            }
        });
    }

    public List<StudySession> findRecentBySubject(int subjectId, int limit) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    SELECT + " WHERE ss.subject_id = ? ORDER BY ss.start_ts DESC LIMIT ?")) {
                ps.setInt(1, subjectId);
                ps.setInt(2, Math.max(1, limit));
                return collect(ps);
            }
        });
    }

}

