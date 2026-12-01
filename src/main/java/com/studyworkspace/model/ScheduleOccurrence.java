package com.studyworkspace.model;

import java.time.LocalDateTime;

public class ScheduleOccurrence {
    private final Schedule schedule;
    private final LocalDateTime start;
    private final LocalDateTime end;
    private ScheduleStatus status;
    private String notes = "";

    public ScheduleOccurrence(Schedule schedule, LocalDateTime start, LocalDateTime end) {
        this.schedule = schedule;
        this.start = start;
        this.end = end;
        this.status = ScheduleStatus.resolve(start, end);
    }

    public Schedule getSchedule() { return schedule; }
    public LocalDateTime getStart() { return start; }
    public LocalDateTime getEnd() { return end; }
    public ScheduleStatus getStatus() { return status; }
    public void setStatus(ScheduleStatus status) { this.status = status == null ? ScheduleStatus.UPCOMING : status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
    public String getTitle() { return schedule.getTitle(); }
    public String getColor() { return schedule.getColor(); }
    public int getId() { return schedule.getId(); }
    public String getSubjectName() { return schedule.getSubjectName(); }
}
