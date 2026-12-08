package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

import com.studyworkspace.model.SessionReflection;
import com.studyworkspace.utils.DateUtils;

public class SessionReflectionRepository extends JdbcRepository {
    private static final String SELECT = "SELECT * FROM session_reflections";

    public SessionReflection findByStudySessionId(int studySessionId) {
        return query(connection -> findByStudySessionId(connection, studySessionId));
    }

    public boolean existsByStudySessionId(int studySessionId) {
        return findByStudySessionId(studySessionId) != null;
    }

    public int countAll() {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM session_reflections")) {
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
            }
        });
    }

    public int countForStudySessionsBetween(java.time.LocalDateTime from, java.time.LocalDateTime to) {
        return query(connection -> {
            StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM session_reflections sr JOIN study_sessions ss ON ss.id = sr.study_session_id WHERE 1=1");
            java.util.ArrayList<Object> params = new java.util.ArrayList<Object>();
            if (from != null) { sql.append(" AND ss.start_ts >= ?"); params.add(DateUtils.toStorage(from)); }
            if (to != null) { sql.append(" AND ss.start_ts <= ?"); params.add(DateUtils.toStorage(to)); }
            try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
                for (int i=0;i<params.size();i++) ps.setObject(i+1, params.get(i));
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
            }
        });
    }

    public java.util.Map<Integer, com.studyworkspace.model.SessionReflection> findByStudySessionIds(java.util.Collection<Integer> ids) {
        java.util.Map<Integer, com.studyworkspace.model.SessionReflection> map = new java.util.HashMap<Integer, com.studyworkspace.model.SessionReflection>();
        if (ids == null || ids.isEmpty()) return map;
        return query(connection -> {
            StringBuilder sql = new StringBuilder(SELECT + " WHERE study_session_id IN (");
            int n = 0;
            for (Integer id : ids) { if (id != null) { if (n++>0) sql.append(','); sql.append('?'); } }
            sql.append(')');
            if (n == 0) return map;
            try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
                int i=1; for (Integer id: ids) if (id!=null) ps.setInt(i++, id.intValue());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        com.studyworkspace.model.SessionReflection r = new com.studyworkspace.model.SessionReflection();
                        r.setId(rs.getInt("id"));
                        r.setStudySessionId(rs.getInt("study_session_id"));
                        r.setStudiedContent(nullableString(rs, "studied_content"));
                        r.setAccomplishments(nullableString(rs, "accomplishments"));
                        r.setDifficulties(nullableString(rs, "difficulties"));
                        r.setNextSteps(nullableString(rs, "next_steps"));
                        r.setAdditionalNotes(nullableString(rs, "additional_notes"));
                        int c = rs.getInt("concentration_rating"); r.setConcentrationRating(rs.wasNull()?null:Integer.valueOf(c));
                        int p = rs.getInt("productivity_rating"); r.setProductivityRating(rs.wasNull()?null:Integer.valueOf(p));
                        int d = rs.getInt("difficulty_rating"); r.setDifficultyRating(rs.wasNull()?null:Integer.valueOf(d));
                        int o = rs.getInt("objective_completed"); r.setObjectiveCompleted(rs.wasNull()?null:Boolean.valueOf(o!=0));
                        r.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
                        r.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
                        map.put(Integer.valueOf(r.getStudySessionId()), r);
                    }
                }
            }
            return map;
        });
    }

    public SessionReflection findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public int insert(SessionReflection reflection) {
        return update(connection -> insert(connection, reflection));
    }

    public void update(SessionReflection reflection) {
        execute(connection -> update(connection, reflection));
    }

    public void deleteByStudySessionId(int studySessionId) {
        execute(connection -> deleteByStudySessionId(connection, studySessionId));
    }

    public int save(SessionReflection reflection) {
        return update(connection -> {
            SessionReflection existing = findByStudySessionId(connection, reflection.getStudySessionId());
            if (existing == null) {
                reflection.setId(0);
                int id = insert(connection, reflection);
                reflection.setId(id);
                return id;
            }
            reflection.setId(existing.getId());
            reflection.setCreatedAt(existing.getCreatedAt());
            update(connection, reflection);
            return existing.getId();
        });
    }

    public SessionReflection findByStudySessionId(Connection connection, int studySessionId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE study_session_id = ?")) {
            ps.setInt(1, studySessionId);
            return one(ps);
        }
    }

    public SessionReflection findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setInt(1, id);
            return one(ps);
        }
    }

    public int insert(Connection connection, SessionReflection reflection) throws SQLException {
        LocalDateTime now = LocalDateTime.now();
        reflection.setCreatedAt(reflection.getCreatedAt() == null ? now : reflection.getCreatedAt());
        reflection.setUpdatedAt(reflection.getUpdatedAt() == null ? now : reflection.getUpdatedAt());
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO session_reflections(study_session_id, studied_content, accomplishments, difficulties, " +
                        "next_steps, additional_notes, concentration_rating, productivity_rating, difficulty_rating, " +
                        "objective_completed, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, reflection, false);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(Connection connection, SessionReflection reflection) throws SQLException {
        reflection.setUpdatedAt(LocalDateTime.now());
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE session_reflections SET studied_content = ?, accomplishments = ?, difficulties = ?, " +
                        "next_steps = ?, additional_notes = ?, concentration_rating = ?, productivity_rating = ?, " +
                        "difficulty_rating = ?, objective_completed = ?, updated_at = ? " +
                        "WHERE id = ? AND study_session_id = ?")) {
            int i = 1;
            ps.setString(i++, reflection.getStudiedContent());
            ps.setString(i++, reflection.getAccomplishments());
            ps.setString(i++, reflection.getDifficulties());
            ps.setString(i++, reflection.getNextSteps());
            ps.setString(i++, reflection.getAdditionalNotes());
            setInt(ps, i++, reflection.getConcentrationRating());
            setInt(ps, i++, reflection.getProductivityRating());
            setInt(ps, i++, reflection.getDifficultyRating());
            setBool(ps, i++, reflection.getObjectiveCompleted());
            ps.setString(i++, DateUtils.toStorage(reflection.getUpdatedAt()));
            ps.setInt(i++, reflection.getId());
            ps.setInt(i, reflection.getStudySessionId());
            ps.executeUpdate();
        }
    }

    public void deleteByStudySessionId(Connection connection, int studySessionId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM session_reflections WHERE study_session_id = ?")) {
            ps.setInt(1, studySessionId);
            ps.executeUpdate();
        }
    }

    private static void bind(PreparedStatement ps, SessionReflection reflection, boolean includeId) throws SQLException {
        int i = 1;
        ps.setInt(i++, reflection.getStudySessionId());
        ps.setString(i++, reflection.getStudiedContent());
        ps.setString(i++, reflection.getAccomplishments());
        ps.setString(i++, reflection.getDifficulties());
        ps.setString(i++, reflection.getNextSteps());
        ps.setString(i++, reflection.getAdditionalNotes());
        setInt(ps, i++, reflection.getConcentrationRating());
        setInt(ps, i++, reflection.getProductivityRating());
        setInt(ps, i++, reflection.getDifficultyRating());
        setBool(ps, i++, reflection.getObjectiveCompleted());
        ps.setString(i++, DateUtils.toStorage(reflection.getCreatedAt()));
        ps.setString(i, DateUtils.toStorage(reflection.getUpdatedAt()));
    }

    private static void setInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) ps.setNull(index, java.sql.Types.INTEGER); else ps.setInt(index, value.intValue());
    }

    private static void setBool(PreparedStatement ps, int index, Boolean value) throws SQLException {
        if (value == null) ps.setNull(index, java.sql.Types.INTEGER); else ps.setInt(index, value.booleanValue() ? 1 : 0);
    }

    private static SessionReflection one(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return null;
            SessionReflection r = new SessionReflection();
            r.setId(rs.getInt("id"));
            r.setStudySessionId(rs.getInt("study_session_id"));
            r.setStudiedContent(nullableString(rs, "studied_content"));
            r.setAccomplishments(nullableString(rs, "accomplishments"));
            r.setDifficulties(nullableString(rs, "difficulties"));
            r.setNextSteps(nullableString(rs, "next_steps"));
            r.setAdditionalNotes(nullableString(rs, "additional_notes"));
            int c = rs.getInt("concentration_rating"); r.setConcentrationRating(rs.wasNull() ? null : Integer.valueOf(c));
            int p = rs.getInt("productivity_rating"); r.setProductivityRating(rs.wasNull() ? null : Integer.valueOf(p));
            int d = rs.getInt("difficulty_rating"); r.setDifficultyRating(rs.wasNull() ? null : Integer.valueOf(d));
            int o = rs.getInt("objective_completed"); r.setObjectiveCompleted(rs.wasNull() ? null : Boolean.valueOf(o != 0));
            r.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
            r.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
            return r;
        }
    }
}
