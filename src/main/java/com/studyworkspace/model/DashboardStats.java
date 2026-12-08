package com.studyworkspace.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DashboardStats {
    private long studyMinutesToday;
    private long studyMinutesWeek;
    private long studyMinutesMonth;
    private int sessionsToday;
    private int tasksCompletedToday;
    private int tasksOpenToday;
    private int tasksPending;
    private int tasksOverdue;
    private int tasksCompletedWeek;
    private int completionRate;
    private int goalsActive;
    private int goalsCompleted;
    private int goalCompletionRate;
    private int studyStreakDays;
    private int consistencyPercent;
    private int productivityScore;
    private List<DailyStudyPoint> weeklyStudy = new ArrayList<DailyStudyPoint>();
    private List<Task> overdueTasks = new ArrayList<Task>();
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
    public long getStudyMinutesMonth() { return studyMinutesMonth; }
    public void setStudyMinutesMonth(long studyMinutesMonth) { this.studyMinutesMonth = studyMinutesMonth; }
    public int getSessionsToday() { return sessionsToday; }
    public void setSessionsToday(int sessionsToday) { this.sessionsToday = sessionsToday; }
    public int getTasksCompletedToday() { return tasksCompletedToday; }
    public void setTasksCompletedToday(int tasksCompletedToday) { this.tasksCompletedToday = tasksCompletedToday; }
    public int getTasksOpenToday() { return tasksOpenToday; }
    public void setTasksOpenToday(int tasksOpenToday) { this.tasksOpenToday = tasksOpenToday; }
    public int getTasksPending() { return tasksPending; }
    public void setTasksPending(int tasksPending) { this.tasksPending = tasksPending; }
    public int getTasksOverdue() { return tasksOverdue; }
    public void setTasksOverdue(int tasksOverdue) { this.tasksOverdue = tasksOverdue; }
    public int getTasksCompletedWeek() { return tasksCompletedWeek; }
    public void setTasksCompletedWeek(int tasksCompletedWeek) { this.tasksCompletedWeek = tasksCompletedWeek; }
    public int getCompletionRate() { return completionRate; }
    public void setCompletionRate(int completionRate) { this.completionRate = completionRate; }
    public int getGoalsActive() { return goalsActive; }
    public void setGoalsActive(int goalsActive) { this.goalsActive = goalsActive; }
    public int getGoalsCompleted() { return goalsCompleted; }
    public void setGoalsCompleted(int goalsCompleted) { this.goalsCompleted = goalsCompleted; }
    public int getGoalCompletionRate() { return goalCompletionRate; }
    public void setGoalCompletionRate(int goalCompletionRate) { this.goalCompletionRate = goalCompletionRate; }
    public int getStudyStreakDays() { return studyStreakDays; }
    public void setStudyStreakDays(int studyStreakDays) { this.studyStreakDays = studyStreakDays; }
    public int getConsistencyPercent() { return consistencyPercent; }
    public void setConsistencyPercent(int consistencyPercent) { this.consistencyPercent = consistencyPercent; }
    public int getProductivityScore() { return productivityScore; }
    public void setProductivityScore(int productivityScore) { this.productivityScore = productivityScore; }
    public List<DailyStudyPoint> getWeeklyStudy() { return weeklyStudy; }
    public void setWeeklyStudy(List<DailyStudyPoint> weeklyStudy) { this.weeklyStudy = weeklyStudy; }
    public List<Task> getOverdueTasks() { return overdueTasks; }
    public void setOverdueTasks(List<Task> overdueTasks) { this.overdueTasks = overdueTasks; }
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
