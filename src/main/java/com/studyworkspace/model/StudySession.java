package com.studyworkspace.model;

import java.time.LocalDateTime;

public class StudySession {
    private int id;
    private Integer subjectId;
    private String subjectName = "";
    private Integer topicId;
    private String topicName = "";
    private Integer scheduleId;
    private LocalDateTime occurrenceStart;
    private LocalDateTime start;
    private LocalDateTime end;
    private int durationMinutes;
    private Integer plannedDurationMinutes;
    private String notes = "";
    private String goal = "";
    private Integer rating;
    private String mood = "";
    private LocalDateTime createdAt;
    private boolean reflectionPresent;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Integer getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Integer subjectId) {
        this.subjectId = subjectId;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName == null ? "" : subjectName;
    }

    public Integer getTopicId() { return topicId; }
    public void setTopicId(Integer topicId) { this.topicId = topicId; }
    public String getTopicName() { return topicName; }
    public void setTopicName(String topicName) { this.topicName = topicName == null ? "" : topicName; }

    public Integer getScheduleId() {
        return scheduleId;
    }

    public void setScheduleId(Integer scheduleId) {
        this.scheduleId = scheduleId;
    }

    public LocalDateTime getOccurrenceStart() {
        return occurrenceStart;
    }

    public void setOccurrenceStart(LocalDateTime occurrenceStart) {
        this.occurrenceStart = occurrenceStart;
    }

    public LocalDateTime getStart() {
        return start;
    }

    public void setStart(LocalDateTime start) {
        this.start = start;
    }

    public LocalDateTime getEnd() {
        return end;
    }

    public void setEnd(LocalDateTime end) {
        this.end = end;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = Math.max(0, durationMinutes);
    }

    public Integer getPlannedDurationMinutes() {
        return plannedDurationMinutes;
    }

    public void setPlannedDurationMinutes(Integer plannedDurationMinutes) {
        this.plannedDurationMinutes = plannedDurationMinutes == null ? null : Integer.valueOf(Math.max(0, plannedDurationMinutes.intValue()));
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes == null ? "" : notes;
    }

    public String getGoal() {
        return goal;
    }

    public void setGoal(String goal) {
        this.goal = goal == null ? "" : goal;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating == null ? null : Integer.valueOf(Math.max(1, Math.min(5, rating.intValue())));
    }

    public String getMood() {
        return mood;
    }

    public void setMood(String mood) {
        this.mood = mood == null ? "" : mood;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isReflectionPresent() { return reflectionPresent; }
    public void setReflectionPresent(boolean reflectionPresent) { this.reflectionPresent = reflectionPresent; }
}
