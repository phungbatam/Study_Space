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
import java.util.Optional;

import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.ReminderReference;
import com.studyworkspace.model.Task;
import com.studyworkspace.utils.DateUtils;

public class TaskRepository extends JdbcRepository {
    private static final String SELECT = "SELECT t.*, COALESCE(sub.name, '') AS subject_name, " +
            "COALESCE(top.name, '') AS topic_name, " +
            "(SELECT COUNT(*) FROM tasks c WHERE c.parent_task_id = t.id) AS child_count " +
            "FROM tasks t LEFT JOIN subjects sub ON sub.id = t.subject_id " +
            "LEFT JOIN subject_topics top ON top.id = t.topic_id";

    public List<Task> findAll() {
        return query(this::findAll);
    }

    public List<Task> findAll(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY t.due_at IS NULL, t.due_at")) {
            return collect(ps, connection);
        }
    }

    public List<Task> findDueBetween(LocalDateTime from, LocalDateTime to) {
        return query(connection -> findDueBetween(connection, from, to));
    }

    public List<Task> findDueBetween(Connection connection, LocalDateTime from, LocalDateTime to) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.due_at BETWEEN ? AND ? ORDER BY t.due_at")) {
            ps.setString(1, DateUtils.toStorage(from));
            ps.setString(2, DateUtils.toStorage(to));
            return collect(ps, connection);
        }
    }

    public List<Task> findByPlanDate(LocalDate date) {
        return query(connection -> findByPlanDate(connection, date));
    }

    public List<Task> findByPlanDate(Connection connection, LocalDate date) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.plan_date = ? ORDER BY t.start_at IS NULL, t.start_at, t.due_at IS NULL, t.due_at")) {
            ps.setString(1, DateUtils.toStorage(date));
            return collect(ps, connection);
        }
    }

    public List<Task> findByDueDate(LocalDate date) {
        return query(connection -> findByDueDate(connection, date));
    }

    public List<Task> findByDueDate(Connection connection, LocalDate date) throws SQLException {
        if (date == null) {
            return new ArrayList<Task>();
        }
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.due_at >= ? AND t.due_at < ? ORDER BY t.due_at")) {
            ps.setString(1, DateUtils.toStorage(date.atStartOfDay()));
            ps.setString(2, DateUtils.toStorage(date.plusDays(1).atStartOfDay()));
            return collect(ps, connection);
        }
    }

    public List<Task> findUnplanned() {
        return query(this::findUnplanned);
    }

    public List<Task> findUnplanned(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.plan_date IS NULL ORDER BY t.due_at IS NULL, t.due_at, t.id")) {
            return collect(ps, connection);
        }
    }

    public List<Task> findOverdue(LocalDateTime before) {
        return query(connection -> findOverdue(connection, before));
    }

    public List<Task> findOverdue(Connection connection, LocalDateTime before) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.due_at IS NOT NULL AND t.due_at < ? " +
                "AND t.status NOT IN ('COMPLETED', 'CANCELLED') ORDER BY t.due_at")) {
            ps.setString(1, DateUtils.toStorage(before));
            return collect(ps, connection);
        }
    }

    public List<Task> findUpcoming(LocalDate today) {
        return query(connection -> findUpcoming(connection, today));
    }

    public List<Task> findUpcoming(Connection connection, LocalDate today) throws SQLException {
        LocalDate base = today == null ? LocalDate.now() : today;
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.status NOT IN ('COMPLETED', 'CANCELLED') " +
                "AND ((t.plan_date IS NOT NULL AND t.plan_date > ?) " +
                "OR (t.due_at IS NOT NULL AND t.due_at >= ?)) " +
                "ORDER BY t.plan_date IS NULL, t.plan_date, t.due_at IS NULL, t.due_at")) {
            ps.setString(1, DateUtils.toStorage(base));
            ps.setString(2, DateUtils.toStorage(base.plusDays(1).atStartOfDay()));
            return collect(ps, connection);
        }
    }

    public List<Task> findBySubject(int subjectId) {
        return query(connection -> findBySubject(connection, subjectId));
    }

    public List<Task> findBySubject(Connection connection, int subjectId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE t.subject_id = ? ORDER BY t.due_at")) {
            ps.setInt(1, subjectId);
            return collect(ps, connection);
        }
    }

    public List<Task> findSubtasks(Integer parentId) {
        return query(connection -> findSubtasks(connection, parentId));
    }

    public List<Task> findSubtasks(Connection connection, Integer parentId) throws SQLException {
        if (parentId == null) {
            try (PreparedStatement ps = connection.prepareStatement(SELECT +
                    " WHERE t.parent_task_id IS NULL ORDER BY t.sort_order, t.id")) {
                return collect(ps, connection);
            }
        }
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.parent_task_id = ? ORDER BY t.sort_order, t.id")) {
            ps.setInt(1, parentId.intValue());
            return collect(ps, connection);
        }
    }

    public void saveSortOrder(int id, int sortOrder) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE tasks SET sort_order = ?, updated_at = ? WHERE id = ?")) {
                ps.setInt(1, sortOrder);
                ps.setString(2, LocalDateTime.now().toString());
                ps.setInt(3, id);
                ps.executeUpdate();
            }
        });
    }

    public List<Integer> findDependencyIds(int taskId) {
        return query(connection -> findDependencyIds(connection, taskId));
    }

    public List<Integer> findDependencyIds(Connection connection, int taskId) throws SQLException {
        List<Integer> ids = new ArrayList<Integer>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT depends_on_task_id FROM task_dependencies WHERE task_id = ? ORDER BY created_at")) {
            ps.setInt(1, taskId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(Integer.valueOf(rs.getInt(1)));
                }
            }
        }
        return ids;
    }

    public void replaceDependencies(Connection connection, int taskId, List<Integer> dependencyIds) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM task_dependencies WHERE task_id = ?")) {
            ps.setInt(1, taskId);
            ps.executeUpdate();
        }
        if (dependencyIds == null || dependencyIds.isEmpty()) {
            return;
        }
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO task_dependencies(task_id, depends_on_task_id, created_at) VALUES (?, ?, ?)")) {
            for (Integer dependencyId : dependencyIds) {
                if (dependencyId == null || dependencyId.intValue() == taskId) {
                    continue;
                }
                ps.setInt(1, taskId);
                ps.setInt(2, dependencyId.intValue());
                ps.setString(3, now);
                ps.executeUpdate();
            }
        }
    }

    public void replaceDependencies(int taskId, List<Integer> dependencyIds) {
        execute(connection -> replaceDependencies(connection, taskId, dependencyIds));
    }

    public boolean isBlockedByOpenDependency(int taskId) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM task_dependencies d JOIN tasks t ON t.id = d.depends_on_task_id " +
                            "WHERE d.task_id = ? AND t.status NOT IN ('COMPLETED', 'CANCELLED')")) {
                ps.setInt(1, taskId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() && rs.getInt(1) > 0;
                }
            }
        });
    }

    public Optional<Task> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Task> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE t.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Task task = map(rs);
                task.getDependencyIds().addAll(findDependencyIds(connection, id));
                return Optional.of(task);
            }
        }
    }

    public int insert(Task task) {
        return update(connection -> insert(connection, task));
    }

    public int insert(Connection connection, Task task) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO tasks(subject_id, topic_id, title, description, notes, created_at, due_at, priority, status, " +
                        "completed_at, updated_at, recurrence, recurrence_interval, custom_days, recurrence_end, " +
                        "plan_date, start_at, reminder_lead_minutes, reminder_reference, estimated_minutes, " +
                        "actual_minutes, sort_order, parent_task_id) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            writeTask(ps, task, true);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(Task task) {
        execute(connection -> update(connection, task));
    }

    public void update(Connection connection, Task task) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE tasks SET subject_id = ?, topic_id = ?, title = ?, description = ?, notes = ?, due_at = ?, priority = ?, " +
                        "status = ?, completed_at = ?, updated_at = ?, recurrence = ?, recurrence_interval = ?, " +
                        "custom_days = ?, recurrence_end = ?, plan_date = ?, start_at = ?, reminder_lead_minutes = ?, " +
                        "reminder_reference = ?, estimated_minutes = ?, actual_minutes = ?, sort_order = ?, " +
                        "parent_task_id = ? WHERE id = ?")) {
            writeTask(ps, task, false);
            ps.setInt(23, task.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM tasks WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private void writeTask(PreparedStatement ps, Task task, boolean insert) throws SQLException {
        if (task.getSubjectId() == null) {
            ps.setNull(1, java.sql.Types.INTEGER);
        } else {
            ps.setInt(1, task.getSubjectId());
        }
        if (task.getTopicId() == null) {
            ps.setNull(2, java.sql.Types.INTEGER);
        } else {
            ps.setInt(2, task.getTopicId());
        }
        ps.setString(3, task.getTitle());
        ps.setString(4, task.getDescription());
        ps.setString(5, task.getNotes());
        String now = LocalDateTime.now().toString();
        int index = 6;
        if (insert) {
            ps.setString(index++, now);
        }
        ps.setString(index++, DateUtils.toStorage(task.getDueAt()));
        ps.setString(index++, task.getPriority().name());
        ps.setString(index++, task.getStatus().name());
        ps.setString(index++, DateUtils.toStorage(task.getCompletedAt()));
        ps.setString(index++, now);
        ps.setString(index++, task.getRecurrence().name());
        ps.setInt(index++, task.getInterval());
        ps.setString(index++, task.getCustomDays());
        ps.setString(index++, DateUtils.toStorage(task.getRecurrenceEnd()));
        ps.setString(index++, DateUtils.toStorage(task.getPlanDate()));
        ps.setString(index++, DateUtils.toStorage(task.getStartAt()));
        setNullableInt(ps, index++, task.getReminderLeadMinutes());
        ps.setString(index++, task.getReminderReference().name());
        setNullableInt(ps, index++, task.getEstimatedMinutes());
        setNullableInt(ps, index++, task.getActualMinutes());
        ps.setInt(index++, task.getSortOrder());
        setNullableInt(ps, index++, task.getParentTaskId());
    }

    private List<Task> collect(PreparedStatement ps) throws SQLException {
        return collect(ps, ps.getConnection());
    }

    private List<Task> collect(PreparedStatement ps, Connection connection) throws SQLException {
        List<Task> result = new ArrayList<Task>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Task task = map(rs);
                task.getDependencyIds().addAll(findDependencyIds(connection, task.getId()));
                result.add(task);
            }
        }
        return result;
    }

    private Task map(ResultSet rs) throws SQLException {
        Task task = new Task();
        task.setId(rs.getInt("id"));
        task.setSubjectId(nullableInt(rs, "subject_id"));
        task.setSubjectName(nullableString(rs, "subject_name"));
        task.setTopicId(nullableInt(rs, "topic_id"));
        task.setTopicName(nullableString(rs, "topic_name"));
        task.setTitle(nullableString(rs, "title"));
        task.setDescription(nullableString(rs, "description"));
        task.setNotes(nullableString(rs, "notes"));
        task.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        task.setDueAt(DateUtils.parseDateTime(rs.getString("due_at")));
        task.setPriority(ScheduleRepository.parsePriority(rs.getString("priority")));
        task.setStatus(parseStatus(rs.getString("status")));
        task.setCompletedAt(DateUtils.parseDateTime(rs.getString("completed_at")));
        task.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
        task.setRecurrence(parseRecurrence(rs.getString("recurrence")));
        task.setInterval(rs.getInt("recurrence_interval"));
        task.setCustomDays(nullableString(rs, "custom_days"));
        task.setRecurrenceEnd(DateUtils.parseDate(rs.getString("recurrence_end")));
        task.setPlanDate(DateUtils.parseDate(rs.getString("plan_date")));
        task.setStartAt(DateUtils.parseDateTime(rs.getString("start_at")));
        task.setReminderLeadMinutes(nullableInt(rs, "reminder_lead_minutes"));
        task.setReminderReference(parseReminderReference(rs.getString("reminder_reference")));
        task.setEstimatedMinutes(nullableInt(rs, "estimated_minutes"));
        task.setActualMinutes(nullableInt(rs, "actual_minutes"));
        task.setSortOrder(rs.getInt("sort_order"));
        task.setParentTaskId(nullableInt(rs, "parent_task_id"));
        task.setChildCount(rs.getInt("child_count"));
        return task;
    }

    private static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, java.sql.Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    private static RecurrenceType parseRecurrence(String value) {
        try {
            return RecurrenceType.valueOf(value == null ? "NONE" : value);
        } catch (IllegalArgumentException e) {
            return RecurrenceType.NONE;
        }
    }

    private static ReminderReference parseReminderReference(String value) {
        try {
            return ReminderReference.valueOf(value == null ? "DEADLINE" : value);
        } catch (IllegalArgumentException e) {
            return ReminderReference.DEADLINE;
        }
    }

    private com.studyworkspace.model.TaskStatus parseStatus(String value) {
        try {
            return com.studyworkspace.model.TaskStatus.valueOf(value == null ? "NOT_STARTED" : value);
        } catch (IllegalArgumentException e) {
            return com.studyworkspace.model.TaskStatus.NOT_STARTED;
        }
    }
}
