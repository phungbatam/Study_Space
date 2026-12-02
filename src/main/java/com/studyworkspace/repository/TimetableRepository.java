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

import com.studyworkspace.model.Timetable;
import com.studyworkspace.utils.DateUtils;

public class TimetableRepository extends JdbcRepository {
    private static final String SELECT = "SELECT * FROM timetables";

    public List<Timetable> findAll() {
        return query(this::findAll);
    }

    public List<Timetable> findAll(Connection connection) throws SQLException {
        List<Timetable> result = new ArrayList<Timetable>();
        try (PreparedStatement ps = connection.prepareStatement(
                SELECT + " ORDER BY active DESC, name COLLATE NOCASE")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public Optional<Timetable> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Timetable> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<Timetable> findActive() {
        return query(this::findActive);
    }

    public Optional<Timetable> findActive(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE active = 1 LIMIT 1")) {
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public int insert(Timetable timetable) {
        return update(connection -> insert(connection, timetable));
    }

    public int insert(Connection connection, Timetable timetable) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO timetables(name, start_date, end_date, active, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, timetable.getName());
            ps.setString(2, DateUtils.toStorage(timetable.getStartDate()));
            ps.setString(3, DateUtils.toStorage(timetable.getEndDate()));
            ps.setInt(4, timetable.isActive() ? 1 : 0);
            ps.setString(5, now);
            ps.setString(6, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(Timetable timetable) {
        execute(connection -> update(connection, timetable));
    }

    public void update(Connection connection, Timetable timetable) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE timetables SET name = ?, start_date = ?, end_date = ?, active = ?, updated_at = ? WHERE id = ?")) {
            ps.setString(1, timetable.getName());
            ps.setString(2, DateUtils.toStorage(timetable.getStartDate()));
            ps.setString(3, DateUtils.toStorage(timetable.getEndDate()));
            ps.setInt(4, timetable.isActive() ? 1 : 0);
            ps.setString(5, LocalDateTime.now().toString());
            ps.setInt(6, timetable.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM timetables WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public void activate(int id) {
        execute(connection -> activate(connection, id));
    }

    public void deactivateAll(Connection connection) throws SQLException {
        try (PreparedStatement deactivate = connection.prepareStatement(
                "UPDATE timetables SET active = 0, updated_at = ? WHERE active = 1")) {
            deactivate.setString(1, LocalDateTime.now().toString());
            deactivate.executeUpdate();
        }
    }

    public void activate(Connection connection, int id) throws SQLException {
        deactivateAll(connection);
        try (PreparedStatement activate = connection.prepareStatement(
                "UPDATE timetables SET active = 1, updated_at = ? WHERE id = ?")) {
            activate.setString(1, LocalDateTime.now().toString());
            activate.setInt(2, id);
            if (activate.executeUpdate() == 0) {
                throw new SQLException("Timetable not found: " + id);
            }
        }
    }

    private Timetable map(ResultSet rs) throws SQLException {
        Timetable timetable = new Timetable();
        timetable.setId(rs.getInt("id"));
        timetable.setName(nullableString(rs, "name"));
        timetable.setStartDate(DateUtils.parseDate(rs.getString("start_date")));
        timetable.setEndDate(DateUtils.parseDate(rs.getString("end_date")));
        timetable.setActive(rs.getInt("active") == 1);
        timetable.setCreatedAt(nullableString(rs, "created_at"));
        timetable.setUpdatedAt(nullableString(rs, "updated_at"));
        return timetable;
    }
}
