package com.studyworkspace.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DailyPlan {
    private LocalDate date;
    private LocalDateTime generatedAt;
    private List<ScheduleOccurrence> schedules = new ArrayList<ScheduleOccurrence>();
    private List<Task> plannedTasks = new ArrayList<Task>();
    private List<Task> dueTasks = new ArrayList<Task>();
    private List<Task> overdueTasks = new ArrayList<Task>();
    private List<Task> completedTasks = new ArrayList<Task>();
    private List<Task> unscheduledTasks = new ArrayList<Task>();

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime generatedAt) { this.generatedAt = generatedAt; }

    public List<ScheduleOccurrence> getSchedules() { return schedules; }
    public void setSchedules(List<ScheduleOccurrence> schedules) {
        this.schedules = schedules == null ? new ArrayList<ScheduleOccurrence>() : schedules;
    }

    public List<Task> getPlannedTasks() { return plannedTasks; }
    public void setPlannedTasks(List<Task> plannedTasks) {
        this.plannedTasks = plannedTasks == null ? new ArrayList<Task>() : plannedTasks;
    }

    public List<Task> getDueTasks() { return dueTasks; }
    public void setDueTasks(List<Task> dueTasks) {
        this.dueTasks = dueTasks == null ? new ArrayList<Task>() : dueTasks;
    }

    public List<Task> getOverdueTasks() { return overdueTasks; }
    public void setOverdueTasks(List<Task> overdueTasks) {
        this.overdueTasks = overdueTasks == null ? new ArrayList<Task>() : overdueTasks;
    }

    public List<Task> getCompletedTasks() { return completedTasks; }
    public void setCompletedTasks(List<Task> completedTasks) {
        this.completedTasks = completedTasks == null ? new ArrayList<Task>() : completedTasks;
    }

    public List<Task> getUnscheduledTasks() { return unscheduledTasks; }
    public void setUnscheduledTasks(List<Task> unscheduledTasks) {
        this.unscheduledTasks = unscheduledTasks == null ? new ArrayList<Task>() : unscheduledTasks;
    }

    public List<Task> allTasks() {
        Map<Integer, Task> unique = new LinkedHashMap<Integer, Task>();
        add(unique, plannedTasks);
        add(unique, dueTasks);
        add(unique, overdueTasks);
        add(unique, completedTasks);
        add(unique, unscheduledTasks);
        return new ArrayList<Task>(unique.values());
    }

    private static void add(Map<Integer, Task> unique, List<Task> tasks) {
        for (Task task : tasks) {
            if (!unique.containsKey(Integer.valueOf(task.getId()))) {
                unique.put(Integer.valueOf(task.getId()), task);
            }
        }
    }
}
