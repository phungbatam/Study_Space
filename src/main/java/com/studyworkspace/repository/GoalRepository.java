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

import com.studyworkspace.model.Goal;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.utils.DateUtils;

public class GoalRepository extends JdbcRepository {
    private static final String SELECT = "SELECT g.*, COALESCE(sub.name, '') AS subject_name, " +
            "COALESCE(top.name, '') AS topic_name FROM goals g " +
            "LEFT JOIN subjects sub ON sub.id = g.subject_id " +
            "LEFT JOIN subject_topics top ON top.id = g.topic_id";

    public List<Goal> findAll() {
        return query(this::findAll);
    }

    public List<Goal> findAll(Connection connection) throws SQLException {
        List<Goal> result = new ArrayList<Goal>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY g.due_date IS NULL, g.due_date")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Goal goal = map(rs);
                    goal.getTaskIds().addAll(findTaskIds(connection, goal.getId()));
                    result.add(goal);
                }
            }
        }
        return result;
    }

    public Optional<Goal> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Goal> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE g.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Goal goal = map(rs);
                goal.getTaskIds().addAll(findTaskIds(connection, id));
                return Optional.of(goal);
            }
        }
    }

    public int insert(Goal goal) {
        return update(connection -> insert(connection, goal));
    }

    public int insert(Connection connection, Goal goal) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO goals(subject_id, topic_id, name, description, start_date, due_date, progress, status, notes, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            writeGoal(ps, goal);
            ps.setString(10, now);
            ps.setString(11, now);
            ps.executeUpdate();
            int id;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                id = keys.next() ? keys.getInt(1) : 0;
            }
            replaceLinks(connection, id, goal.getTaskIds());
            return id;
        }
    }

    public void update(Goal goal) {
        execute(connection -> update(connection, goal));
    }

    public void update(Connection connection, Goal goal) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE goals SET subject_id = ?, topic_id = ?, name = ?, description = ?, start_date = ?, due_date = ?, progress = ?, " +
                        "status = ?, notes = ?, updated_at = ? WHERE id = ?")) {
            writeGoal(ps, goal);
            ps.setString(10, LocalDateTime.now().toString());
            ps.setInt(11, goal.getId());
            ps.executeUpdate();
        }
        replaceLinks(connection, goal.getId(), goal.getTaskIds());
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM goals WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public List<Integer> findTaskIds(Connection connection, int goalId) throws SQLException {
        List<Integer> ids = new ArrayList<Integer>();
        try (PreparedStatement ps = connection.prepareStatement("SELECT task_id FROM goal_tasks WHERE goal_id = ?")) {
            ps.setInt(1, goalId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }

    private void replaceLinks(Connection connection, int goalId, List<Integer> taskIds) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM goal_tasks WHERE goal_id = ?")) {
            ps.setInt(1, goalId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO goal_tasks(goal_id, task_id) VALUES (?, ?)")) {
            for (Integer taskId : taskIds) {
                ps.setInt(1, goalId);
                ps.setInt(2, taskId);
                ps.executeUpdate();
            }
        }
    }

    private void writeGoal(PreparedStatement ps, Goal goal) throws SQLException {
        if (goal.getSubjectId() == null) {
            ps.setNull(1, java.sql.Types.INTEGER);
        } else {
            ps.setInt(1, goal.getSubjectId());
        }
        if (goal.getTopicId() == null) {
            ps.setNull(2, java.sql.Types.INTEGER);
        } else {
            ps.setInt(2, goal.getTopicId());
        }
        ps.setString(3, goal.getName());
        ps.setString(4, goal.getDescription());
        ps.setString(5, DateUtils.toStorage(goal.getStartDate()));
        ps.setString(6, DateUtils.toStorage(goal.getDueDate()));
        ps.setInt(7, goal.getProgress());
        ps.setString(8, goal.getStatus().name());
        ps.setString(9, goal.getNotes());
    }

    private Goal map(ResultSet rs) throws SQLException {
        Goal goal = new Goal();
        goal.setId(rs.getInt("id"));
        int subjectId = rs.getInt("subject_id");
        goal.setSubjectId(rs.wasNull() ? null : subjectId);
        goal.setSubjectName(nullableString(rs, "subject_name"));
        int topicId = rs.getInt("topic_id");
        goal.setTopicId(rs.wasNull() ? null : topicId);
        goal.setTopicName(nullableString(rs, "topic_name"));
        goal.setName(nullableString(rs, "name"));
        goal.setDescription(nullableString(rs, "description"));
        goal.setStartDate(DateUtils.parseDate(rs.getString("start_date")));
        goal.setDueDate(DateUtils.parseDate(rs.getString("due_date")));
        goal.setProgress(rs.getInt("progress"));
        String status = rs.getString("status");
        try {
            goal.setStatus(GoalStatus.valueOf(status == null ? "ACTIVE" : status));
        } catch (IllegalArgumentException e) {
            goal.setStatus(GoalStatus.ACTIVE);
        }
        goal.setNotes(nullableString(rs, "notes"));
        goal.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        goal.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
        return goal;
    }
}
