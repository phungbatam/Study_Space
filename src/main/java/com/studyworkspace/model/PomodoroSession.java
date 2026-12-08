package com.studyworkspace.model;

import java.time.LocalDateTime;

public class PomodoroSession {
    private int id;
    private Integer subjectId;
    private Integer topicId;
    private Integer taskId;
    private PomodoroMode mode = PomodoroMode.FOCUS;
    private LocalDateTime start;
    private LocalDateTime end;
    private int durationMinutes;
    private boolean completed;
    private String notes = "";
    private LocalDateTime createdAt;
    private String subjectName = "";
    private String topicName = "";
    private String taskTitle = "";

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public Integer getTopicId() { return topicId; }
    public void setTopicId(Integer topicId) { this.topicId = topicId; }
    public Integer getTaskId() { return taskId; }
    public void setTaskId(Integer taskId) { this.taskId = taskId; }
    public PomodoroMode getMode() { return mode; }
    public void setMode(PomodoroMode mode) { this.mode = mode == null ? PomodoroMode.FOCUS : mode; }
    public LocalDateTime getStart() { return start; }
    public void setStart(LocalDateTime start) { this.start = start; }
    public LocalDateTime getEnd() { return end; }
    public void setEnd(LocalDateTime end) { this.end = end; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = Math.max(0, durationMinutes); }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName == null ? "" : subjectName; }
    public String getTopicName() { return topicName; }
    public void setTopicName(String topicName) { this.topicName = topicName == null ? "" : topicName; }
    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle == null ? "" : taskTitle; }
}
