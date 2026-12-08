package com.studyworkspace.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Task {
    private int id;
    private Integer subjectId;
    private String subjectName = "";
    private Integer topicId;
    private String topicName = "";
    private String title = "";
    private String description = "";
    private String notes = "";
    private LocalDateTime createdAt;
    private LocalDateTime dueAt;
    private Priority priority = Priority.MEDIUM;
    private TaskStatus status = TaskStatus.NOT_STARTED;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
    private final List<Tag> tags = new ArrayList<Tag>();
    private final List<Integer> tagIds = new ArrayList<Integer>();
    private Integer remindBeforeMinutes;
    private RecurrenceType recurrence = RecurrenceType.NONE;
    private int interval = 1;
    private String customDays = "";
    private LocalDate recurrenceEnd;
    private LocalDate planDate;
    private LocalDateTime startAt;
    private Integer reminderLeadMinutes;
    private ReminderReference reminderReference = ReminderReference.DEADLINE;
    private Integer estimatedMinutes;
    private Integer actualMinutes;
    private int sortOrder;
    private Integer parentTaskId;
    private int childCount;
    private final List<Integer> dependencyIds = new ArrayList<Integer>();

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
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title == null ? "" : title.trim(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = value(description); }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = value(notes); }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getDueAt() { return dueAt; }
    public void setDueAt(LocalDateTime dueAt) { this.dueAt = dueAt; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority == null ? Priority.MEDIUM : priority; }
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status == null ? TaskStatus.NOT_STARTED : status; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<Tag> getTags() { return tags; }
    public List<Integer> getTagIds() { return tagIds; }
    public Integer getRemindBeforeMinutes() { return remindBeforeMinutes; }
    public void setRemindBeforeMinutes(Integer remindBeforeMinutes) { this.remindBeforeMinutes = remindBeforeMinutes; }
    public RecurrenceType getRecurrence() { return recurrence == null ? RecurrenceType.NONE : recurrence; }
    public void setRecurrence(RecurrenceType recurrence) {
        this.recurrence = recurrence == null ? RecurrenceType.NONE : recurrence;
    }
    public int getInterval() { return Math.max(1, interval); }
    public void setInterval(int interval) { this.interval = Math.max(1, interval); }
    public String getCustomDays() { return customDays == null ? "" : customDays; }
    public void setCustomDays(String customDays) { this.customDays = customDays == null ? "" : customDays.trim(); }
    public LocalDate getRecurrenceEnd() { return recurrenceEnd; }
    public void setRecurrenceEnd(LocalDate recurrenceEnd) { this.recurrenceEnd = recurrenceEnd; }
    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public Integer getReminderLeadMinutes() { return reminderLeadMinutes; }
    public void setReminderLeadMinutes(Integer reminderLeadMinutes) { this.reminderLeadMinutes = reminderLeadMinutes; }
    public ReminderReference getReminderReference() {
        return reminderReference == null ? ReminderReference.DEADLINE : reminderReference;
    }
    public void setReminderReference(ReminderReference reminderReference) {
        this.reminderReference = reminderReference == null ? ReminderReference.DEADLINE : reminderReference;
    }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) {
        this.estimatedMinutes = estimatedMinutes == null ? null : Integer.valueOf(Math.max(0, estimatedMinutes.intValue()));
    }
    public Integer getActualMinutes() { return actualMinutes; }
    public void setActualMinutes(Integer actualMinutes) {
        this.actualMinutes = actualMinutes == null ? null : Integer.valueOf(Math.max(0, actualMinutes.intValue()));
    }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public Integer getParentTaskId() { return parentTaskId; }
    public void setParentTaskId(Integer parentTaskId) { this.parentTaskId = parentTaskId; }
    public int getChildCount() { return childCount; }
    public void setChildCount(int childCount) { this.childCount = Math.max(0, childCount); }
    public List<Integer> getDependencyIds() { return dependencyIds; }
    public boolean isSubtask() { return parentTaskId != null; }
    public boolean isOpen() { return getStatus().isOpen(); }

    private static String value(String text) { return text == null ? "" : text; }
}
