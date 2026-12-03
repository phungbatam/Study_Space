package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.DailyPlan;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.utils.DateUtils;

public class DailyPlanService {
    private final ScheduleService scheduleService;
    private final TaskService taskService;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public DailyPlanService(ScheduleService scheduleService, TaskService taskService,
                            ActivityRepository activityRepository, AppEventBus eventBus) {
        this.scheduleService = scheduleService;
        this.taskService = taskService;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public DailyPlan plan(LocalDate date) {
        return plan(date, LocalDateTime.now());
    }

    public DailyPlan plan(LocalDate date, LocalDateTime now) {
        if (date == null) {
            throw new ValidationException("Plan date is required.");
        }
        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        LocalDateTime dayStart = DateUtils.startOfDay(date);
        List<Task> all = taskService.findAll();
        DailyPlan plan = new DailyPlan();
        plan.setDate(date);
        plan.setGeneratedAt(effectiveNow);
        plan.setSchedules(scheduleService.occurrencesForDate(date));

        List<Task> planned = new ArrayList<Task>();
        List<Task> due = new ArrayList<Task>();
        List<Task> overdue = new ArrayList<Task>();
        List<Task> completed = new ArrayList<Task>();
        List<Task> unscheduled = new ArrayList<Task>();
        for (Task task : all) {
            boolean open = isOpen(task);
            if (date.equals(task.getPlanDate())) {
                planned.add(task);
            }
            if (task.getDueAt() != null && date.equals(task.getDueAt().toLocalDate())) {
                due.add(task);
            }
            if (open && task.getDueAt() != null && task.getDueAt().isBefore(dayStart)) {
                overdue.add(task);
            }
            if (task.getCompletedAt() != null && date.equals(task.getCompletedAt().toLocalDate())) {
                completed.add(task);
            }
            if (open && task.getPlanDate() == null && task.getDueAt() == null) {
                unscheduled.add(task);
            }
        }
        plan.setPlannedTasks(planned);
        plan.setDueTasks(due);
        plan.setOverdueTasks(overdue);
        plan.setCompletedTasks(completed);
        plan.setUnscheduledTasks(unscheduled);
        return plan;
    }

    public void moveTaskToDate(int taskId, LocalDate date) {
        if (date == null) {
            throw new ValidationException("Plan date is required.");
        }
        taskService.moveToDate(taskId, date);
        eventBus.publish(DataEvents.DAILY_PLAN);
    }

    public void moveTaskToToday(int taskId) {
        taskService.moveToToday(taskId);
        eventBus.publish(DataEvents.DAILY_PLAN);
    }

    public void setTaskStart(int taskId, LocalDateTime startAt) {
        taskService.updateStart(taskId, startAt);
        eventBus.publish(DataEvents.DAILY_PLAN);
    }

    public void clearTaskPlan(int taskId) {
        taskService.clearPlan(taskId);
        eventBus.publish(DataEvents.DAILY_PLAN);
    }

    private static boolean isOpen(Task task) {
        return task.getStatus() != TaskStatus.COMPLETED && task.getStatus() != TaskStatus.CANCELLED;
    }
}
