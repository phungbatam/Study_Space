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

import com.studyworkspace.model.Subject;
import com.studyworkspace.utils.DateUtils;

public class SubjectRepository extends JdbcRepository {
    private static final String[] SUBJECT_TABLES = {
            "tasks", "schedules", "goals", "documents", "study_sessions", "pomodoro_sessions", "subject_topics"
    };

    public List<Subject> findAll() {
        return query(this::findAll);
    }

    public List<Subject> findAll(Connection connection) throws SQLException {
        List<Subject> result = new ArrayList<Subject>();
        try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM subjects ORDER BY sort_order, name COLLATE NOCASE")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public Optional<Subject> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Subject> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM subjects WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public int insert(Subject subject) {
        return update(connection -> insert(connection, subject));
    }

    public int insert(Connection connection, Subject subject) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO subjects(name, description, color, start_date, goal, notes, teacher, icon, objectives, " +
                        "target_date, status, sort_order, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, subject.getName());
            ps.setString(2, subject.getDescription());
            ps.setString(3, subject.getColor());
            ps.setString(4, DateUtils.toStorage(subject.getStartDate()));
            ps.setString(5, subject.getGoal());
            ps.setString(6, subject.getNotes());
            ps.setString(7, subject.getTeacher());
            ps.setString(8, subject.getIcon());
            ps.setString(9, subject.getObjectives());
            ps.setString(10, DateUtils.toStorage(subject.getTargetDate()));
            ps.setString(11, subject.getStatus().name());
            ps.setInt(12, subject.getSortOrder());
            ps.setString(13, now);
            ps.setString(14, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(Subject subject) {
        execute(connection -> update(connection, subject));
    }

    public void update(Connection connection, Subject subject) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE subjects SET name = ?, description = ?, color = ?, start_date = ?, goal = ?, notes = ?, " +
                        "teacher = ?, icon = ?, objectives = ?, target_date = ?, status = ?, sort_order = ?, updated_at = ? WHERE id = ?")) {
            ps.setString(1, subject.getName());
            ps.setString(2, subject.getDescription());
            ps.setString(3, subject.getColor());
            ps.setString(4, DateUtils.toStorage(subject.getStartDate()));
            ps.setString(5, subject.getGoal());
            ps.setString(6, subject.getNotes());
            ps.setString(7, subject.getTeacher());
            ps.setString(8, subject.getIcon());
            ps.setString(9, subject.getObjectives());
            ps.setString(10, DateUtils.toStorage(subject.getTargetDate()));
            ps.setString(11, subject.getStatus().name());
            ps.setInt(12, subject.getSortOrder());
            ps.setString(13, LocalDateTime.now().toString());
            ps.setInt(14, subject.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM subjects WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public void merge(int sourceId, int targetId) {
        execute(connection -> merge(connection, sourceId, targetId));
    }

    public void merge(Connection connection, int sourceId, int targetId) throws SQLException {
        for (String table : SUBJECT_TABLES) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE " + table + " SET subject_id = ? WHERE subject_id = ?")) {
                ps.setInt(1, targetId);
                ps.setInt(2, sourceId);
                ps.executeUpdate();
            }
        }
        delete(connection, sourceId);
    }

    public int usageCount(int id) {
        return query(connection -> usageCount(connection, id));
    }

    public int usageCount(Connection connection, int id) throws SQLException {
        int count = 0;
        for (String table : SUBJECT_TABLES) {
            try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM " + table + " WHERE subject_id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        count += rs.getInt(1);
                    }
                }
            }
        }
        return count;
    }

    private Subject map(ResultSet rs) throws SQLException {
        Subject subject = new Subject();
        subject.setId(rs.getInt("id"));
        subject.setName(nullableString(rs, "name"));
        subject.setDescription(nullableString(rs, "description"));
        subject.setColor(nullableString(rs, "color"));
        subject.setStartDate(DateUtils.parseDate(rs.getString("start_date")));
        subject.setGoal(nullableString(rs, "goal"));
        subject.setNotes(nullableString(rs, "notes"));
        subject.setTeacher(nullableString(rs, "teacher"));
        subject.setIcon(nullableString(rs, "icon"));
        subject.setObjectives(nullableString(rs, "objectives"));
        subject.setTargetDate(DateUtils.parseDate(rs.getString("target_date")));
        String status = rs.getString("status");
        try {
            subject.setStatus(status == null ? com.studyworkspace.model.SubjectStatus.ACTIVE
                    : com.studyworkspace.model.SubjectStatus.valueOf(status));
        } catch (IllegalArgumentException e) {
            subject.setStatus(com.studyworkspace.model.SubjectStatus.ACTIVE);
        }
        subject.setSortOrder(rs.getInt("sort_order"));
        subject.setCreatedAt(nullableString(rs, "created_at"));
        subject.setUpdatedAt(nullableString(rs, "updated_at"));
        return subject;
    }
}
