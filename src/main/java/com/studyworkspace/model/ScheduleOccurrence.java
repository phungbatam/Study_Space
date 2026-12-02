package com.studyworkspace.model;

import java.time.LocalDateTime;

public class ScheduleOccurrence {
    private final Schedule schedule;
    private final LocalDateTime originalStart;
    private final LocalDateTime start;
    private final LocalDateTime end;
    private ScheduleStatus status;
    private String notes = "";
    private String title;
    private String description;
    private Integer subjectId;
    private String subjectName;
    private String room;
    private String teacher;
    private String color;

    public ScheduleOccurrence(Schedule schedule, LocalDateTime start, LocalDateTime end) {
        this(schedule, start, start, end);
    }

    public ScheduleOccurrence(Schedule schedule, LocalDateTime originalStart, LocalDateTime start, LocalDateTime end) {
        this.schedule = schedule;
        this.originalStart = originalStart;
        this.start = start;
        this.end = end;
        this.status = ScheduleStatus.resolve(start, end);
        this.title = schedule.getTitle();
        this.description = schedule.getDescription();
        this.subjectId = schedule.getSubjectId();
        this.subjectName = schedule.getSubjectName();
        this.room = schedule.getRoom();
        this.teacher = schedule.getTeacher();
        this.color = schedule.getColor();
    }

    public Schedule getSchedule() { return schedule; }
    public LocalDateTime getOriginalStart() { return originalStart; }
    public LocalDateTime getStart() { return start; }
    public LocalDateTime getEnd() { return end; }
    public ScheduleStatus getStatus() { return status; }
    public void setStatus(ScheduleStatus status) { this.status = status == null ? ScheduleStatus.UPCOMING : status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
    public String getTitle() { return title == null ? "" : title; }
    public void setTitle(String title) { this.title = title; }
    public String getColor() { return color == null ? "" : color; }
    public void setColor(String color) { this.color = color; }
    public int getId() { return schedule.getId(); }
    public String getSubjectName() { return subjectName == null ? "" : subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public String getRoom() { return room == null ? "" : room; }
    public void setRoom(String room) { this.room = room; }
    public String getTeacher() { return teacher == null ? "" : teacher; }
    public void setTeacher(String teacher) { this.teacher = teacher; }
    public String getDescription() { return description == null ? "" : description; }
    public void setDescription(String description) { this.description = description; }
}
