package com.studyworkspace.model;

import java.time.LocalDate;

public class StudyTimePoint {
    private LocalDate date;
    private long minutes;
    private int sessions;

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public long getMinutes() { return minutes; }
    public void setMinutes(long minutes) { this.minutes = Math.max(0, minutes); }
    public int getSessions() { return sessions; }
    public void setSessions(int sessions) { this.sessions = Math.max(0, sessions); }
}
