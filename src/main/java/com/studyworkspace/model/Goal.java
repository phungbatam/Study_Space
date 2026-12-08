package com.studyworkspace.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Goal {
    private int id;
    private Integer subjectId;
    private String subjectName = "";
    private Integer topicId;
    private String topicName = "";
    private String name = "";
    private String description = "";
    private LocalDate startDate;
    private LocalDate dueDate;
    private int progress;
    private GoalStatus status = GoalStatus.ACTIVE;
    private String notes = "";
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final List<Integer> taskIds = new ArrayList<Integer>();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName == null ? "" : subjectName; }
    public Integer getTopicId() { return topicId; }
    public void setTopicId(Integer topicId) { this.topicId = topicId; }
    public String getTopicName() { return topicName; }
    public void setTopicName(String topicName) { this.topicName = topicName == null ? "" : topicName; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = value(description); }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public int getProgress() { return Math.max(0, Math.min(100, progress)); }
    public void setProgress(int progress) { this.progress = Math.max(0, Math.min(100, progress)); }
    public GoalStatus getStatus() { return status; }
    public void setStatus(GoalStatus status) { this.status = status == null ? GoalStatus.ACTIVE : status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = value(notes); }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<Integer> getTaskIds() { return taskIds; }

    private static String value(String text) { return text == null ? "" : text; }
}
