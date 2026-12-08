package com.studyworkspace.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.TopicStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.SubjectRepository;
import com.studyworkspace.repository.SubjectTopicRepository;

public class SubjectService {
    private final SubjectRepository repository;
    private final SubjectTopicRepository topicRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public SubjectService(SubjectRepository repository, ActivityRepository activityRepository, AppEventBus eventBus) {
        this(repository, new SubjectTopicRepository(), activityRepository, eventBus);
    }

    public SubjectService(SubjectRepository repository, SubjectTopicRepository topicRepository,
                          ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.topicRepository = topicRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public List<Subject> findAll() {
        return repository.findAll();
    }

    public Subject findById(int id) {
        return repository.findById(id).orElseThrow(() -> new ValidationException("Subject not found."));
    }

    public Subject save(Subject subject) {
        if (subject.getName().isEmpty()) {
            throw new ValidationException("Subject name is required.");
        }
        if (subject.getId() == 0) {
            int id = repository.insert(subject);
            subject.setId(id);
            activityRepository.log("subject", id, "created", "Created subject " + subject.getName());
        } else {
            repository.update(subject);
            activityRepository.log("subject", subject.getId(), "updated", "Updated subject " + subject.getName());
        }
        eventBus.publish(DataEvents.SUBJECTS);
        return subject;
    }

    public void delete(int id) {
        repository.delete(id);
        activityRepository.log("subject", id, "deleted", "Deleted subject #" + id);
        eventBus.publish(DataEvents.SUBJECTS);
        eventBus.publish(DataEvents.TASKS);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public void merge(int sourceId, int targetId) {
        if (sourceId == targetId) {
            throw new ValidationException("Source and target subjects must be different.");
        }
        DatabaseManager.get().inTransaction(connection -> {
            Subject source = repository.findById(connection, sourceId)
                    .orElseThrow(() -> new ValidationException("Source subject not found."));
            Subject target = repository.findById(connection, targetId)
                    .orElseThrow(() -> new ValidationException("Target subject not found."));
            // move topics to target first so merge()'s subject_topics reassignment is harmless
            try (java.sql.PreparedStatement ps = connection.prepareStatement(
                    "UPDATE subject_topics SET subject_id = ? WHERE subject_id = ?")) {
                ps.setInt(1, targetId);
                ps.setInt(2, sourceId);
                ps.executeUpdate();
            }
            // clear topic links on rows that will be moved to target (topics now belong to target)
            clearTopicLinks(connection, "tasks", sourceId);
            clearTopicLinks(connection, "study_sessions", sourceId);
            clearTopicLinks(connection, "goals", sourceId);
            clearTopicLinks(connection, "documents", sourceId);
            repository.merge(connection, sourceId, targetId);
            activityRepository.log(connection, "subject", targetId, "merged",
                    "Merged subject " + source.getName() + " into " + target.getName());
        });
        eventBus.publish(DataEvents.SUBJECTS);
        eventBus.publish(DataEvents.TASKS);
        eventBus.publish(DataEvents.SCHEDULES);
        eventBus.publish(DataEvents.GOALS);
        eventBus.publish(DataEvents.DOCUMENTS);
        eventBus.publish(DataEvents.POMODORO);
        eventBus.publish(DataEvents.ACTIVITY);
    }

    private void clearTopicLinks(java.sql.Connection connection, String table, int sourceSubjectId) throws java.sql.SQLException {
        try (java.sql.PreparedStatement ps = connection.prepareStatement(
                "UPDATE " + table + " SET topic_id = NULL WHERE subject_id = ?")) {
            ps.setInt(1, sourceSubjectId);
            ps.executeUpdate();
        }
    }

    public int usageCount(int id) {
        return repository.usageCount(id);
    }

    public List<SubjectTopic> topics(int subjectId) {
        return topicRepository.findBySubject(subjectId);
    }

    public SubjectTopic findTopic(int id) {
        return topicRepository.findById(id).orElseThrow(() -> new ValidationException("Topic not found."));
    }

    public SubjectTopic saveTopic(SubjectTopic topic) {
        if (topic.getName().isEmpty()) {
            throw new ValidationException("Topic name is required.");
        }
        repository.findById(topic.getSubjectId())
                .orElseThrow(() -> new ValidationException("Subject not found."));
        if (topic.getParentId() != null) {
            if (topic.getId() != 0 && topic.getParentId().intValue() == topic.getId()) {
                throw new ValidationException("A topic cannot be its own parent.");
            }
            SubjectTopic parent = topicRepository.findById(topic.getParentId().intValue())
                    .orElseThrow(() -> new ValidationException("Parent topic not found."));
            if (parent.getSubjectId() != topic.getSubjectId()) {
                throw new ValidationException("Parent topic belongs to a different subject.");
            }
            ensureNoTopicCycle(topic.getId(), topic.getParentId());
        }
        applyStatusRules(topic);
        if (topic.getId() == 0) {
            if (topic.getPosition() == 0) {
                topic.setPosition(nextPosition(topic.getSubjectId(), topic.getParentId()));
            }
            int id = topicRepository.insert(topic);
            topic.setId(id);
            activityRepository.log("topic", id, "created", "Created topic " + topic.getName());
        } else {
            topicRepository.update(topic);
            activityRepository.log("topic", topic.getId(), "updated", "Updated topic " + topic.getName());
        }
        recalculateSubjectProgress(topic.getSubjectId());
        eventBus.publish(DataEvents.SUBJECTS);
        return topic;
    }

    private void ensureNoTopicCycle(int topicId, Integer parentId) {
        if (topicId == 0 || parentId == null) {
            return;
        }
        Integer cursor = parentId;
        int guard = 0;
        while (cursor != null && guard++ < 500) {
            if (cursor.intValue() == topicId) {
                throw new ValidationException("Topic hierarchy cannot form a cycle.");
            }
            SubjectTopic p = topicRepository.findById(cursor.intValue()).orElse(null);
            cursor = p == null ? null : p.getParentId();
        }
    }

    private int nextPosition(int subjectId, Integer parentId) {
        int next = 0;
        for (SubjectTopic sibling : topicRepository.findBySubject(subjectId)) {
            boolean sameParent = parentId == null ? sibling.getParentId() == null : parentId.equals(sibling.getParentId());
            if (sameParent) {
                next = Math.max(next, sibling.getPosition() + 1);
            }
        }
        return next;
    }

    private void applyStatusRules(SubjectTopic topic) {
        if (topic.getStatus() == TopicStatus.COMPLETED) {
            topic.setProgress(100);
            if (topic.getCompletedAt() == null) {
                topic.setCompletedAt(LocalDateTime.now());
            }
        } else {
            topic.setCompletedAt(null);
            if (topic.getStatus() == TopicStatus.NOT_STARTED && topic.getProgress() > 0 && topic.getProgress() < 100) {
                topic.setStatus(TopicStatus.IN_PROGRESS);
            }
            if (topic.getStatus() == TopicStatus.IN_PROGRESS && topic.getProgress() == 100) {
                topic.setStatus(TopicStatus.COMPLETED);
                topic.setCompletedAt(LocalDateTime.now());
            }
        }
    }

    public void deleteTopic(int id) {
        SubjectTopic topic = topicRepository.findById(id).orElse(null);
        topicRepository.delete(id);
        activityRepository.log("topic", id, "deleted", "Deleted topic #" + id);
        if (topic != null) {
            recalculateSubjectProgress(topic.getSubjectId());
        }
        eventBus.publish(DataEvents.SUBJECTS);
    }

    public void reorderTopics(List<Integer> orderedIds) {
        if (orderedIds == null) {
            return;
        }
        for (int i = 0; i < orderedIds.size(); i++) {
            Integer topicId = orderedIds.get(i);
            if (topicId != null) {
                topicRepository.savePosition(topicId.intValue(), i);
            }
        }
        eventBus.publish(DataEvents.SUBJECTS);
    }

    public SubjectTopicProgress subjectProgress(int subjectId) {
        List<SubjectTopic> all = topicRepository.findBySubject(subjectId);
        return computeProgress(subjectId, all);
    }

    public void recalculateSubjectProgress(int subjectId) {
        // recompute parent progress from children bottom-up
        List<SubjectTopic> all = topicRepository.findBySubject(subjectId);
        Map<Integer, List<SubjectTopic>> children = new HashMap<Integer, List<SubjectTopic>>();
        for (SubjectTopic t : all) {
            Integer key = t.getParentId();
            List<SubjectTopic> list = children.get(key);
            if (list == null) { list = new ArrayList<SubjectTopic>(); children.put(key, list); }
            list.add(t);
        }
        // compute depths by walking from roots
        boolean changed = true;
        int guard = 0;
        while (changed && guard++ < 10) {
            changed = false;
            for (int i = all.size() - 1; i >= 0; i--) {
                SubjectTopic t = all.get(i);
                List<SubjectTopic> kids = children.get(Integer.valueOf(t.getId()));
                if (kids == null || kids.isEmpty()) continue;
                int sum = 0;
                boolean allDone = true;
                boolean anyStarted = false;
                for (SubjectTopic k : kids) {
                    sum += k.getProgress();
                    if (k.getStatus() != TopicStatus.COMPLETED) allDone = false;
                    if (k.getStatus() != TopicStatus.NOT_STARTED || k.getProgress() > 0) anyStarted = true;
                }
                int avg = Math.round((float) sum / (float) kids.size());
                TopicStatus newStatus = allDone ? TopicStatus.COMPLETED : (anyStarted || avg > 0 ? TopicStatus.IN_PROGRESS : TopicStatus.NOT_STARTED);
                if (t.getProgress() != avg || t.getStatus() != newStatus) {
                    t.setProgress(avg);
                    t.setStatus(newStatus);
                    if (newStatus == TopicStatus.COMPLETED) {
                        if (t.getCompletedAt() == null) t.setCompletedAt(LocalDateTime.now());
                    } else {
                        t.setCompletedAt(null);
                    }
                    topicRepository.update(t);
                    changed = true;
                }
            }
        }
    }

    private SubjectTopicProgress computeProgress(int subjectId, List<SubjectTopic> all) {
        int total = all.size();
        int completed = 0;
        int inProgress = 0;
        int notStarted = 0;
        int estimated = 0;
        for (SubjectTopic t : all) {
            if (t.getStatus() == TopicStatus.COMPLETED) completed++;
            else if (t.getStatus() == TopicStatus.IN_PROGRESS) inProgress++;
            else notStarted++;
            if (t.getEstimatedMinutes() != null) estimated += t.getEstimatedMinutes().intValue();
        }
        int percent = total == 0 ? 0 : (int) Math.round(completed * 100.0 / total);
        return new SubjectTopicProgress(subjectId, total, completed, inProgress, notStarted, percent, estimated);
    }

    public static final class SubjectTopicProgress {
        private final int subjectId;
        private final int total;
        private final int completed;
        private final int inProgress;
        private final int notStarted;
        private final int percent;
        private final int estimatedMinutes;

        public SubjectTopicProgress(int subjectId, int total, int completed, int inProgress,
                                    int notStarted, int percent, int estimatedMinutes) {
            this.subjectId = subjectId;
            this.total = total;
            this.completed = completed;
            this.inProgress = inProgress;
            this.notStarted = notStarted;
            this.percent = percent;
            this.estimatedMinutes = estimatedMinutes;
        }

        public int getSubjectId() { return subjectId; }
        public int getTotal() { return total; }
        public int getCompleted() { return completed; }
        public int getInProgress() { return inProgress; }
        public int getNotStarted() { return notStarted; }
        public int getPercent() { return percent; }
        public int getEstimatedMinutes() { return estimatedMinutes; }
    }
}
