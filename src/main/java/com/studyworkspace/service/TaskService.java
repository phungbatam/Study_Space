package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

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
        return hydrate(repository.findDueBetween(from, to));
    }

    public List<Task> findByPlanDate(LocalDate date) {
        return hydrate(repository.findByPlanDate(date));
    }

    public List<Task> findByDueDate(LocalDate date) {
        return hydrate(repository.findByDueDate(date));
    }

    public List<Task> findUnplanned() {
        return hydrate(repository.findUnplanned());
    }

    public List<Task> findOverdue(LocalDateTime now) {
        return hydrate(repository.findOverdue(now == null ? LocalDateTime.now() : now));
    }

    public List<Task> findUpcoming(LocalDate today) {
        return hydrate(repository.findUpcoming(today));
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
        if (task.getParentTaskId() != null && task.getParentTaskId().intValue() == task.getId()
                && task.getId() != 0) {
            throw new ValidationException("A task cannot be its own parent.");
        }
        for (Integer dependencyId : task.getDependencyIds()) {
            if (dependencyId != null && dependencyId.intValue() == task.getId() && task.getId() != 0) {
                throw new ValidationException("A task cannot depend on itself.");
            }
        }
        if (task.getParentTaskId() != null && task.getId() != 0 && task.getParentTaskId().intValue() == task.getId()) {
            throw new ValidationException("A task cannot be its own parent.");
        }
        if (task.getParentTaskId() != null && task.getId() != 0) {
            ensureNoParentCycle(task.getId(), task.getParentTaskId().intValue());
        }
        if (task.getStatus() == TaskStatus.COMPLETED && task.getCompletedAt() == null) {
            task.setCompletedAt(LocalDateTime.now());
        } else if (task.getStatus() != TaskStatus.COMPLETED) {
            task.setCompletedAt(null);
        }
        if (task.getParentTaskId() != null && task.getId() != 0 && task.getParentTaskId().intValue() == task.getId()) {
            throw new ValidationException("A task cannot be its own parent.");
        }
        if (task.getParentTaskId() != null && task.getId() != 0) {
            ensureNoParentCycle(task.getId(), task.getParentTaskId().intValue());
        }
        if (task.getId() != 0) {
            ensureNoDependencyCycle(task.getId(), task.getDependencyIds());
        }
        Task previous = task.getId() == 0 ? null : repository.findById(task.getId()).orElse(null);
        if (task.getId() == 0) {
            if (task.getCreatedAt() == null) {
                task.setCreatedAt(LocalDateTime.now());
            }
            if (task.getSortOrder() == 0) {
                task.setSortOrder(nextSortOrder(task.getParentTaskId()));
            }
            int id = repository.insert(task);
            task.setId(id);
            repository.replaceDependencies(id, task.getDependencyIds());
            activityRepository.log("task", id, "created", "Created task " + task.getTitle());
        } else {
            repository.update(task);
            repository.replaceDependencies(task.getId(), task.getDependencyIds());
            activityRepository.log("task", task.getId(), "updated", "Updated task " + task.getTitle());
            logFieldChanges(previous, task);
        }
        notificationService.syncTask(task);
        eventBus.publish(DataEvents.TASKS);
        return task;
    }

    public List<Task> findSubtasks(int parentId) {
        List<Task> tasks = repository.findSubtasks(Integer.valueOf(parentId));
        tagService.hydrateTasks(tasks);
        return tasks;
    }

    public List<Task> findTopLevel() {
        List<Task> tasks = repository.findSubtasks(null);
        tagService.hydrateTasks(tasks);
        return tasks;
    }

    public void setParent(int id, Integer parentId) {
        if (parentId != null && parentId.intValue() == id) {
            throw new ValidationException("A task cannot be its own parent.");
        }
        Task task = findById(id);
        task.setParentTaskId(parentId);
        save(task);
    }

    public void setDependencies(int id, List<Integer> dependencyIds) {
        findById(id);
        ensureNoDependencyCycle(id, dependencyIds);
        repository.replaceDependencies(id, dependencyIds);
        activityRepository.log("task", id, "dependencies", "Updated task dependencies");
        eventBus.publish(DataEvents.TASKS);
    }

    public List<Integer> dependencies(int id) {
        return repository.findDependencyIds(id);
    }

    public void reorder(List<Integer> orderedIds) {
        if (orderedIds == null) {
            return;
        }
        for (int i = 0; i < orderedIds.size(); i++) {
            Integer taskId = orderedIds.get(i);
            if (taskId != null) {
                repository.saveSortOrder(taskId.intValue(), i);
            }
        }
        eventBus.publish(DataEvents.TASKS);
    }

    private int nextSortOrder(Integer parentId) {
        int max = 0;
        for (Task sibling : repository.findSubtasks(parentId)) {
            int order = sibling.getSortOrder();
            if (order > max) {
                max = order;
            }
        }
        return max + 10;
    }

    private void ensureNoDependencyCycle(int taskId, List<Integer> dependencyIds) {
        if (dependencyIds == null) {
            return;
        }
        List<Integer> pending = new ArrayList<Integer>(dependencyIds);
        List<Integer> visited = new ArrayList<Integer>();
        while (!pending.isEmpty()) {
            Integer current = pending.remove(0);
            if (current == null || visited.contains(current)) {
                continue;
            }
            if (current.intValue() == taskId) {
                throw new ValidationException("Task dependencies cannot form a cycle.");
            }
            visited.add(current);
            pending.addAll(repository.findDependencyIds(current.intValue()));
        }
    }

    private void ensureNoParentCycle(int taskId, int parentTaskId) {
        int current = parentTaskId;
        java.util.Set<Integer> seen = new java.util.HashSet<Integer>();
        while (true) {
            if (current == taskId) {
                throw new ValidationException("Task parent cannot create a cycle.");
            }
            if (!seen.add(Integer.valueOf(current))) {
                return;
            }
            java.util.Optional<Task> parent = repository.findById(current);
            if (!parent.isPresent() || parent.get().getParentTaskId() == null) {
                return;
            }
            current = parent.get().getParentTaskId().intValue();
        }
    }

    public Task duplicate(int id) {
        Task source = findById(id);
        Task copy = new Task();
        copy.setSubjectId(source.getSubjectId());
        copy.setTopicId(source.getTopicId());
        copy.setTitle(source.getTitle());
        copy.setDescription(source.getDescription());
        copy.setNotes(source.getNotes());
        copy.setPriority(source.getPriority());
        copy.setDueAt(source.getDueAt());
        copy.setRecurrence(source.getRecurrence());
        copy.setInterval(source.getInterval());
        copy.setCustomDays(source.getCustomDays());
        copy.setRecurrenceEnd(source.getRecurrenceEnd());
        copy.setPlanDate(source.getPlanDate());
        copy.setStartAt(source.getStartAt());
        copy.setRemindBeforeMinutes(source.getRemindBeforeMinutes());
        copy.setReminderLeadMinutes(source.getReminderLeadMinutes());
        copy.setReminderReference(source.getReminderReference());
        copy.setEstimatedMinutes(source.getEstimatedMinutes());
        copy.setParentTaskId(source.getParentTaskId());
        save(copy);
        List<Integer> tagIds = new ArrayList<Integer>();
        for (Tag tag : tagService.tagsForTask(source.getId())) {
            tagIds.add(Integer.valueOf(tag.getId()));
        }
        if (!tagIds.isEmpty()) {
            tagService.setTaskTags(copy.getId(), tagIds);
        }
        Integer leadMinutes = reminderService.leadForTask(source.getId());
        if (leadMinutes == null) {
            leadMinutes = source.getRemindBeforeMinutes();
        }
        reminderService.setForTask(copy.getId(), copy.getDueAt(), leadMinutes);
        activityRepository.log("task", copy.getId(), "duplicated", "Duplicated task from #" + source.getId());
        return copy;
    }

    public Task moveToDate(int id, LocalDate date) {
        if (date == null) {
            throw new ValidationException("Plan date is required.");
        }
        Task task = findById(id);
        task.setPlanDate(date);
        if (task.getStartAt() != null) {
            task.setStartAt(date.atTime(task.getStartAt().toLocalTime()));
        }
        return save(task);
    }

    public Task moveToToday(int id) {
        return moveToDate(id, LocalDate.now());
    }

    public Task updateStart(int id, LocalDateTime startAt) {
        Task task = findById(id);
        task.setStartAt(startAt);
        if (startAt != null) {
            task.setPlanDate(startAt.toLocalDate());
        }
        return save(task);
    }

    public Task updateDue(int id, LocalDateTime dueAt) {
        Task task = findById(id);
        task.setDueAt(dueAt);
        return save(task);
    }

    public Task clearPlan(int id) {
        Task task = findById(id);
        task.setPlanDate(null);
        task.setStartAt(null);
        return save(task);
    }

    private void logFieldChanges(Task previous, Task current) {
        if (previous == null) {
            return;
        }
        if (!Objects.equals(previous.getPlanDate(), current.getPlanDate())) {
            activityRepository.log("task", current.getId(), "planned",
                    "Plan date changed from " + label(previous.getPlanDate()) + " to " + label(current.getPlanDate()));
        }
        if (!Objects.equals(previous.getStartAt(), current.getStartAt())) {
            activityRepository.log("task", current.getId(), "start",
                    "Start time changed from " + label(previous.getStartAt()) + " to " + label(current.getStartAt()));
        }
        if (!Objects.equals(previous.getDueAt(), current.getDueAt())) {
            activityRepository.log("task", current.getId(), "deadline",
                    "Deadline changed from " + label(previous.getDueAt()) + " to " + label(current.getDueAt()));
        }
        if (previous.getStatus() != current.getStatus()) {
            if (current.getStatus() == TaskStatus.COMPLETED) {
                activityRepository.log("task", current.getId(), "completed", "Completed task " + current.getTitle());
            } else if (current.getStatus() == TaskStatus.CANCELLED) {
                activityRepository.log("task", current.getId(), "cancelled", "Cancelled task " + current.getTitle());
            }
        }
    }

    private static String label(Object value) {
        return value == null ? "not set" : value.toString();
    }

    private List<Task> hydrate(List<Task> tasks) {
        tagService.hydrateTasks(tasks);
        return tasks;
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
        if (status == TaskStatus.COMPLETED && previous != TaskStatus.COMPLETED
                && repository.isBlockedByOpenDependency(task.getId())) {
            throw new ValidationException("Complete the task's prerequisites before marking it done.");
        }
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
