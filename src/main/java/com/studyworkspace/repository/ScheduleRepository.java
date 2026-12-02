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

import com.studyworkspace.model.Priority;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleException;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.utils.DateUtils;

public class ScheduleRepository extends JdbcRepository {
    private static final String SELECT = "SELECT s.*, COALESCE(sub.name, '') AS subject_name FROM schedules s " +
            "LEFT JOIN subjects sub ON sub.id = s.subject_id";

    public List<Schedule> findAll() {
        return query(this::findAll);
    }

    public List<Schedule> findAll(Connection connection) throws SQLException {
        List<Schedule> result = new ArrayList<Schedule>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY s.start_ts")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public Optional<Schedule> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Schedule> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE s.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public int insert(Schedule schedule) {
        return update(connection -> insert(connection, schedule));
    }

    public int insert(Connection connection, Schedule schedule) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO schedules(subject_id, title, description, notes, start_ts, end_ts, color, priority, status, " +
                        "recurrence, recurrence_interval, custom_days, recurrence_end, timetable_id, room, teacher, " +
                        "period_start, period_end, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            writeSchedule(ps, schedule, 1);
            ps.setString(19, now);
            ps.setString(20, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(Schedule schedule) {
        execute(connection -> update(connection, schedule));
    }

    public void update(Connection connection, Schedule schedule) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE schedules SET subject_id = ?, title = ?, description = ?, notes = ?, start_ts = ?, end_ts = ?, " +
                        "color = ?, priority = ?, status = ?, recurrence = ?, recurrence_interval = ?, custom_days = ?, " +
                        "recurrence_end = ?, timetable_id = ?, room = ?, teacher = ?, period_start = ?, period_end = ?, " +
                        "updated_at = ? WHERE id = ?")) {
            writeSchedule(ps, schedule, 1);
            ps.setString(19, LocalDateTime.now().toString());
            ps.setInt(20, schedule.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM schedules WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public List<ScheduleException> findExceptions(int scheduleId) {
        return query(connection -> findExceptions(connection, scheduleId));
    }

    public List<ScheduleException> findExceptions(Connection connection, int scheduleId) throws SQLException {
        List<ScheduleException> result = new ArrayList<ScheduleException>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM schedule_exceptions WHERE schedule_id = ? ORDER BY occurrence_start")) {
            ps.setInt(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapException(rs));
                }
            }
        }
        return result;
    }

    public void saveException(ScheduleException exception) {
        execute(connection -> saveException(connection, exception));
    }

    public void saveException(Connection connection, ScheduleException exception) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO schedule_exceptions(schedule_id, occurrence_start, status, notes, is_deleted, " +
                        "override_subject_id, override_title, override_description, override_start_ts, override_end_ts, " +
                        "override_room, override_teacher, override_color, override_notes) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                        "ON CONFLICT(schedule_id, occurrence_start) DO UPDATE SET status = excluded.status, " +
                        "notes = excluded.notes, is_deleted = excluded.is_deleted, " +
                        "override_subject_id = excluded.override_subject_id, override_title = excluded.override_title, " +
                        "override_description = excluded.override_description, " +
                        "override_start_ts = excluded.override_start_ts, override_end_ts = excluded.override_end_ts, " +
                        "override_room = excluded.override_room, override_teacher = excluded.override_teacher, " +
                        "override_color = excluded.override_color, override_notes = excluded.override_notes")) {
            ps.setInt(1, exception.getScheduleId());
            ps.setString(2, DateUtils.toStorage(exception.getOccurrenceStart()));
            ps.setString(3, (exception.getStatus() == null ? ScheduleStatus.UPCOMING : exception.getStatus()).name());
            ps.setString(4, exception.getNotes());
            ps.setInt(5, exception.isDeleted() ? 1 : 0);
            setNullableInt(ps, 6, exception.getOverrideSubjectId());
            ps.setString(7, exception.getOverrideTitle());
            ps.setString(8, exception.getOverrideDescription());
            ps.setString(9, DateUtils.toStorage(exception.getOverrideStart()));
            ps.setString(10, DateUtils.toStorage(exception.getOverrideEnd()));
            ps.setString(11, exception.getOverrideRoom());
            ps.setString(12, exception.getOverrideTeacher());
            ps.setString(13, exception.getOverrideColor());
            ps.setString(14, exception.getOverrideNotes());
            ps.executeUpdate();
        }
    }

    public void deleteException(Connection connection, int scheduleId, LocalDateTime occurrenceStart) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM schedule_exceptions WHERE schedule_id = ? AND occurrence_start = ?")) {
            ps.setInt(1, scheduleId);
            ps.setString(2, DateUtils.toStorage(occurrenceStart));
            ps.executeUpdate();
        }
    }

    public void deleteExceptions(Connection connection, int scheduleId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM schedule_exceptions WHERE schedule_id = ?")) {
            ps.setInt(1, scheduleId);
            ps.executeUpdate();
        }
    }

    private void writeSchedule(PreparedStatement ps, Schedule schedule, int offset) throws SQLException {
        setNullableInt(ps, offset, schedule.getSubjectId());
        ps.setString(offset + 1, schedule.getTitle());
        ps.setString(offset + 2, schedule.getDescription());
        ps.setString(offset + 3, schedule.getNotes());
        ps.setString(offset + 4, DateUtils.toStorage(schedule.getStart()));
        ps.setString(offset + 5, DateUtils.toStorage(schedule.getEnd()));
        ps.setString(offset + 6, schedule.getColor());
        ps.setString(offset + 7, schedule.getPriority().name());
        ps.setString(offset + 8, schedule.getStatus().name());
        ps.setString(offset + 9, schedule.getRecurrence().name());
        ps.setInt(offset + 10, schedule.getInterval());
        ps.setString(offset + 11, schedule.getCustomDays());
        ps.setString(offset + 12, DateUtils.toStorage(schedule.getRecurrenceEnd()));
        setNullableInt(ps, offset + 13, schedule.getTimetableId());
        ps.setString(offset + 14, schedule.getRoom());
        ps.setString(offset + 15, schedule.getTeacher());
        setNullableInt(ps, offset + 16, schedule.getPeriodStart());
        setNullableInt(ps, offset + 17, schedule.getPeriodEnd());
    }

    private Schedule map(ResultSet rs) throws SQLException {
        Schedule schedule = new Schedule();
        schedule.setId(rs.getInt("id"));
        schedule.setSubjectId(nullableInt(rs, "subject_id"));
        schedule.setSubjectName(nullableString(rs, "subject_name"));
        schedule.setTitle(nullableString(rs, "title"));
        schedule.setDescription(nullableString(rs, "description"));
        schedule.setNotes(nullableString(rs, "notes"));
        schedule.setStart(DateUtils.parseDateTime(rs.getString("start_ts")));
        schedule.setEnd(DateUtils.parseDateTime(rs.getString("end_ts")));
        schedule.setColor(nullableString(rs, "color"));
        schedule.setPriority(parsePriority(rs.getString("priority")));
        schedule.setStatus(parseStatus(rs.getString("status")));
        schedule.setRecurrence(parseRecurrence(rs.getString("recurrence")));
        schedule.setInterval(rs.getInt("recurrence_interval"));
        schedule.setCustomDays(nullableString(rs, "custom_days"));
        schedule.setRecurrenceEnd(DateUtils.parseDate(rs.getString("recurrence_end")));
        schedule.setTimetableId(nullableInt(rs, "timetable_id"));
        schedule.setRoom(nullableString(rs, "room"));
        schedule.setTeacher(nullableString(rs, "teacher"));
        schedule.setPeriodStart(nullableInt(rs, "period_start"));
        schedule.setPeriodEnd(nullableInt(rs, "period_end"));
        schedule.setCreatedAt(nullableString(rs, "created_at"));
        schedule.setUpdatedAt(nullableString(rs, "updated_at"));
        return schedule;
    }

    private ScheduleException mapException(ResultSet rs) throws SQLException {
        ScheduleException exception = new ScheduleException();
        exception.setScheduleId(rs.getInt("schedule_id"));
        exception.setOccurrenceStart(DateUtils.parseDateTime(rs.getString("occurrence_start")));
        exception.setStatus(parseStatus(rs.getString("status")));
        exception.setNotes(nullableString(rs, "notes"));
        exception.setDeleted(rs.getInt("is_deleted") == 1);
        exception.setOverrideSubjectId(nullableInt(rs, "override_subject_id"));
        exception.setOverrideTitle(rs.getString("override_title"));
        exception.setOverrideDescription(rs.getString("override_description"));
        exception.setOverrideStart(DateUtils.parseDateTime(rs.getString("override_start_ts")));
        exception.setOverrideEnd(DateUtils.parseDateTime(rs.getString("override_end_ts")));
        exception.setOverrideRoom(rs.getString("override_room"));
        exception.setOverrideTeacher(rs.getString("override_teacher"));
        exception.setOverrideColor(rs.getString("override_color"));
        exception.setOverrideNotes(rs.getString("override_notes"));
        return exception;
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

    static Priority parsePriority(String value) {
        try {
            return Priority.valueOf(value == null ? "MEDIUM" : value);
        } catch (IllegalArgumentException e) {
            return Priority.MEDIUM;
        }
    }

    static ScheduleStatus parseStatus(String value) {
        try {
            return ScheduleStatus.valueOf(value == null ? "UPCOMING" : value);
        } catch (IllegalArgumentException e) {
            return ScheduleStatus.UPCOMING;
        }
    }

    static RecurrenceType parseRecurrence(String value) {
        try {
            return RecurrenceType.valueOf(value == null ? "NONE" : value);
        } catch (IllegalArgumentException e) {
            return RecurrenceType.NONE;
        }
    }
}
