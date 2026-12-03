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
    private static final String SELECT = "SELECT t.*, COALESCE(sub.name, '') AS subject_name FROM tasks t " +
            "LEFT JOIN subjects sub ON sub.id = t.subject_id";

    public List<Task> findAll() {
        return query(this::findAll);
    }

    public List<Task> findAll(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY t.due_at IS NULL, t.due_at")) {
            return collect(ps);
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
            return collect(ps);
        }
    }

    public List<Task> findByPlanDate(LocalDate date) {
        return query(connection -> findByPlanDate(connection, date));
    }

    public List<Task> findByPlanDate(Connection connection, LocalDate date) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.plan_date = ? ORDER BY t.start_at IS NULL, t.start_at, t.due_at IS NULL, t.due_at")) {
            ps.setString(1, DateUtils.toStorage(date));
            return collect(ps);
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
            return collect(ps);
        }
    }

    public List<Task> findUnplanned() {
        return query(this::findUnplanned);
    }

    public List<Task> findUnplanned(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT +
                " WHERE t.plan_date IS NULL ORDER BY t.due_at IS NULL, t.due_at, t.id")) {
            return collect(ps);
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
            return collect(ps);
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
            return collect(ps);
        }
    }

    public List<Task> findBySubject(int subjectId) {
        return query(connection -> findBySubject(connection, subjectId));
    }

    public List<Task> findBySubject(Connection connection, int subjectId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE t.subject_id = ? ORDER BY t.due_at")) {
            ps.setInt(1, subjectId);
            return collect(ps);
        }
    }

    public Optional<Task> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Task> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE t.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public int insert(Task task) {
        return update(connection -> insert(connection, task));
    }

    public int insert(Connection connection, Task task) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO tasks(subject_id, title, description, notes, created_at, due_at, priority, status, " +
                        "completed_at, updated_at, recurrence, recurrence_interval, custom_days, recurrence_end, " +
                        "plan_date, start_at, reminder_lead_minutes, reminder_reference) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
                "UPDATE tasks SET subject_id = ?, title = ?, description = ?, notes = ?, due_at = ?, priority = ?, " +
                        "status = ?, completed_at = ?, updated_at = ?, recurrence = ?, recurrence_interval = ?, " +
                        "custom_days = ?, recurrence_end = ?, plan_date = ?, start_at = ?, reminder_lead_minutes = ?, " +
                        "reminder_reference = ? WHERE id = ?")) {
            writeTask(ps, task, false);
            ps.setInt(18, task.getId());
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
        ps.setString(2, task.getTitle());
        ps.setString(3, task.getDescription());
        ps.setString(4, task.getNotes());
        if (insert) {
            String now = LocalDateTime.now().toString();
            ps.setString(5, now);
            ps.setString(6, DateUtils.toStorage(task.getDueAt()));
            ps.setString(7, task.getPriority().name());
            ps.setString(8, task.getStatus().name());
            ps.setString(9, DateUtils.toStorage(task.getCompletedAt()));
            ps.setString(10, now);
            ps.setString(11, task.getRecurrence().name());
            ps.setInt(12, task.getInterval());
            ps.setString(13, task.getCustomDays());
            ps.setString(14, DateUtils.toStorage(task.getRecurrenceEnd()));
            ps.setString(15, DateUtils.toStorage(task.getPlanDate()));
            ps.setString(16, DateUtils.toStorage(task.getStartAt()));
            setNullableInt(ps, 17, task.getReminderLeadMinutes());
            ps.setString(18, task.getReminderReference().name());
        } else {
            ps.setString(5, DateUtils.toStorage(task.getDueAt()));
            ps.setString(6, task.getPriority().name());
            ps.setString(7, task.getStatus().name());
            ps.setString(8, DateUtils.toStorage(task.getCompletedAt()));
            ps.setString(9, LocalDateTime.now().toString());
            ps.setString(10, task.getRecurrence().name());
            ps.setInt(11, task.getInterval());
            ps.setString(12, task.getCustomDays());
            ps.setString(13, DateUtils.toStorage(task.getRecurrenceEnd()));
            ps.setString(14, DateUtils.toStorage(task.getPlanDate()));
            ps.setString(15, DateUtils.toStorage(task.getStartAt()));
            setNullableInt(ps, 16, task.getReminderLeadMinutes());
            ps.setString(17, task.getReminderReference().name());
        }
    }

    private List<Task> collect(PreparedStatement ps) throws SQLException {
        List<Task> result = new ArrayList<Task>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
        }
        return result;
    }

    private Task map(ResultSet rs) throws SQLException {
        Task task = new Task();
        task.setId(rs.getInt("id"));
        task.setSubjectId(nullableInt(rs, "subject_id"));
        task.setSubjectName(nullableString(rs, "subject_name"));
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
