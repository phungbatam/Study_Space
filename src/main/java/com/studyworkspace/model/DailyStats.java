package com.studyworkspace.model;

import java.time.LocalDate;

public class DailyStats {
    private LocalDate date;
    private int studyMinutes;
    private int sessions;
    private int tasksCompleted;

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public int getStudyMinutes() { return studyMinutes; }
    public void setStudyMinutes(int studyMinutes) { this.studyMinutes = Math.max(0, studyMinutes); }
    public int getSessions() { return sessions; }
    public void setSessions(int sessions) { this.sessions = Math.max(0, sessions); }
    public int getTasksCompleted() { return tasksCompleted; }
    public void setTasksCompleted(int tasksCompleted) { this.tasksCompleted = Math.max(0, tasksCompleted); }
}
