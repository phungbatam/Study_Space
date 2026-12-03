package com.studyworkspace.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DashboardStats {
    private long studyMinutesToday;
    private long studyMinutesWeek;
    private int sessionsToday;
    private int tasksCompletedToday;
    private int tasksOpenToday;
    private int completionRate;
    private List<ScheduleOccurrence> todaySchedules = new ArrayList<ScheduleOccurrence>();
    private ScheduleOccurrence nextSchedule;
    private List<Task> todayTasks = new ArrayList<Task>();
    private List<Task> upcomingDeadlines = new ArrayList<Task>();
    private List<Goal> goals = new ArrayList<Goal>();
    private List<ActivityLog> recentUpdates = new ArrayList<ActivityLog>();
    private LocalDateTime generatedAt;

    public long getStudyMinutesToday() { return studyMinutesToday; }
    public void setStudyMinutesToday(long studyMinutesToday) { this.studyMinutesToday = studyMinutesToday; }
    public long getStudyMinutesWeek() { return studyMinutesWeek; }
    public void setStudyMinutesWeek(long studyMinutesWeek) { this.studyMinutesWeek = studyMinutesWeek; }
    public int getSessionsToday() { return sessionsToday; }
    public void setSessionsToday(int sessionsToday) { this.sessionsToday = sessionsToday; }
    public int getTasksCompletedToday() { return tasksCompletedToday; }
    public void setTasksCompletedToday(int tasksCompletedToday) { this.tasksCompletedToday = tasksCompletedToday; }
    public int getTasksOpenToday() { return tasksOpenToday; }
    public void setTasksOpenToday(int tasksOpenToday) { this.tasksOpenToday = tasksOpenToday; }
    public int getCompletionRate() { return completionRate; }
    public void setCompletionRate(int completionRate) { this.completionRate = completionRate; }
    public List<ScheduleOccurrence> getTodaySchedules() { return todaySchedules; }
    public void setTodaySchedules(List<ScheduleOccurrence> todaySchedules) { this.todaySchedules = todaySchedules; }
    public ScheduleOccurrence getNextSchedule() { return nextSchedule; }
    public void setNextSchedule(ScheduleOccurrence nextSchedule) { this.nextSchedule = nextSchedule; }
    public List<Task> getTodayTasks() { return todayTasks; }
    public void setTodayTasks(List<Task> todayTasks) { this.todayTasks = todayTasks; }
    public List<Task> getUpcomingDeadlines() { return upcomingDeadlines; }
    public void setUpcomingDeadlines(List<Task> upcomingDeadlines) { this.upcomingDeadlines = upcomingDeadlines; }
    public List<Goal> getGoals() { return goals; }
    public void setGoals(List<Goal> goals) { this.goals = goals; }
    public List<ActivityLog> getRecentUpdates() { return recentUpdates; }
    public void setRecentUpdates(List<ActivityLog> recentUpdates) { this.recentUpdates = recentUpdates; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime generatedAt) { this.generatedAt = generatedAt; }
}
