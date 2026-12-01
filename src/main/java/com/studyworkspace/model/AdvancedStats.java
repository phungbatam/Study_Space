package com.studyworkspace.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AdvancedStats {
    private LocalDate from;
    private LocalDate to;
    private int totalStudyMinutes;
    private int totalSessions;
    private int tasksCompleted;
    private int averageDailyMinutes;
    private int streakDays;
    private int bestDayMinutes;
    private final List<DailyStats> days = new ArrayList<DailyStats>();
    private final List<SubjectStats> subjects = new ArrayList<SubjectStats>();
    private final List<TagStat> tags = new ArrayList<TagStat>();

    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { this.from = from; }
    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { this.to = to; }
    public int getTotalStudyMinutes() { return totalStudyMinutes; }
    public void setTotalStudyMinutes(int totalStudyMinutes) { this.totalStudyMinutes = Math.max(0, totalStudyMinutes); }
    public int getTotalSessions() { return totalSessions; }
    public void setTotalSessions(int totalSessions) { this.totalSessions = Math.max(0, totalSessions); }
    public int getTasksCompleted() { return tasksCompleted; }
    public void setTasksCompleted(int tasksCompleted) { this.tasksCompleted = Math.max(0, tasksCompleted); }
    public int getAverageDailyMinutes() { return averageDailyMinutes; }
    public void setAverageDailyMinutes(int averageDailyMinutes) { this.averageDailyMinutes = Math.max(0, averageDailyMinutes); }
    public int getStreakDays() { return streakDays; }
    public void setStreakDays(int streakDays) { this.streakDays = Math.max(0, streakDays); }
    public int getBestDayMinutes() { return bestDayMinutes; }
    public void setBestDayMinutes(int bestDayMinutes) { this.bestDayMinutes = Math.max(0, bestDayMinutes); }
    public List<DailyStats> getDays() { return days; }
    public List<SubjectStats> getSubjects() { return subjects; }
    public List<TagStat> getTags() { return tags; }
}
