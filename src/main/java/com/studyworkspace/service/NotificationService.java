package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.NotificationEntityType;
import com.studyworkspace.model.NotificationJob;
import com.studyworkspace.model.NotificationKind;
import com.studyworkspace.model.NotificationStatus;
import com.studyworkspace.model.ReminderReference;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleException;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.NotificationJobRepository;
import com.studyworkspace.repository.ScheduleRepository;
import com.studyworkspace.repository.TaskRepository;
import com.studyworkspace.utils.DateUtils;

public class NotificationService {
    private final NotificationJobRepository repository;
    private final TaskRepository taskRepository;
    private final ScheduleRepository scheduleRepository;
    private final SettingsService settingsService;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public NotificationService(NotificationJobRepository repository, TaskRepository taskRepository,
                               ScheduleRepository scheduleRepository, SettingsService settingsService,
                               ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.taskRepository = taskRepository;
        this.scheduleRepository = scheduleRepository;
        this.settingsService = settingsService;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public boolean isEnabled() {
        return Boolean.parseBoolean(settingsService.get("reminders.enabled", "true"));
    }

    public int graceMinutes() {
        return clamp(intSetting("notifications.graceMinutes", 10, 0, 1440), 0, 1440);
    }

    public int scheduleLeadMinutes() {
        return clamp(intSetting("notifications.scheduleLeadMinutes", 10, 0, 10080), 0, 10080);
    }

    public List<NotificationJob> all(int limit) {
        return repository.findAll(Math.max(1, limit));
    }

    public void syncTask(Task task) {
        if (task == null || task.getId() <= 0) {
            return;
        }
        List<NotificationJob> existing = repository.findByEntity(NotificationEntityType.TASK, task.getId());
        if (!isOpen(task)) {
            cancel(existing, null);
            return;
        }
        Desired desired = desiredTaskJob(task);
        if (desired == null) {
            if (task.getReminderLeadMinutes() != null
                    || (task.getDueAt() == null && task.getStartAt() == null)) {
                cancel(existing, null);
            }
            return;
        }
        Map<String, Desired> keep = new LinkedHashMap<String, Desired>();
        keep.put(desired.dedupeKey, desired);
        cancel(existing, keep);
        upsert(desired, existing);
    }

    public void syncSchedule(Schedule schedule, List<ScheduleOccurrence> occurrences) {
        if (schedule == null || schedule.getId() <= 0) {
            return;
        }
        List<NotificationJob> existing = repository.findByEntity(NotificationEntityType.SCHEDULE, schedule.getId());
        Map<String, Desired> desired = new LinkedHashMap<String, Desired>();
        if (schedule.getStatus() != ScheduleStatus.CANCELLED && schedule.getStatus() != ScheduleStatus.COMPLETED
                && occurrences != null) {
            for (ScheduleOccurrence occurrence : occurrences) {
                Desired job = desiredScheduleJob(schedule, occurrence);
                if (job != null) {
                    desired.put(job.dedupeKey, job);
                }
            }
        }
        cancel(existing, desired);
        for (Desired job : desired.values()) {
            upsert(job, existing);
        }
    }

    public void cancelEntity(NotificationEntityType entityType, int entityId) {
        cancel(repository.findByEntity(entityType, entityId), null);
    }

    public void cancel(int jobId) {
        NotificationJob job = find(jobId);
        if (job != null) {
            cancelOne(job);
            eventBus.publish(DataEvents.NOTIFICATIONS);
        }
    }

    public void snooze(int jobId, int minutes) {
        NotificationJob job = find(jobId);
        if (job == null) {
            throw new ValidationException("Notification not found.");
        }
        repository.snooze(jobId, LocalDateTime.now().plusMinutes(Math.max(1, minutes)));
        activityRepository.log("notification", jobId, "snoozed", "Snoozed notification " + job.getTitle());
        eventBus.publish(DataEvents.NOTIFICATIONS);
    }

    public void dismiss(int jobId) {
        NotificationJob job = find(jobId);
        if (job == null) {
            throw new ValidationException("Notification not found.");
        }
        repository.updateStatus(jobId, NotificationStatus.DISMISSED);
        activityRepository.log("notification", jobId, "dismissed", "Dismissed notification " + job.getTitle());
        eventBus.publish(DataEvents.NOTIFICATIONS);
    }

    public void markSent(int jobId) {
        repository.updateStatus(jobId, NotificationStatus.SENT);
        eventBus.publish(DataEvents.NOTIFICATIONS);
    }

    public List<NotificationJob> deliverDue(LocalDateTime now) {
        if (!isEnabled()) {
            return new ArrayList<NotificationJob>();
        }
        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        expireStale(effectiveNow);
        List<NotificationJob> due = repository.findDue(
                effectiveNow.minusMinutes(graceMinutes()), effectiveNow);
        List<NotificationJob> delivered = new ArrayList<NotificationJob>();
        int processed = 0;
        for (NotificationJob job : due) {
            if (processed++ >= 50) {
                break;
            }
            Decision decision = validate(job, effectiveNow);
            if (decision.action == Action.SKIP) {
                repository.updateStatus(job.getId(), NotificationStatus.SKIPPED);
                activityRepository.log("notification", job.getId(), "skipped", decision.reason);
                continue;
            }
            if (decision.action == Action.RESCHEDULE) {
                repository.reschedule(job.getId(), decision.fireAt);
                continue;
            }
            repository.updateStatus(job.getId(), NotificationStatus.SENT);
            delivered.add(job);
            activityRepository.log("notification", job.getId(), "sent", job.getTitle());
        }
        if (!delivered.isEmpty()) {
            eventBus.publish(DataEvents.NOTIFICATIONS);
        }
        return delivered;
    }

    private void expireStale(LocalDateTime now) {
        List<NotificationJob> stale = repository.findStale(now.minusMinutes(graceMinutes()), 200);
        for (NotificationJob job : stale) {
            repository.updateStatus(job.getId(), NotificationStatus.SKIPPED);
            activityRepository.log("notification", job.getId(), "skipped",
                    "Notification expired outside the grace window.");
        }
    }

    private Decision validate(NotificationJob job, LocalDateTime now) {
        switch (job.getKind()) {
            case TASK_START:
            case TASK_DEADLINE:
                return validateTask(job, now);
            case SCHEDULE_START:
                return validateSchedule(job, now);
            case DAILY_AGENDA:
                return validateAgenda(job, now);
            default:
                return Decision.skip("Unsupported notification type.");
        }
    }

    private Decision validateTask(NotificationJob job, LocalDateTime now) {
        Task task = taskRepository.findById(job.getEntityId()).orElse(null);
        if (task == null || !isOpen(task)) {
            return Decision.skip("Task is no longer active.");
        }
        LocalDateTime target;
        if (job.getKind() == NotificationKind.TASK_START) {
            target = task.getStartAt();
        } else {
            target = task.getDueAt();
        }
        if (target == null) {
            return Decision.skip("Task no longer has the referenced time.");
        }
        if (task.getReminderLeadMinutes() == null) {
            return Decision.deliver();
        }
        LocalDateTime expected = target.minusMinutes(taskLeadMinutes(task));
        return compare(job, expected, now);
    }

    private Decision validateSchedule(NotificationJob job, LocalDateTime now) {
        Schedule schedule = scheduleRepository.findById(job.getEntityId()).orElse(null);
        if (schedule == null || schedule.getStatus() == ScheduleStatus.CANCELLED
                || schedule.getStatus() == ScheduleStatus.COMPLETED) {
            return Decision.skip("Schedule is no longer active.");
        }
        LocalDateTime original = DateUtils.parseDateTime(job.getOccurrenceKey());
        if (original == null) {
            return Decision.skip("Schedule occurrence is invalid.");
        }
        ScheduleException exception = null;
        for (ScheduleException candidate : scheduleRepository.findExceptions(schedule.getId())) {
            if (original.equals(candidate.getOccurrenceStart())) {
                exception = candidate;
                break;
            }
        }
        if (exception != null && (exception.isDeleted() || exception.getStatus() == ScheduleStatus.CANCELLED
                || exception.getStatus() == ScheduleStatus.COMPLETED)) {
            return Decision.skip("Schedule occurrence is no longer active.");
        }
        LocalDateTime start = exception != null && exception.getOverrideStart() != null
                ? exception.getOverrideStart() : original;
        LocalDateTime expected = start.minusMinutes(scheduleLeadMinutes());
        return compare(job, expected, now);
    }

    private Decision validateAgenda(NotificationJob job, LocalDateTime now) {
        LocalDate date = DateUtils.parseDate(job.getOccurrenceKey());
        if (date == null || date.isBefore(now.toLocalDate())) {
            return Decision.skip("Daily agenda is no longer current.");
        }
        return Decision.deliver();
    }

    private Decision compare(NotificationJob job, LocalDateTime expected, LocalDateTime now) {
        if (job.getFireAt() != null && job.getFireAt().equals(expected)) {
            return Decision.deliver();
        }
        if (expected.isAfter(now)) {
            return Decision.reschedule(expected);
        }
        if (!expected.isBefore(now.minusMinutes(graceMinutes()))) {
            return Decision.deliver();
        }
        return Decision.skip("Referenced time changed and the notification expired.");
    }

    private Desired desiredTaskJob(Task task) {
        if (task.getReminderLeadMinutes() == null) {
            return null;
        }
        LocalDateTime target;
        NotificationKind kind;
        if (task.getReminderReference() == ReminderReference.START && task.getStartAt() != null) {
            target = task.getStartAt();
            kind = NotificationKind.TASK_START;
        } else if (task.getDueAt() != null) {
            target = task.getDueAt();
            kind = NotificationKind.TASK_DEADLINE;
        } else {
            return null;
        }
        LocalDateTime fireAt = target.minusMinutes(taskLeadMinutes(task));
        if (fireAt.isBefore(LocalDateTime.now().minusMinutes(graceMinutes()))) {
            return null;
        }
        Desired desired = new Desired();
        desired.kind = kind;
        desired.entityType = NotificationEntityType.TASK;
        desired.entityId = task.getId();
        desired.occurrenceKey = "";
        desired.fireAt = fireAt;
        desired.title = task.getTitle();
        desired.body = kind == NotificationKind.TASK_START
                ? "Task starts at " + DateUtils.time(target) : "Task is due at " + DateUtils.time(target);
        desired.dedupeKey = "task:" + task.getId() + ":" + (kind == NotificationKind.TASK_START ? "start" : "deadline");
        return desired;
    }

    private Desired desiredScheduleJob(Schedule schedule, ScheduleOccurrence occurrence) {
        if (occurrence == null || occurrence.getOriginalStart() == null) {
            return null;
        }
        if (occurrence.getStatus() == ScheduleStatus.CANCELLED || occurrence.getStatus() == ScheduleStatus.COMPLETED) {
            return null;
        }
        LocalDateTime fireAt = occurrence.getStart().minusMinutes(scheduleLeadMinutes());
        if (fireAt.isBefore(LocalDateTime.now().minusMinutes(graceMinutes()))) {
            return null;
        }
        Desired desired = new Desired();
        desired.kind = NotificationKind.SCHEDULE_START;
        desired.entityType = NotificationEntityType.SCHEDULE;
        desired.entityId = schedule.getId();
        desired.occurrenceKey = occurrence.getOriginalStart().toString();
        desired.fireAt = fireAt;
        desired.title = occurrence.getTitle();
        desired.body = "Starts at " + DateUtils.time(occurrence.getStart())
                + (occurrence.getRoom().isEmpty() ? "" : " in " + occurrence.getRoom());
        desired.dedupeKey = "schedule:" + schedule.getId() + ":start:" + desired.occurrenceKey;
        return desired;
    }

    private void upsert(Desired desired, List<NotificationJob> existing) {
        NotificationJob current = null;
        for (NotificationJob job : existing) {
            if (desired.dedupeKey.equals(job.getDedupeKey())) {
                current = job;
                break;
            }
        }
        if (current == null) {
            current = repository.findByDedupeKey(desired.dedupeKey).orElse(null);
        }
        if (current == null) {
            repository.insertOrIgnore(toJob(desired));
            return;
        }
        if (current.getStatus() == NotificationStatus.PENDING || current.getStatus() == NotificationStatus.SNOOZED) {
            if (!desired.fireAt.equals(current.getFireAt())) {
                repository.reschedule(current.getId(), desired.fireAt);
            }
            return;
        }
        if (current.getStatus() == NotificationStatus.CANCELLED || current.getStatus() == NotificationStatus.SKIPPED) {
            repository.reschedule(current.getId(), desired.fireAt);
        }
    }

    private void cancel(List<NotificationJob> jobs, Map<String, Desired> desired) {
        for (NotificationJob job : jobs) {
            if (desired != null && desired.containsKey(job.getDedupeKey())) {
                continue;
            }
            cancelOne(job);
        }
    }

    private void cancelOne(NotificationJob job) {
        if (job.getStatus() == NotificationStatus.PENDING || job.getStatus() == NotificationStatus.SNOOZED) {
            repository.updateStatus(job.getId(), NotificationStatus.CANCELLED);
        }
    }

    private NotificationJob find(int id) {
        return repository.findById(id).orElse(null);
    }

    private NotificationJob toJob(Desired desired) {
        NotificationJob job = new NotificationJob();
        job.setKind(desired.kind);
        job.setEntityType(desired.entityType);
        job.setEntityId(desired.entityId);
        job.setOccurrenceKey(desired.occurrenceKey);
        job.setFireAt(desired.fireAt);
        job.setStatus(NotificationStatus.PENDING);
        job.setTitle(desired.title);
        job.setBody(desired.body);
        job.setDedupeKey(desired.dedupeKey);
        job.setCreatedAt(LocalDateTime.now());
        return job;
    }

    private int taskLeadMinutes(Task task) {
        if (task.getReminderLeadMinutes() != null) {
            return clamp(task.getReminderLeadMinutes().intValue(), 0, 10080);
        }
        return 0;
    }

    private int intSetting(String key, int fallback, int min, int max) {
        try {
            return clamp(Integer.parseInt(settingsService.get(key, String.valueOf(fallback)).trim()), min, max);
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static boolean isOpen(Task task) {
        return task.getStatus() != TaskStatus.COMPLETED && task.getStatus() != TaskStatus.CANCELLED;
    }

    private enum Action {
        DELIVER, SKIP, RESCHEDULE
    }

    private static final class Decision {
        private final Action action;
        private final LocalDateTime fireAt;
        private final String reason;

        private Decision(Action action, LocalDateTime fireAt, String reason) {
            this.action = action;
            this.fireAt = fireAt;
            this.reason = reason;
        }

        private static Decision deliver() {
            return new Decision(Action.DELIVER, null, "");
        }

        private static Decision skip(String reason) {
            return new Decision(Action.SKIP, null, reason);
        }

        private static Decision reschedule(LocalDateTime fireAt) {
            return new Decision(Action.RESCHEDULE, fireAt, "");
        }
    }

    private static final class Desired {
        private NotificationKind kind;
        private NotificationEntityType entityType;
        private int entityId;
        private String occurrenceKey;
        private LocalDateTime fireAt;
        private String title;
        private String body;
        private String dedupeKey;
    }
}
