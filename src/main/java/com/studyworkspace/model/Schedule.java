package com.studyworkspace.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Schedule {
    private int id;
    private Integer subjectId;
    private String title = "";
    private String description = "";
    private String notes = "";
    private LocalDateTime start;
    private LocalDateTime end;
    private String color = "#6366F1";
    private Priority priority = Priority.MEDIUM;
    private ScheduleStatus status = ScheduleStatus.UPCOMING;
    private RecurrenceType recurrence = RecurrenceType.NONE;
    private int interval = 1;
    private String customDays = "";
    private LocalDate recurrenceEnd;
    private String createdAt;
    private String updatedAt;
    private String subjectName = "";

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title == null ? "" : title.trim(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = value(description); }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = value(notes); }
    public LocalDateTime getStart() { return start; }
    public void setStart(LocalDateTime start) { this.start = start; }
    public LocalDateTime getEnd() { return end; }
    public void setEnd(LocalDateTime end) { this.end = end; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color == null || color.isEmpty() ? "#6366F1" : color; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority == null ? Priority.MEDIUM : priority; }
    public ScheduleStatus getStatus() { return status; }
    public void setStatus(ScheduleStatus status) { this.status = status == null ? ScheduleStatus.UPCOMING : status; }
    public RecurrenceType getRecurrence() { return recurrence; }
    public void setRecurrence(RecurrenceType recurrence) { this.recurrence = recurrence == null ? RecurrenceType.NONE : recurrence; }
    public int getInterval() { return Math.max(1, interval); }
    public void setInterval(int interval) { this.interval = Math.max(1, interval); }
    public String getCustomDays() { return customDays; }
    public void setCustomDays(String customDays) { this.customDays = customDays == null ? "" : customDays; }
    public java.time.LocalDate getRecurrenceEnd() { return recurrenceEnd; }
    public void setRecurrenceEnd(java.time.LocalDate recurrenceEnd) { this.recurrenceEnd = recurrenceEnd; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = value(subjectName); }

    private static String value(String text) { return text == null ? "" : text; }
}
