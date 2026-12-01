package com.studyworkspace.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.GoalRepository;

public class GoalService {
    private final GoalRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;
    private final TaskService taskService;

    public GoalService(GoalRepository repository, ActivityRepository activityRepository, AppEventBus eventBus) {
        this(repository, activityRepository, eventBus, null);
    }

    public GoalService(GoalRepository repository, ActivityRepository activityRepository, AppEventBus eventBus,
                       TaskService taskService) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
        this.taskService = taskService;
    }

    public List<Goal> findAll() {
        return repository.findAll();
    }

    public Goal save(Goal goal) {
        if (goal.getName().isEmpty()) {
            throw new ValidationException("Goal name is required.");
        }
        if (goal.getProgress() >= 100 && goal.getStatus() == GoalStatus.ACTIVE) {
            goal.setStatus(GoalStatus.COMPLETED);
        }
        if (goal.getId() == 0) {
            int id = repository.insert(goal);
            goal.setId(id);
            activityRepository.log("goal", id, "created", "Created goal " + goal.getName());
        } else {
            repository.update(goal);
            activityRepository.log("goal", goal.getId(), "updated", "Updated goal " + goal.getName());
        }
        eventBus.publish(DataEvents.GOALS);
        return goal;
    }

    public void updateProgress(int id, int progress) {
        Goal goal = repository.findById(id).orElse(null);
        if (goal == null) {
            throw new ValidationException("Goal not found.");
        }
        goal.setProgress(progress);
        save(goal);
    }

    public void delete(int id) {
        repository.delete(id);
        activityRepository.log("goal", id, "deleted", "Deleted goal #" + id);
        eventBus.publish(DataEvents.GOALS);
    }

    public int syncLinkedProgress() {
        if (taskService == null) {
            return 0;
        }
        Map<Integer, TaskStatus> statuses = new HashMap<Integer, TaskStatus>();
        for (Task task : taskService.findAll()) {
            statuses.put(Integer.valueOf(task.getId()), task.getStatus());
        }
        int changed = 0;
        for (Goal goal : repository.findAll()) {
            if (goal.getTaskIds().isEmpty() || goal.getStatus() == GoalStatus.CANCELLED) {
                continue;
            }
            int completed = 0;
            int linked = 0;
            for (Integer taskId : goal.getTaskIds()) {
                TaskStatus status = statuses.get(taskId);
                if (status == null) {
                    continue;
                }
                linked++;
                if (status == TaskStatus.COMPLETED) {
                    completed++;
                }
            }
            if (linked == 0) {
                continue;
            }
            int progress = (int) Math.round(completed * 100.0 / linked);
            if (progress != goal.getProgress()) {
                goal.setProgress(progress);
                if (progress >= 100 && goal.getStatus() == GoalStatus.ACTIVE) {
                    goal.setStatus(GoalStatus.COMPLETED);
                }
                repository.update(goal);
                activityRepository.log("goal", goal.getId(), "synced",
                        "Synced progress to " + progress + "% from linked tasks");
                changed++;
            }
        }
        if (changed > 0) {
            eventBus.publish(DataEvents.GOALS);
        }
        return changed;
    }
}
