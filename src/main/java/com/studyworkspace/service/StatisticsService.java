package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.DailyPlan;
import com.studyworkspace.model.DashboardStats;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.SubjectStats;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.utils.DateUtils;

public class StatisticsService {
    private final DailyPlanService dailyPlanService;
    private final TaskService taskService;
    private final ScheduleService scheduleService;
    private final StudySessionRepository sessionRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public StatisticsService(DailyPlanService dailyPlanService, TaskService taskService,
                             ScheduleService scheduleService, StudySessionRepository sessionRepository,
                             ActivityRepository activityRepository, AppEventBus eventBus) {
        this.dailyPlanService = dailyPlanService;
        this.taskService = taskService;
        this.scheduleService = scheduleService;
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
        LocalDateTime now = LocalDateTime.now();

        DailyPlan plan = dailyPlanService.plan(today, now);
        stats.setTodaySchedules(plan.getSchedules());
        stats.setNextSchedule(nextSchedule(now, DateUtils.endOfDay(today.plusDays(7))));
        stats.setStudyMinutesToday(sessionRepository.minutesBetween(start, end));
        stats.setStudyMinutesWeek(sessionRepository.minutesBetween(
                DateUtils.startOfDay(today.minusDays(6)), DateUtils.endOfDay(today)));
        stats.setSessionsToday(sessionRepository.findBetween(start, end).size());

        List<Task> todayTasks = plan.allTasks();
        Set<Integer> plannedToday = new HashSet<Integer>();
        for (Task task : plan.getPlannedTasks()) {
            plannedToday.add(Integer.valueOf(task.getId()));
        }
        int completedToday = plan.getCompletedTasks().size();
        int openToday = 0;
        for (Task task : todayTasks) {
            boolean isOpen = task.getStatus() != TaskStatus.COMPLETED && task.getStatus() != TaskStatus.CANCELLED;
            if (!isOpen) {
                continue;
            }
            boolean dueToday = task.getDueAt() != null && task.getDueAt().toLocalDate().equals(today);
            boolean overdue = task.getDueAt() != null && task.getDueAt().isBefore(now);
            boolean noDueDate = task.getDueAt() == null;
            if (dueToday || overdue || noDueDate || plannedToday.contains(Integer.valueOf(task.getId()))) {
                openToday++;
            }
        }

        List<Task> upcoming = new ArrayList<Task>();
        LocalDateTime weekEnd = now.plusDays(7);
        for (Task task : taskService.findAll()) {
            boolean isOpen = task.getStatus() != TaskStatus.COMPLETED && task.getStatus() != TaskStatus.CANCELLED;
            if (isOpen && task.getDueAt() != null && task.getDueAt().isAfter(now)
                    && task.getDueAt().isBefore(weekEnd)) {
                upcoming.add(task);
            }
        }
        Collections.sort(upcoming, Comparator.comparing(Task::getDueAt));
        if (upcoming.size() > 6) {
            upcoming = new ArrayList<Task>(upcoming.subList(0, 6));
        }

        stats.setTodayTasks(todayTasks);
        stats.setTasksCompletedToday(completedToday);
        stats.setTasksOpenToday(openToday);
        int total = completedToday + openToday;
        stats.setCompletionRate(total == 0 ? 0 : (int) Math.round(completedToday * 100.0 / total));
        stats.setUpcomingDeadlines(upcoming);
        stats.setRecentUpdates(activityRepository.recent(8));
        stats.setGeneratedAt(now);
        return stats;
    }

    private ScheduleOccurrence nextSchedule(LocalDateTime now, LocalDateTime horizon) {
        List<ScheduleOccurrence> occurrences = scheduleService.occurrencesBetween(now, horizon);
        Collections.sort(occurrences, Comparator.comparing(ScheduleOccurrence::getStart));
        for (ScheduleOccurrence occurrence : occurrences) {
            if (occurrence.getStatus() == ScheduleStatus.CANCELLED
                    || occurrence.getStatus() == ScheduleStatus.COMPLETED) {
                continue;
            }
            if (occurrence.getEnd() != null && occurrence.getEnd().isAfter(now)) {
                return occurrence;
            }
        }
        return null;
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
