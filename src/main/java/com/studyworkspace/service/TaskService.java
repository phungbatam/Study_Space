package com.studyworkspace.service;

import java.time.LocalDateTime;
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

    public TaskService(TaskRepository repository, ActivityRepository activityRepository, AppEventBus eventBus,
                       TagService tagService, ReminderService reminderService) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
        this.tagService = tagService;
        this.reminderService = reminderService;
    }

    public List<Task> findAll() {
        List<Task> tasks = repository.findAll();
        tagService.hydrateTasks(tasks);
        return tasks;
    }

    public List<Task> findDueBetween(LocalDateTime from, LocalDateTime to) {
        return repository.findDueBetween(from, to);
    }

    public Task save(Task task) {
        if (task.getTitle().isEmpty()) {
            throw new ValidationException("Task title is required.");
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
        Integer leadMinutes = reminderService.leadForTask(completed.getId());
        if (leadMinutes == null) {
            leadMinutes = completed.getRemindBeforeMinutes();
        }
        next.setRemindBeforeMinutes(leadMinutes);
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
        activityRepository.log("task", id, "deleted", "Deleted task #" + id);
        eventBus.publish(DataEvents.TASKS);
    }
}
