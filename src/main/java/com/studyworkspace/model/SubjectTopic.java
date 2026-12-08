package com.studyworkspace.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SubjectTopic {
    private int id;
    private int subjectId;
    private Integer parentId;
    private String name = "";
    private String notes = "";
    private int position;
    private int progress;
    private TopicKind kind = TopicKind.TOPIC;
    private String description = "";
    private String objectives = "";
    private TopicStatus status = TopicStatus.NOT_STARTED;
    private Priority priority = Priority.MEDIUM;
    private Integer estimatedMinutes;
    private LocalDateTime completedAt;
    private int childCount;
    private final List<Integer> tagIds = new ArrayList<Integer>();
    private final List<Tag> tags = new ArrayList<Tag>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getSubjectId() { return subjectId; }
    public void setSubjectId(int subjectId) { this.subjectId = subjectId; }
    public Integer getParentId() { return parentId; }
    public void setParentId(Integer parentId) { this.parentId = parentId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = Math.max(0, Math.min(100, progress)); }
    public TopicKind getKind() { return kind; }
    public void setKind(TopicKind kind) { this.kind = kind == null ? TopicKind.TOPIC : kind; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description == null ? "" : description; }
    public String getObjectives() { return objectives; }
    public void setObjectives(String objectives) { this.objectives = objectives == null ? "" : objectives; }
    public TopicStatus getStatus() { return status; }
    public void setStatus(TopicStatus status) { this.status = status == null ? TopicStatus.NOT_STARTED : status; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority == null ? Priority.MEDIUM : priority; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) {
        this.estimatedMinutes = estimatedMinutes == null ? null
                : Integer.valueOf(Math.max(0, estimatedMinutes.intValue()));
    }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public int getChildCount() { return childCount; }
    public void setChildCount(int childCount) { this.childCount = Math.max(0, childCount); }
    public List<Integer> getTagIds() { return tagIds; }
    public List<Tag> getTags() { return tags; }
    public boolean isLeaf() { return childCount == 0; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
