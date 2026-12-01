package com.studyworkspace.model;

import java.time.LocalDateTime;

public class ScheduleException {
    private int scheduleId;
    private LocalDateTime occurrenceStart;
    private ScheduleStatus status;
    private String notes = "";
    private boolean deleted;

    public int getScheduleId() { return scheduleId; }
    public void setScheduleId(int scheduleId) { this.scheduleId = scheduleId; }
    public LocalDateTime getOccurrenceStart() { return occurrenceStart; }
    public void setOccurrenceStart(LocalDateTime occurrenceStart) { this.occurrenceStart = occurrenceStart; }
    public ScheduleStatus getStatus() { return status; }
    public void setStatus(ScheduleStatus status) { this.status = status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
}
