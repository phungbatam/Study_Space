package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.DashboardStats;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.SubjectStats;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.utils.DateUtils;

public class StatisticsService {
    private final ScheduleService scheduleService;
    private final TaskService taskService;
    private final StudySessionRepository sessionRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public StatisticsService(ScheduleService scheduleService, TaskService taskService,
                             StudySessionRepository sessionRepository, ActivityRepository activityRepository,
                             AppEventBus eventBus) {
        this.scheduleService = scheduleService;
        this.taskService = taskService;
        this.sessionRepository = sessionRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public void deleteActivity(int id) {
        activityRepository.deleteById(id);
        eventBus.publish(DataEvents.ACTIVITY);
    }

    public void clearActivityHistory() {
        activityRepository.clear();
        eventBus.publish(DataEvents.ACTIVITY);
    }

    public DashboardStats dashboard() {
        DashboardStats stats = new DashboardStats();
        LocalDate today = LocalDate.now();
        LocalDateTime start = DateUtils.startOfDay(today);
        LocalDateTime end = DateUtils.endOfDay(today);

        List<ScheduleOccurrence> schedules = scheduleService.occurrencesBetween(start, end);
        stats.setTodaySchedules(schedules);
        stats.setStudyMinutesToday(sessionRepository.minutesBetween(start, end));
        stats.setStudyMinutesWeek(sessionRepository.minutesBetween(
                DateUtils.startOfDay(today.minusDays(6)), DateUtils.endOfDay(today)));
        stats.setSessionsToday(sessionRepository.findBetween(start, end).size());

        List<Task> tasks = taskService.findAll();
        List<Task> todayTasks = new ArrayList<Task>();
        List<Task> upcoming = new ArrayList<Task>();
        int completedToday = 0;
        int openToday = 0;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime weekEnd = now.plusDays(7);
        for (Task task : tasks) {
            boolean dueToday = task.getDueAt() != null && task.getDueAt().toLocalDate().equals(today);
            boolean completedTodayFlag = task.getCompletedAt() != null && task.getCompletedAt().toLocalDate().equals(today);
            if (completedTodayFlag) {
                completedToday++;
            }
            boolean isOpen = task.getStatus() != TaskStatus.COMPLETED && task.getStatus() != TaskStatus.CANCELLED;
            boolean overdue = isOpen && task.getDueAt() != null && task.getDueAt().isBefore(now);
            boolean noDueDate = isOpen && task.getDueAt() == null;
            if (dueToday || completedTodayFlag || overdue || noDueDate) {
                todayTasks.add(task);
            }
            if (isOpen) {
                if (dueToday || overdue || noDueDate) {
                    openToday++;
                }
                if (task.getDueAt() != null && task.getDueAt().isAfter(now) && task.getDueAt().isBefore(weekEnd)) {
                    upcoming.add(task);
                }
            }
        }
        Collections.sort(todayTasks, Comparator.comparing(Task::getDueAt, Comparator.nullsLast(Comparator.naturalOrder())));
        Collections.sort(upcoming, Comparator.comparing(Task::getDueAt));
        stats.setTodayTasks(todayTasks);
        stats.setTasksCompletedToday(completedToday);
        stats.setTasksOpenToday(openToday);
        int total = completedToday + openToday;
        stats.setCompletionRate(total == 0 ? 0 : (int) Math.round(completedToday * 100.0 / total));
        if (upcoming.size() > 6) {
            upcoming = new ArrayList<Task>(upcoming.subList(0, 6));
        }
        stats.setUpcomingDeadlines(upcoming);
        stats.setRecentUpdates(activityRepository.recent(8));
        stats.setGeneratedAt(now);
        return stats;
    }

    public SubjectStats subjectStats(int subjectId) {
        SubjectStats stats = new SubjectStats();
        List<Task> tasks = taskService.findAll();
        int completed = 0;
        int total = 0;
        for (Task task : tasks) {
            if (task.getSubjectId() != null && task.getSubjectId() == subjectId) {
                total++;
                if (task.getStatus() == TaskStatus.COMPLETED) {
                    completed++;
                }
            }
        }
        List<com.studyworkspace.model.StudySession> sessions = sessionRepository.findBetween(
                LocalDate.of(1900, 1, 1).atStartOfDay(), LocalDate.of(2100, 1, 1).atStartOfDay());
        int sessionCount = 0;
        long minutes = 0;
        for (com.studyworkspace.model.StudySession session : sessions) {
            if (session.getSubjectId() != null && session.getSubjectId() == subjectId) {
                sessionCount++;
                minutes += session.getDurationMinutes();
            }
        }
        stats.setTotalTasks(total);
        stats.setCompletedTasks(completed);
        stats.setTotalSessions(sessionCount);
        stats.setTotalMinutes(minutes);
        stats.setProgress(total == 0 ? 0 : (int) Math.round(completed * 100.0 / total));
        return stats;
    }
}
