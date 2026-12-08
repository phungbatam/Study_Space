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

import com.studyworkspace.model.Document;
import com.studyworkspace.model.StorageMode;
import com.studyworkspace.utils.DateUtils;

public class DocumentRepository extends JdbcRepository {
    private static final String SELECT = "SELECT d.*, COALESCE(f.name, 'Unfiled') AS folder_name, " +
            "COALESCE(s.name, '') AS subject_name, COALESCE(top.name, '') AS topic_name FROM documents d " +
            "LEFT JOIN folders f ON f.id = d.folder_id LEFT JOIN subjects s ON s.id = d.subject_id " +
            "LEFT JOIN subject_topics top ON top.id = d.topic_id";

    public List<Document> findAll() {
        return query(this::findAll);
    }

    public List<Document> findAll(Connection connection) throws SQLException {
        List<Document> result = new ArrayList<Document>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY d.name COLLATE NOCASE")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public List<Document> findByFolder(Integer folderId) {
        return query(connection -> findByFolder(connection, folderId));
    }

    public List<Document> findByFolder(Connection connection, Integer folderId) throws SQLException {
        String sql = SELECT + (folderId == null
                ? " WHERE d.folder_id IS NULL ORDER BY d.name COLLATE NOCASE"
                : " WHERE d.folder_id = ? ORDER BY d.name COLLATE NOCASE");
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (folderId != null) {
                ps.setInt(1, folderId);
            }
            List<Document> result = new ArrayList<Document>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        }
    }

    public Optional<Document> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Document> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE d.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public int insert(Document document) {
        return update(connection -> insert(connection, document));
    }

    public int insert(Connection connection, Document document) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO documents(folder_id, subject_id, topic_id, name, file_path, storage_mode, format, file_size, added_at, updated_at, notes) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            writeDocument(ps, document, 11);
            ps.setString(9, now);
            ps.setString(10, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(Document document) {
        execute(connection -> update(connection, document));
    }

    public void update(Connection connection, Document document) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE documents SET folder_id = ?, subject_id = ?, topic_id = ?, name = ?, file_path = ?, storage_mode = ?, format = ?, " +
                        "file_size = ?, updated_at = ?, notes = ? WHERE id = ?")) {
            writeDocument(ps, document, 10);
            ps.setString(9, LocalDateTime.now().toString());
            ps.setInt(11, document.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM documents WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private void writeDocument(PreparedStatement ps, Document document, int notesIndex) throws SQLException {
        if (document.getFolderId() == null) {
            ps.setNull(1, java.sql.Types.INTEGER);
        } else {
            ps.setInt(1, document.getFolderId());
        }
        if (document.getSubjectId() == null) {
            ps.setNull(2, java.sql.Types.INTEGER);
        } else {
            ps.setInt(2, document.getSubjectId());
        }
        if (document.getTopicId() == null) {
            ps.setNull(3, java.sql.Types.INTEGER);
        } else {
            ps.setInt(3, document.getTopicId());
        }
        ps.setString(4, document.getName());
        ps.setString(5, document.getFilePath());
        ps.setString(6, document.getStorageMode().name());
        ps.setString(7, document.getFormat());
        ps.setLong(8, document.getFileSize());
        ps.setString(notesIndex, document.getNotes());
    }

    private Document map(ResultSet rs) throws SQLException {
        Document document = new Document();
        document.setId(rs.getInt("id"));
        int folderId = rs.getInt("folder_id");
        document.setFolderId(rs.wasNull() ? null : folderId);
        int subjectId = rs.getInt("subject_id");
        document.setSubjectId(rs.wasNull() ? null : subjectId);
        document.setFolderName(nullableString(rs, "folder_name"));
        document.setSubjectName(nullableString(rs, "subject_name"));
        int topicId = rs.getInt("topic_id");
        document.setTopicId(rs.wasNull() ? null : topicId);
        document.setTopicName(nullableString(rs, "topic_name"));
        document.setName(nullableString(rs, "name"));
        document.setFilePath(nullableString(rs, "file_path"));
        String mode = rs.getString("storage_mode");
        try {
            document.setStorageMode(StorageMode.valueOf(mode == null ? "REFERENCE" : mode));
        } catch (IllegalArgumentException e) {
            document.setStorageMode(StorageMode.REFERENCE);
        }
        document.setFormat(nullableString(rs, "format"));
        document.setFileSize(rs.getLong("file_size"));
        document.setAddedAt(DateUtils.parseDateTime(rs.getString("added_at")));
        document.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
        document.setNotes(nullableString(rs, "notes"));
        return document;
    }
}
