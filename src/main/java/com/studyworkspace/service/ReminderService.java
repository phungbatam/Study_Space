package com.studyworkspace.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.Reminder;
import com.studyworkspace.model.ReminderStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.ReminderRepository;

public class ReminderService {
    private final ReminderRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public ReminderService(ReminderRepository repository, ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public boolean isEnabled() {
        return Boolean.parseBoolean(AppConfig.get("reminders.enabled", "true"));
    }

    public int leadMinutes() {
        try {
            int value = Integer.parseInt(AppConfig.get("reminders.leadMinutes", "60").trim());
            return Math.max(0, Math.min(10080, value));
        } catch (RuntimeException e) {
            return 60;
        }
    }

    public void setForTask(int taskId, LocalDateTime dueAt, Integer leadMinutes) {
        LocalDateTime remindAt = null;
        if (dueAt != null && leadMinutes != null && leadMinutes > 0) {
            remindAt = dueAt.minusMinutes(Math.min(10080, leadMinutes));
        }
        repository.setForTask(taskId, remindAt);
        activityRepository.log("task", taskId, "reminder", remindAt == null ? "Cleared reminder" : "Set reminder");
        eventBus.publish(DataEvents.REMINDERS);
    }

    public List<Reminder> due() {
        if (!isEnabled()) {
            return new ArrayList<Reminder>();
        }
        return repository.findDue(java.time.LocalDate.of(1900, 1, 1).atStartOfDay(), LocalDateTime.now());
    }

    public Integer leadForTask(int taskId) {
        return repository.leadForTask(taskId);
    }

    public List<Reminder> all(int limit) {
        return repository.findAll(Math.max(1, limit));
    }

    public void markSent(int id) {
        repository.updateStatus(id, ReminderStatus.SENT);
        eventBus.publish(DataEvents.REMINDERS);
    }

    public void snooze(int id, int minutes) {
        repository.reschedule(id, LocalDateTime.now().plusMinutes(Math.max(1, minutes)));
        eventBus.publish(DataEvents.REMINDERS);
    }

    public void dismiss(int id) {
        repository.updateStatus(id, ReminderStatus.DISMISSED);
        eventBus.publish(DataEvents.REMINDERS);
    }
}
