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

import com.studyworkspace.model.Folder;
import com.studyworkspace.utils.DateUtils;

public class FolderRepository extends JdbcRepository {
    private static final String SELECT = "SELECT f.*, (SELECT COUNT(*) FROM documents d WHERE d.folder_id = f.id) AS doc_count FROM folders f";

    public List<Folder> findAll() {
        return query(this::findAll);
    }

    public List<Folder> findAll(Connection connection) throws SQLException {
        List<Folder> result = new ArrayList<Folder>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY f.name COLLATE NOCASE")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public Optional<Folder> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<Folder> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE f.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public int insert(Folder folder) {
        return update(connection -> insert(connection, folder));
    }

    public int insert(Connection connection, Folder folder) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO folders(name, parent_id, created_at, updated_at) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, folder.getName());
            if (folder.getParentId() == null) {
                ps.setNull(2, java.sql.Types.INTEGER);
            } else {
                ps.setInt(2, folder.getParentId());
            }
            ps.setString(3, now);
            ps.setString(4, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(Folder folder) {
        execute(connection -> update(connection, folder));
    }

    public void update(Connection connection, Folder folder) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE folders SET name = ?, parent_id = ?, updated_at = ? WHERE id = ?")) {
            ps.setString(1, folder.getName());
            if (folder.getParentId() == null) {
                ps.setNull(2, java.sql.Types.INTEGER);
            } else {
                ps.setInt(2, folder.getParentId());
            }
            ps.setString(3, LocalDateTime.now().toString());
            ps.setInt(4, folder.getId());
            ps.executeUpdate();
        }
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM folders WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public List<Integer> descendantIds(Connection connection, int folderId) throws SQLException {
        List<Integer> ids = new ArrayList<Integer>();
        collectDescendants(connection, folderId, ids);
        return ids;
    }

    private void collectDescendants(Connection connection, int folderId, List<Integer> ids) throws SQLException {
        ids.add(folderId);
        List<Integer> children = new ArrayList<Integer>();
        try (PreparedStatement ps = connection.prepareStatement("SELECT id FROM folders WHERE parent_id = ?")) {
            ps.setInt(1, folderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    children.add(rs.getInt(1));
                }
            }
        }
        for (Integer child : children) {
            collectDescendants(connection, child, ids);
        }
    }

    private Folder map(ResultSet rs) throws SQLException {
        Folder folder = new Folder();
        folder.setId(rs.getInt("id"));
        folder.setName(nullableString(rs, "name"));
        int parentId = rs.getInt("parent_id");
        folder.setParentId(rs.wasNull() ? null : parentId);
        folder.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        folder.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
        folder.setDirectDocumentCount(rs.getInt("doc_count"));
        return folder;
    }
}
