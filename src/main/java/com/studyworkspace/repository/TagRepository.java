package com.studyworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.model.Tag;

public class TagRepository extends JdbcRepository {
    public List<Tag> findAll() {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT id, name, color FROM tags ORDER BY name")) {
                return collect(ps);
            }
        });
    }

    public List<Tag> findForTask(int taskId) {
        return query(connection -> findForTask(connection, taskId));
    }

    public List<Tag> findForTask(Connection connection, int taskId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT t.id, t.name, t.color FROM tags t " +
                        "JOIN task_tags link ON link.tag_id = t.id WHERE link.task_id = ? ORDER BY t.name")) {
            ps.setInt(1, taskId);
            return collect(ps);
        }
    }

    public List<Tag> findForDocument(int documentId) {
        return query(connection -> findForDocument(connection, documentId));
    }

    public List<Tag> findForDocument(Connection connection, int documentId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT t.id, t.name, t.color FROM tags t " +
                        "JOIN document_tags link ON link.tag_id = t.id WHERE link.document_id = ? ORDER BY t.name")) {
            ps.setInt(1, documentId);
            return collect(ps);
        }
    }

    public List<Tag> findForNote(int noteId) {
        return query(connection -> findForNote(connection, noteId));
    }

    public List<Tag> findForNote(Connection connection, int noteId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT t.id, t.name, t.color FROM tags t " +
                        "JOIN note_tags link ON link.tag_id = t.id WHERE link.note_id = ? ORDER BY t.name")) {
            ps.setInt(1, noteId);
            return collect(ps);
        }
    }

    public int create(String name, String color) {
        return update(connection -> create(connection, name, color));
    }

    public int create(Connection connection, String name, String color) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO tags(name, color, created_at) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, color == null || color.trim().isEmpty() ? "#6366F1" : color.trim());
            ps.setString(3, LocalDateTime.now().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next() && keys.getInt(1) > 0) {
                    return keys.getInt(1);
                }
            }
        }
        try (PreparedStatement ps = connection.prepareStatement("SELECT id FROM tags WHERE name = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void rename(int id, String name) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("UPDATE tags SET name = ? WHERE id = ?")) {
                ps.setString(1, name);
                ps.setInt(2, id);
                ps.executeUpdate();
            }
        });
    }

    public void setColor(int id, String color) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("UPDATE tags SET color = ? WHERE id = ?")) {
                ps.setString(1, color);
                ps.setInt(2, id);
                ps.executeUpdate();
            }
        });
    }

    public void delete(int id) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM tags WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        });
    }

    public void replaceTaskTags(Connection connection, int taskId, List<Integer> tagIds) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM task_tags WHERE task_id = ?")) {
            ps.setInt(1, taskId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO task_tags(task_id, tag_id) VALUES (?, ?)")) {
            for (Integer tagId : tagIds) {
                ps.setInt(1, taskId);
                ps.setInt(2, tagId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public void replaceDocumentTags(Connection connection, int documentId, List<Integer> tagIds) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM document_tags WHERE document_id = ?")) {
            ps.setInt(1, documentId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO document_tags(document_id, tag_id) VALUES (?, ?)")) {
            for (Integer tagId : tagIds) {
                ps.setInt(1, documentId);
                ps.setInt(2, tagId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public void replaceNoteTags(Connection connection, int noteId, List<Integer> tagIds) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM note_tags WHERE note_id = ?")) {
            ps.setInt(1, noteId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO note_tags(note_id, tag_id) VALUES (?, ?)")) {
            for (Integer tagId : tagIds) {
                ps.setInt(1, noteId);
                ps.setInt(2, tagId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public int itemCount(int tagId) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT (SELECT COUNT(*) FROM task_tags WHERE tag_id = ?) + " +
                            "(SELECT COUNT(*) FROM document_tags WHERE tag_id = ?) + " +
                            "(SELECT COUNT(*) FROM note_tags WHERE tag_id = ?)")) {
                ps.setInt(1, tagId);
                ps.setInt(2, tagId);
                ps.setInt(3, tagId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    public int taskCount(int tagId) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM task_tags WHERE tag_id = ?")) {
                ps.setInt(1, tagId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    public int documentCount(int tagId) {
        return query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM document_tags WHERE tag_id = ?")) {
                ps.setInt(1, tagId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    private List<Tag> collect(PreparedStatement ps) throws SQLException {
        List<Tag> result = new ArrayList<Tag>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Tag tag = new Tag();
                tag.setId(rs.getInt("id"));
                tag.setName(nullableString(rs, "name"));
                tag.setColor(nullableString(rs, "color"));
                result.add(tag);
            }
        }
        return result;
    }
}
