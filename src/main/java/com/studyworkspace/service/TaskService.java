package com.studyworkspace.service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.TaskRepository;
import com.studyworkspace.utils.RecurrenceUtils;

public class TaskService {
    private final TaskRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;
    private final TagService tagService;
    private final ReminderService reminderService;
    private final NotificationService notificationService;

    public TaskService(TaskRepository repository, ActivityRepository activityRepository, AppEventBus eventBus,
                       TagService tagService, ReminderService reminderService,
                       NotificationService notificationService) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
        this.tagService = tagService;
        this.reminderService = reminderService;
        this.notificationService = notificationService;
    }

    public List<Task> findAll() {
        List<Task> tasks = repository.findAll();
        tagService.hydrateTasks(tasks);
        return tasks;
    }

    public Task findById(int id) {
        Task task = repository.findById(id).orElseThrow(() -> new ValidationException("Task not found."));
        List<Task> single = new ArrayList<Task>();
        single.add(task);
        tagService.hydrateTasks(single);
        return task;
    }

    public List<Task> findDueBetween(LocalDateTime from, LocalDateTime to) {
        return repository.findDueBetween(from, to);
    }

    public Task save(Task task) {
        if (task.getTitle().isEmpty()) {
            throw new ValidationException("Task title is required.");
        }
        if (task.getStartAt() != null && task.getPlanDate() == null) {
            task.setPlanDate(task.getStartAt().toLocalDate());
        }
        if (task.getStartAt() != null && task.getPlanDate() != null
                && !task.getStartAt().toLocalDate().equals(task.getPlanDate())) {
            throw new ValidationException("Planned date must match the task start time.");
        }
        if (task.getStatus() == TaskStatus.COMPLETED && task.getCompletedAt() == null) {
            task.setCompletedAt(LocalDateTime.now());
        } else if (task.getStatus() != TaskStatus.COMPLETED) {
            task.setCompletedAt(null);
        }
        if (task.getId() == 0) {
            if (task.getCreatedAt() == null) {
                task.setCreatedAt(LocalDateTime.now());
            }
            int id = repository.insert(task);
            task.setId(id);
            activityRepository.log("task", id, "created", "Created task " + task.getTitle());
        } else {
            repository.update(task);
            activityRepository.log("task", task.getId(), "updated", "Updated task " + task.getTitle());
        }
        notificationService.syncTask(task);
        eventBus.publish(DataEvents.TASKS);
        return task;
    }

    public void setStatus(int id, TaskStatus status) {
        Task task = repository.findById(id).orElseThrow(() -> new ValidationException("Task not found."));
        changeStatus(task, status);
    }

    public void toggleCompleted(int id) {
        Task task = repository.findById(id).orElseThrow(() -> new ValidationException("Task not found."));
        changeStatus(task, task.getStatus() == TaskStatus.COMPLETED
                ? TaskStatus.NOT_STARTED : TaskStatus.COMPLETED);
    }

    private void changeStatus(Task task, TaskStatus status) {
        TaskStatus previous = task.getStatus();
        task.setStatus(status);
        save(task);
        if (status == TaskStatus.COMPLETED && previous != TaskStatus.COMPLETED) {
            createNextOccurrence(task);
        }
    }

    private void createNextOccurrence(Task completed) {
        if (completed.getRecurrence() == RecurrenceType.NONE || completed.getDueAt() == null) {
            return;
        }
        LocalDateTime nextDue = RecurrenceUtils.next(completed.getDueAt(), completed.getRecurrence(),
                completed.getInterval(), completed.getCustomDays());
        if (nextDue == null || (completed.getRecurrenceEnd() != null
                && nextDue.toLocalDate().isAfter(completed.getRecurrenceEnd()))) {
            return;
        }
        Task next = new Task();
        next.setSubjectId(completed.getSubjectId());
        next.setTitle(completed.getTitle());
        next.setDescription(completed.getDescription());
        next.setNotes(completed.getNotes());
        next.setPriority(completed.getPriority());
        next.setDueAt(nextDue);
        next.setRecurrence(completed.getRecurrence());
        next.setInterval(completed.getInterval());
        next.setCustomDays(completed.getCustomDays());
        next.setRecurrenceEnd(completed.getRecurrenceEnd());
        long dayShift = ChronoUnit.DAYS.between(completed.getDueAt(), nextDue);
        if (completed.getPlanDate() != null) {
            next.setPlanDate(completed.getPlanDate().plusDays(dayShift));
        }
        if (completed.getStartAt() != null) {
            next.setStartAt(completed.getStartAt().plusDays(dayShift));
        }
        Integer leadMinutes = reminderService.leadForTask(completed.getId());
        if (leadMinutes == null) {
            leadMinutes = completed.getRemindBeforeMinutes();
        }
        next.setRemindBeforeMinutes(leadMinutes);
        next.setReminderLeadMinutes(completed.getReminderLeadMinutes());
        next.setReminderReference(completed.getReminderReference());
        save(next);
        List<Integer> tagIds = new ArrayList<Integer>();
        for (Tag tag : tagService.tagsForTask(completed.getId())) {
            tagIds.add(Integer.valueOf(tag.getId()));
        }
        if (!tagIds.isEmpty()) {
            tagService.setTaskTags(next.getId(), tagIds);
        }
        reminderService.setForTask(next.getId(), nextDue, leadMinutes);
    }

    public void delete(int id) {
        repository.delete(id);
        notificationService.cancelEntity(com.studyworkspace.model.NotificationEntityType.TASK, id);
        activityRepository.log("task", id, "deleted", "Deleted task #" + id);
        eventBus.publish(DataEvents.TASKS);
    }
}
