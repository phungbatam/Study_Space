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
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.TopicKind;
import com.studyworkspace.model.TopicStatus;
import com.studyworkspace.utils.DateUtils;

public class SubjectTopicRepository extends JdbcRepository {
    public List<SubjectTopic> findBySubject(int subjectId) {
        return query(connection -> findBySubject(connection, subjectId));
    }

    public List<SubjectTopic> findBySubject(Connection connection, int subjectId) throws SQLException {
        List<SubjectTopic> result = new ArrayList<SubjectTopic>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT t.*, (SELECT COUNT(*) FROM subject_topics c WHERE c.parent_id = t.id) AS child_count " +
                        "FROM subject_topics t WHERE t.subject_id = ? ORDER BY t.parent_id IS NULL DESC, t.position, t.id")) {
            ps.setInt(1, subjectId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        hydrateTags(connection, result);
        return result;
    }

    public Optional<SubjectTopic> findById(int id) {
        return query(connection -> findById(connection, id));
    }

    public Optional<SubjectTopic> findById(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT t.*, (SELECT COUNT(*) FROM subject_topics c WHERE c.parent_id = t.id) AS child_count " +
                        "FROM subject_topics t WHERE t.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                SubjectTopic topic = map(rs);
                List<SubjectTopic> one = new ArrayList<SubjectTopic>();
                one.add(topic);
                hydrateTags(connection, one);
                return Optional.of(topic);
            }
        }
    }

    public List<SubjectTopic> findByParent(int subjectId, Integer parentId) {
        return query(connection -> {
            List<SubjectTopic> result = new ArrayList<SubjectTopic>();
            String sql = "SELECT t.*, (SELECT COUNT(*) FROM subject_topics c WHERE c.parent_id = t.id) AS child_count " +
                    "FROM subject_topics t WHERE t.subject_id = ? AND " +
                    (parentId == null ? "t.parent_id IS NULL" : "t.parent_id = ?") + " ORDER BY t.position, t.id";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setInt(1, subjectId);
                if (parentId != null) {
                    ps.setInt(2, parentId.intValue());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(map(rs));
                    }
                }
            }
            hydrateTags(connection, result);
            return result;
        });
    }

    public int insert(SubjectTopic topic) {
        return update(connection -> insert(connection, topic));
    }

    public int insert(Connection connection, SubjectTopic topic) throws SQLException {
        String now = LocalDateTime.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO subject_topics(subject_id, parent_id, name, notes, position, progress, kind, description, " +
                        "objectives, status, priority, estimated_minutes, completed_at, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            write(ps, topic, now, true);
            ps.executeUpdate();
            int id;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                id = keys.next() ? keys.getInt(1) : 0;
            }
            replaceTags(connection, id, topic.getTagIds());
            return id;
        }
    }

    public void update(SubjectTopic topic) {
        execute(connection -> update(connection, topic));
    }

    public void update(Connection connection, SubjectTopic topic) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE subject_topics SET subject_id = ?, parent_id = ?, name = ?, notes = ?, position = ?, " +
                        "progress = ?, kind = ?, description = ?, objectives = ?, status = ?, priority = ?, " +
                        "estimated_minutes = ?, completed_at = ?, updated_at = ? WHERE id = ?")) {
            write(ps, topic, LocalDateTime.now().toString(), false);
            ps.setInt(15, topic.getId());
            ps.executeUpdate();
        }
        replaceTags(connection, topic.getId(), topic.getTagIds());
    }

    public void delete(int id) {
        execute(connection -> delete(connection, id));
    }

    public void delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM subject_topics WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public void savePosition(int id, int position) {
        execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE subject_topics SET position = ?, updated_at = ? WHERE id = ?")) {
                ps.setInt(1, position);
                ps.setString(2, LocalDateTime.now().toString());
                ps.setInt(3, id);
                ps.executeUpdate();
            }
        });
    }

    public int countBySubject(Connection connection, int subjectId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM subject_topics WHERE subject_id = ?")) {
            ps.setInt(1, subjectId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public int countCompletedBySubject(Connection connection, int subjectId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM subject_topics WHERE subject_id = ? AND status = 'COMPLETED'")) {
            ps.setInt(1, subjectId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public int countByStatus(Connection connection, int subjectId, String status) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM subject_topics WHERE subject_id = ? AND status = ?")) {
            ps.setInt(1, subjectId);
            ps.setString(2, status);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private void write(PreparedStatement ps, SubjectTopic topic, String now, boolean insert) throws SQLException {
        ps.setInt(1, topic.getSubjectId());
        setNullableInt(ps, 2, topic.getParentId());
        ps.setString(3, topic.getName());
        ps.setString(4, topic.getNotes());
        ps.setInt(5, topic.getPosition());
        ps.setInt(6, topic.getProgress());
        ps.setString(7, topic.getKind().name());
        ps.setString(8, topic.getDescription());
        ps.setString(9, topic.getObjectives());
        ps.setString(10, topic.getStatus().name());
        ps.setString(11, topic.getPriority().name());
        setNullableInt(ps, 12, topic.getEstimatedMinutes());
        ps.setString(13, DateUtils.toStorage(topic.getCompletedAt()));
        if (insert) {
            ps.setString(14, now);
            ps.setString(15, now);
        } else {
            ps.setString(14, now);
        }
    }

    private void replaceTags(Connection connection, int topicId, List<Integer> tagIds) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM subject_topic_tags WHERE topic_id = ?")) {
            ps.setInt(1, topicId);
            ps.executeUpdate();
        }
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO subject_topic_tags(topic_id, tag_id) VALUES (?, ?)")) {
            for (Integer tagId : tagIds) {
                if (tagId == null) {
                    continue;
                }
                ps.setInt(1, topicId);
                ps.setInt(2, tagId.intValue());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void hydrateTags(Connection connection, List<SubjectTopic> topics) throws SQLException {
        for (SubjectTopic topic : topics) {
            topic.getTagIds().clear();
            topic.getTags().clear();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT t.id, t.name, t.color FROM tags t JOIN subject_topic_tags stt ON stt.tag_id = t.id " +
                            "WHERE stt.topic_id = ? ORDER BY t.name")) {
                ps.setInt(1, topic.getId());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Tag tag = new Tag();
                        tag.setId(rs.getInt("id"));
                        tag.setName(nullableString(rs, "name"));
                        tag.setColor(nullableString(rs, "color"));
                        topic.getTags().add(tag);
                        topic.getTagIds().add(Integer.valueOf(tag.getId()));
                    }
                }
            }
        }
    }

    private SubjectTopic map(ResultSet rs) throws SQLException {
        SubjectTopic topic = new SubjectTopic();
        topic.setId(rs.getInt("id"));
        topic.setSubjectId(rs.getInt("subject_id"));
        topic.setParentId(nullableInt(rs, "parent_id"));
        topic.setName(nullableString(rs, "name"));
        topic.setNotes(nullableString(rs, "notes"));
        topic.setPosition(rs.getInt("position"));
        topic.setProgress(rs.getInt("progress"));
        topic.setKind(parseKind(rs.getString("kind")));
        topic.setDescription(nullableString(rs, "description"));
        topic.setObjectives(nullableString(rs, "objectives"));
        topic.setStatus(parseStatus(rs.getString("status")));
        topic.setPriority(parsePriority(rs.getString("priority")));
        topic.setEstimatedMinutes(nullableInt(rs, "estimated_minutes"));
        topic.setCompletedAt(DateUtils.parseDateTime(rs.getString("completed_at")));
        topic.setChildCount(rs.getInt("child_count"));
        topic.setCreatedAt(DateUtils.parseDateTime(rs.getString("created_at")));
        topic.setUpdatedAt(DateUtils.parseDateTime(rs.getString("updated_at")));
        return topic;
    }

    private static TopicKind parseKind(String value) {
        try { return TopicKind.valueOf(value == null ? "TOPIC" : value); }
        catch (IllegalArgumentException e) { return TopicKind.TOPIC; }
    }

    private static TopicStatus parseStatus(String value) {
        try { return TopicStatus.valueOf(value == null ? "NOT_STARTED" : value); }
        catch (IllegalArgumentException e) { return TopicStatus.NOT_STARTED; }
    }

    private static Priority parsePriority(String value) {
        try { return Priority.valueOf(value == null ? "MEDIUM" : value); }
        catch (IllegalArgumentException e) { return Priority.MEDIUM; }
    }

    private static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : Integer.valueOf(value);
    }

    private static void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, java.sql.Types.INTEGER);
        } else {
            ps.setInt(index, value.intValue());
        }
    }
}
