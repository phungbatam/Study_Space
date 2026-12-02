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

import com.studyworkspace.model.TimetablePeriod;
import com.studyworkspace.utils.DateUtils;

public class TimetablePeriodRepository extends JdbcRepository {
    public Optional<TimetablePeriod> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<TimetablePeriod> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM timetable_periods WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<TimetablePeriod> findByTimetable(int timetableId) {
        return query(connection -> findByTimetable(connection, timetableId));
    }

    public List<TimetablePeriod> findByTimetable(Connection connection, int timetableId) throws SQLException {
        List<TimetablePeriod> result = new ArrayList<TimetablePeriod>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM timetable_periods WHERE timetable_id = ? ORDER BY position")) {
            ps.setInt(1, timetableId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public int insert(TimetablePeriod period) {
        return update(connection -> insert(connection, period));
    }

    public int insert(Connection connection, TimetablePeriod period) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO timetable_periods(timetable_id, position, label, start_time, end_time, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, period.getTimetableId());
            ps.setInt(2, period.getPosition());
            ps.setString(3, period.getLabel());
            ps.setString(4, DateUtils.toStorage(period.getStartTime()));
            ps.setString(5, DateUtils.toStorage(period.getEndTime()));
            ps.setString(6, now);
            ps.setString(7, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(TimetablePeriod period) {
        execute(connection -> update(connection, period));
    }

    public void update(Connection connection, TimetablePeriod period) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE timetable_periods SET position = ?, label = ?, start_time = ?, end_time = ?, updated_at = ? WHERE id = ?")) {
            ps.setInt(1, period.getPosition());
            ps.setString(2, period.getLabel());
            ps.setString(3, DateUtils.toStorage(period.getStartTime()));
            ps.setString(4, DateUtils.toStorage(period.getEndTime()));
            ps.setString(5, LocalDateTime.now().toString());
            ps.setInt(6, period.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM timetable_periods WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public void deleteForTimetable(Connection connection, int timetableId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM timetable_periods WHERE timetable_id = ?")) {
            ps.setInt(1, timetableId);
            ps.executeUpdate();
        }
    }

    private TimetablePeriod map(ResultSet rs) throws SQLException {
        TimetablePeriod period = new TimetablePeriod();
        period.setId(rs.getInt("id"));
        period.setTimetableId(rs.getInt("timetable_id"));
        period.setPosition(rs.getInt("position"));
        period.setLabel(nullableString(rs, "label"));
        period.setStartTime(DateUtils.parseTime(rs.getString("start_time")));
        period.setEndTime(DateUtils.parseTime(rs.getString("end_time")));
        period.setCreatedAt(nullableString(rs, "created_at"));
        period.setUpdatedAt(nullableString(rs, "updated_at"));
        return period;
    }
}
