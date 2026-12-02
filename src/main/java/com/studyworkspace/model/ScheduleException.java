package com.studyworkspace.model;

import java.time.LocalDateTime;

public class ScheduleException {
    private int scheduleId;
    private LocalDateTime occurrenceStart;
    private ScheduleStatus status;
    private String notes = "";
    private boolean deleted;
    private Integer overrideSubjectId;
    private String overrideTitle;
    private String overrideDescription;
    private LocalDateTime overrideStart;
    private LocalDateTime overrideEnd;
    private String overrideRoom;
    private String overrideTeacher;
    private String overrideColor;
    private String overrideNotes;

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
    public Integer getOverrideSubjectId() { return overrideSubjectId; }
    public void setOverrideSubjectId(Integer overrideSubjectId) { this.overrideSubjectId = overrideSubjectId; }
    public String getOverrideTitle() { return overrideTitle; }
    public void setOverrideTitle(String overrideTitle) { this.overrideTitle = overrideTitle; }
    public String getOverrideDescription() { return overrideDescription; }
    public void setOverrideDescription(String overrideDescription) { this.overrideDescription = overrideDescription; }
    public LocalDateTime getOverrideStart() { return overrideStart; }
    public void setOverrideStart(LocalDateTime overrideStart) { this.overrideStart = overrideStart; }
    public LocalDateTime getOverrideEnd() { return overrideEnd; }
    public void setOverrideEnd(LocalDateTime overrideEnd) { this.overrideEnd = overrideEnd; }
    public String getOverrideRoom() { return overrideRoom; }
    public void setOverrideRoom(String overrideRoom) { this.overrideRoom = overrideRoom; }
    public String getOverrideTeacher() { return overrideTeacher; }
    public void setOverrideTeacher(String overrideTeacher) { this.overrideTeacher = overrideTeacher; }
    public String getOverrideColor() { return overrideColor; }
    public void setOverrideColor(String overrideColor) { this.overrideColor = overrideColor; }
    public String getOverrideNotes() { return overrideNotes; }
    public void setOverrideNotes(String overrideNotes) { this.overrideNotes = overrideNotes; }
}
