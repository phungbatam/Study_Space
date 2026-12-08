package com.studyworkspace.model;

import java.time.LocalDate;

public class DailyStudyPoint {
    private LocalDate date;
    private long minutes;
    private int tasksCompleted;

    public DailyStudyPoint() {
    }

    public DailyStudyPoint(LocalDate date, long minutes, int tasksCompleted) {
        this.date = date;
        this.minutes = Math.max(0, minutes);
        this.tasksCompleted = Math.max(0, tasksCompleted);
    }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public long getMinutes() { return minutes; }
    public void setMinutes(long minutes) { this.minutes = Math.max(0, minutes); }
    public int getTasksCompleted() { return tasksCompleted; }
    public void setTasksCompleted(int tasksCompleted) { this.tasksCompleted = Math.max(0, tasksCompleted); }
}
