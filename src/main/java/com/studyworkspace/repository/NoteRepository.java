package com.studyworkspace.repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studyworkspace.model.Note;
import com.studyworkspace.utils.DateUtils;

public class NoteRepository extends JdbcRepository {
    public List<Note> findAll(String query, Integer subjectId) {
        return query(connection -> {
            List<Note> result = new ArrayList<Note>();
            StringBuilder sql = new StringBuilder(
                    "SELECT n.*, s.name AS subject_name FROM notes n "
                    + "LEFT JOIN subjects s ON s.id = n.subject_id WHERE 1=1");
            List<Object> params = new ArrayList<Object>();
            if (query != null && !query.trim().isEmpty()) {
                sql.append(" AND (LOWER(n.title) LIKE ? OR LOWER(n.content) LIKE ?)");
                String like = "%" + query.trim().toLowerCase() + "%";
                params.add(like);
                params.add(like);
            }
            if (subjectId != null && subjectId.intValue() > 0) {
                sql.append(" AND n.subject_id = ?");
                params.add(subjectId);
            }
            sql.append(" ORDER BY n.pinned DESC, n.updated_at DESC, n.id DESC");
            try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(map(rs));
                    }
                }
            }
            return result;
        });
    }

    public Optional<Note> findById(int id) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT n.*, s.name AS subject_name FROM notes n "
                    + "LEFT JOIN subjects s ON s.id = n.subject_id WHERE n.id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.<Note>empty();
                }
            }
        });
    }

    public int insert(Note note) {
        return update(connection -> {
            LocalDateTime now = LocalDateTime.now();
            note.setCreatedAt(now);
            note.setUpdatedAt(now);
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO notes(title, content, subject_id, pinned, color, parent_note_id, icon, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                bind(ps, note);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    return keys.next() ? keys.getInt(1) : 0;
                }
            }
        });
    }

    public void update(Note note) {
        execute(connection -> {
            note.setUpdatedAt(LocalDateTime.now());
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE notes SET title=?, content=?, subject_id=?, pinned=?, color=?, parent_note_id=?, icon=?, created_at=?, updated_at=? WHERE id=?")) {
                bind(ps, note);
                ps.setInt(10, note.getId());
                ps.executeUpdate();
            }
        });
    }

    public void delete(int id) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM notes WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        });
    }

    private void bind(PreparedStatement ps, Note note) throws SQLException {
        ps.setString(1, note.getTitle());
        ps.setString(2, note.getContent());
        if (note.getSubjectId() == null) ps.setNull(3, java.sql.Types.INTEGER); else ps.setInt(3, note.getSubjectId().intValue());
        ps.setInt(4, note.isPinned() ? 1 : 0);
        ps.setString(5, note.getColor());
        if (note.getParentNoteId() == null) ps.setNull(6, java.sql.Types.INTEGER); else ps.setInt(6, note.getParentNoteId().intValue());
        ps.setString(7, note.getIcon());
        ps.setString(8, note.getCreatedAt().toString());
        ps.setString(9, note.getUpdatedAt().toString());
    }

    private Note map(ResultSet rs) throws SQLException {
        Note n = new Note();
        n.setId(rs.getInt("id"));
        n.setTitle(nullableString(rs, "title"));
        n.setContent(nullableString(rs, "content"));
        int sid = rs.getInt("subject_id");
        n.setSubjectId(rs.wasNull() ? null : Integer.valueOf(sid));
        n.setSubjectName(nullableString(rs, "subject_name"));
        n.setPinned(rs.getInt("pinned") == 1);
        n.setColor(nullableString(rs, "color"));
        int pid = 0;
        try { pid = rs.getInt("parent_note_id"); if (rs.wasNull()) n.setParentNoteId(null); else n.setParentNoteId(Integer.valueOf(pid)); } catch (SQLException e) { n.setParentNoteId(null); }
        try { n.setIcon(nullableString(rs, "icon")); } catch (SQLException e) { n.setIcon("file"); }
        n.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        n.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
        return n;
    }
}
