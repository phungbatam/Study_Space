package com.studyworkspace.repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.studyworkspace.model.Habit;
import com.studyworkspace.model.HabitLog;
import com.studyworkspace.utils.DateUtils;

public class HabitRepository extends JdbcRepository {
    public List<Habit> findAll(boolean includeArchived) {
        return query(connection -> {
            List<Habit> result = new ArrayList<Habit>();
            String sql = "SELECT * FROM habits" + (includeArchived ? "" : " WHERE archived = 0")
                    + " ORDER BY archived ASC, name COLLATE NOCASE";
            try (PreparedStatement ps = connection.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapHabit(rs));
                }
            }
            return result;
        });
    }

    public Optional<Habit> findById(int id) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM habits WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapHabit(rs)) : Optional.<Habit>empty();
                }
            }
        });
    }

    public int insert(Habit habit) {
        return update(connection -> {
            LocalDateTime now = LocalDateTime.now();
            habit.setCreatedAt(now);
            habit.setUpdatedAt(now);
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO habits(name, description, color, icon, target_per_week, archived, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                bindHabit(ps, habit);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    return keys.next() ? keys.getInt(1) : 0;
                }
            }
        });
    }

    public void update(Habit habit) {
        execute(connection -> {
            habit.setUpdatedAt(LocalDateTime.now());
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE habits SET name=?, description=?, color=?, icon=?, target_per_week=?, archived=?, created_at=?, updated_at=? WHERE id=?")) {
                bindHabit(ps, habit);
                ps.setInt(9, habit.getId());
                ps.executeUpdate();
            }
        });
    }

    public void delete(int id) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM habits WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        });
    }

    public List<HabitLog> logsForHabit(int habitId, LocalDate from, LocalDate to) {
        return query(connection -> {
            List<HabitLog> result = new ArrayList<HabitLog>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT * FROM habit_logs WHERE habit_id = ? AND log_date >= ? AND log_date <= ? ORDER BY log_date")) {
                ps.setInt(1, habitId);
                ps.setString(2, from.toString());
                ps.setString(3, to.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) result.add(mapLog(rs));
                }
            }
            return result;
        });
    }

    public Set<LocalDate> completedDates(int habitId, LocalDate from, LocalDate to) {
        return query(connection -> {
            Set<LocalDate> result = new LinkedHashSet<LocalDate>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT log_date FROM habit_logs WHERE habit_id = ? AND completed = 1 AND log_date >= ? AND log_date <= ?")) {
                ps.setInt(1, habitId);
                ps.setString(2, from.toString());
                ps.setString(3, to.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDate d = DateUtils.parseDate(rs.getString("log_date"));
                        if (d != null) result.add(d);
                    }
                }
            }
            return result;
        });
    }

    public boolean isCompleted(int habitId, LocalDate date) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT completed FROM habit_logs WHERE habit_id = ? AND log_date = ?")) {
                ps.setInt(1, habitId);
                ps.setString(2, date.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() && rs.getInt("completed") == 1;
                }
            }
        });
    }

    public void setCompleted(int habitId, LocalDate date, boolean completed) {
        execute(connection -> {
            if (!completed) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM habit_logs WHERE habit_id = ? AND log_date = ?")) {
                    ps.setInt(1, habitId);
                    ps.setString(2, date.toString());
                    ps.executeUpdate();
                }
                return;
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO habit_logs(habit_id, log_date, completed, note, created_at) VALUES (?, ?, 1, '', ?) "
                    + "ON CONFLICT(habit_id, log_date) DO UPDATE SET completed=1")) {
                ps.setInt(1, habitId);
                ps.setString(2, date.toString());
                ps.setString(3, LocalDateTime.now().toString());
                ps.executeUpdate();
            }
        });
    }

    public int countCompletedBetween(int habitId, LocalDate from, LocalDate to) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM habit_logs WHERE habit_id = ? AND completed = 1 AND log_date >= ? AND log_date <= ?")) {
                ps.setInt(1, habitId);
                ps.setString(2, from.toString());
                ps.setString(3, to.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    private void bindHabit(PreparedStatement ps, Habit habit) throws SQLException {
        ps.setString(1, habit.getName());
        ps.setString(2, habit.getDescription());
        ps.setString(3, habit.getColor());
        ps.setString(4, habit.getIcon());
        ps.setInt(5, habit.getTargetPerWeek());
        ps.setInt(6, habit.isArchived() ? 1 : 0);
        ps.setString(7, habit.getCreatedAt().toString());
        ps.setString(8, habit.getUpdatedAt().toString());
    }

    private Habit mapHabit(ResultSet rs) throws SQLException {
        Habit h = new Habit();
        h.setId(rs.getInt("id"));
        h.setName(nullableString(rs, "name"));
        h.setDescription(nullableString(rs, "description"));
        h.setColor(nullableString(rs, "color"));
        h.setIcon(nullableString(rs, "icon"));
        h.setTargetPerWeek(rs.getInt("target_per_week"));
        h.setArchived(rs.getInt("archived") == 1);
        h.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        h.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
        return h;
    }

    private HabitLog mapLog(ResultSet rs) throws SQLException {
        HabitLog l = new HabitLog();
        l.setId(rs.getInt("id"));
        l.setHabitId(rs.getInt("habit_id"));
        l.setLogDate(DateUtils.parseDate(rs.getString("log_date")));
        l.setCompleted(rs.getInt("completed") == 1);
        l.setNote(nullableString(rs, "note"));
        l.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        return l;
    }
}
