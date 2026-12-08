package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.DailyPlan;
import com.studyworkspace.model.DailyStudyPoint;
import com.studyworkspace.model.DashboardStats;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.model.SubjectStats;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.repository.SubjectTopicRepository;
import com.studyworkspace.utils.DateUtils;

public class StatisticsService {
    private final DailyPlanService dailyPlanService;
    private final TaskService taskService;
    private final ScheduleService scheduleService;
    private final GoalService goalService;
    private final StudySessionRepository sessionRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;
    private final SubjectTopicRepository topicRepository = new SubjectTopicRepository();

    public StatisticsService(DailyPlanService dailyPlanService, TaskService taskService,
                             ScheduleService scheduleService, GoalService goalService,
                             StudySessionRepository sessionRepository,
                             ActivityRepository activityRepository, AppEventBus eventBus) {
        this.dailyPlanService = dailyPlanService;
        this.taskService = taskService;
        this.scheduleService = scheduleService;
        this.goalService = goalService;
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
        LocalDateTime end = DateUtils.endOfDay(today);
        LocalDateTime now = LocalDateTime.now();

        DailyPlan plan = dailyPlanService.plan(today, now);
        stats.setTodaySchedules(plan.getSchedules());
        stats.setNextSchedule(nextSchedule(now, DateUtils.endOfDay(today.plusDays(7))));

        List<Task> allTasks = taskService.findAll();
        List<Goal> goals = goalService.findAll();
        stats.setGoals(goals);

        List<StudySession> recentSessions = sessionRepository.findBetween(
                DateUtils.startOfDay(today.minusDays(89)), end);
        Map<LocalDate, Long> minutesByDay = new HashMap<LocalDate, Long>();
        Map<LocalDate, Integer> sessionsByDay = new HashMap<LocalDate, Integer>();
        long monthMinutes = 0;
        LocalDate monthStart = today.minusDays(29);
        for (StudySession session : recentSessions) {
            LocalDate date = session.getStart() == null ? null : session.getStart().toLocalDate();
            if (date == null) {
                continue;
            }
            minutesByDay.put(date, Long.valueOf(minutes(minutesByDay, date) + session.getDurationMinutes()));
            sessionsByDay.put(date, Integer.valueOf(sessions(sessionsByDay, date) + 1));
            if (!date.isBefore(monthStart)) {
                monthMinutes += session.getDurationMinutes();
            }
        }
        long weekMinutes = 0;
        for (int i = 0; i < 7; i++) {
            weekMinutes += minutes(minutesByDay, today.minusDays(i));
        }
        stats.setStudyMinutesToday(minutes(minutesByDay, today));
        stats.setStudyMinutesWeek(weekMinutes);
        stats.setStudyMinutesMonth(monthMinutes);
        stats.setSessionsToday(sessions(sessionsByDay, today));

        List<Task> todayTasks = plan.allTasks();
        Set<Integer> plannedToday = new HashSet<Integer>();
        for (Task task : plan.getPlannedTasks()) {
            plannedToday.add(Integer.valueOf(task.getId()));
        }
        int completedToday = plan.getCompletedTasks().size();
        int openToday = 0;
        for (Task task : todayTasks) {
            if (!task.isOpen()) {
                continue;
            }
            boolean dueToday = task.getDueAt() != null && task.getDueAt().toLocalDate().equals(today);
            boolean overdue = task.getDueAt() != null && task.getDueAt().isBefore(now);
            boolean noDueDate = task.getDueAt() == null;
            if (dueToday || overdue || noDueDate || plannedToday.contains(Integer.valueOf(task.getId()))) {
                openToday++;
            }
        }

        int pending = 0;
        int overdue = 0;
        int completedWeek = 0;
        List<Task> overdueTasks = new ArrayList<Task>();
        Map<LocalDate, Integer> completedByDay = new HashMap<LocalDate, Integer>();
        LocalDate weekStart = today.minusDays(6);
        for (Task task : allTasks) {
            if (task.isOpen()) {
                pending++;
                if (task.getDueAt() != null && task.getDueAt().isBefore(now)) {
                    overdue++;
                    overdueTasks.add(task);
                }
            }
            if (task.getStatus() == TaskStatus.COMPLETED && task.getCompletedAt() != null) {
                LocalDate date = task.getCompletedAt().toLocalDate();
                completedByDay.put(date, Integer.valueOf(completed(completedByDay, date) + 1));
                if (!date.isBefore(weekStart)) {
                    completedWeek++;
                }
            }
        }
        Collections.sort(overdueTasks, new Comparator<Task>() {
            @Override
            public int compare(Task first, Task second) {
                if (first.getDueAt() == null) {
                    return second.getDueAt() == null ? 0 : 1;
                }
                if (second.getDueAt() == null) {
                    return -1;
                }
                return first.getDueAt().compareTo(second.getDueAt());
            }
        });
        if (overdueTasks.size() > 5) {
            overdueTasks = new ArrayList<Task>(overdueTasks.subList(0, 5));
        }

        int activeGoals = 0;
        int completedGoals = 0;
        for (Goal goal : goals) {
            if (goal.getStatus() == GoalStatus.COMPLETED) {
                completedGoals++;
            } else if (goal.getStatus() != GoalStatus.CANCELLED) {
                activeGoals++;
            }
        }
        int totalGoals = activeGoals + completedGoals;

        int streak = 0;
        LocalDate cursor = today;
        if (minutes(minutesByDay, cursor) <= 0) {
            cursor = cursor.minusDays(1);
        }
        while (minutes(minutesByDay, cursor) > 0) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        int consistentDays = 0;
        for (int i = 0; i < 14; i++) {
            if (minutes(minutesByDay, today.minusDays(i)) > 0) {
                consistentDays++;
            }
        }
        int consistency = (int) Math.round(consistentDays * 100.0 / 14);

        List<DailyStudyPoint> weekly = new ArrayList<DailyStudyPoint>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            weekly.add(new DailyStudyPoint(date, minutes(minutesByDay, date), completed(completedByDay, date)));
        }

        List<Task> upcoming = new ArrayList<Task>();
        LocalDateTime weekEnd = now.plusDays(7);
        for (Task task : allTasks) {
            if (task.isOpen() && task.getDueAt() != null && task.getDueAt().isAfter(now)
                    && task.getDueAt().isBefore(weekEnd)) {
                upcoming.add(task);
            }
        }
        Collections.sort(upcoming, Comparator.comparing(Task::getDueAt));
        if (upcoming.size() > 6) {
            upcoming = new ArrayList<Task>(upcoming.subList(0, 6));
        }

        int completionRate = completedToday + openToday == 0 ? 0
                : (int) Math.round(completedToday * 100.0 / (completedToday + openToday));
        int focusGoal = intSetting("focus.dailyGoalMinutes", 120);
        int focusProgress = focusGoal <= 0 ? 0
                : (int) Math.min(100, minutes(minutesByDay, today) * 100L / focusGoal);

        stats.setTodayTasks(todayTasks);
        stats.setTasksCompletedToday(completedToday);
        stats.setTasksOpenToday(openToday);
        stats.setTasksPending(pending);
        stats.setTasksOverdue(overdue);
        stats.setTasksCompletedWeek(completedWeek);
        stats.setCompletionRate(completionRate);
        stats.setGoalsActive(activeGoals);
        stats.setGoalsCompleted(completedGoals);
        stats.setGoalCompletionRate(totalGoals == 0 ? 0
                : (int) Math.round(completedGoals * 100.0 / totalGoals));
        stats.setStudyStreakDays(streak);
        stats.setConsistencyPercent(consistency);
        stats.setProductivityScore((int) Math.round(completionRate * 0.4
                + focusProgress * 0.3 + consistency * 0.2 + Math.min(100, streak * 100.0 / 7) * 0.1));
        stats.setWeeklyStudy(weekly);
        stats.setOverdueTasks(overdueTasks);
        stats.setUpcomingDeadlines(upcoming);
        stats.setRecentUpdates(activityRepository.recent(8));
        stats.setGeneratedAt(now);
        return stats;
    }

    private static long minutes(Map<LocalDate, Long> values, LocalDate date) {
        Long value = values.get(date);
        return value == null ? 0 : value.longValue();
    }

    private static int sessions(Map<LocalDate, Integer> values, LocalDate date) {
        Integer value = values.get(date);
        return value == null ? 0 : value.intValue();
    }

    private static int completed(Map<LocalDate, Integer> values, LocalDate date) {
        Integer value = values.get(date);
        return value == null ? 0 : value.intValue();
    }

    private static int intSetting(String key, int fallback) {
        try {
            int value = Integer.parseInt(AppConfig.get(key, String.valueOf(fallback)).trim());
            return Math.max(1, value);
        } catch (RuntimeException e) {
            return fallback;
        }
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
        try {
            java.util.List<com.studyworkspace.model.SubjectTopic> topics = topicRepository.findBySubject(subjectId);
            int topicTotal = topics.size();
            int topicCompleted = 0;
            for (com.studyworkspace.model.SubjectTopic t : topics) {
                if (t.getStatus() != null && t.getStatus().isCompleted()) topicCompleted++;
            }
            stats.setTotalTopics(topicTotal);
            stats.setCompletedTopics(topicCompleted);
            stats.setTopicProgress(topicTotal == 0 ? 0 : (int) Math.round(topicCompleted * 100.0 / topicTotal));
        } catch (RuntimeException ignored) { }
        return stats;
    }
}
