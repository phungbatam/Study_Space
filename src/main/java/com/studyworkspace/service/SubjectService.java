package com.studyworkspace.service;

import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.model.Subject;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.SubjectRepository;

public class SubjectService {
    private final SubjectRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public SubjectService(SubjectRepository repository, ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public List<Subject> findAll() {
        return repository.findAll();
    }

    public Subject save(Subject subject) {
        if (subject.getName().isEmpty()) {
            throw new ValidationException("Subject name is required.");
        }
        if (subject.getId() == 0) {
            int id = repository.insert(subject);
            subject.setId(id);
            activityRepository.log("subject", id, "created", "Created subject " + subject.getName());
        } else {
            repository.update(subject);
            activityRepository.log("subject", subject.getId(), "updated", "Updated subject " + subject.getName());
        }
        eventBus.publish(DataEvents.SUBJECTS);
        return subject;
    }

    public void delete(int id) {
        repository.delete(id);
        activityRepository.log("subject", id, "deleted", "Deleted subject #" + id);
        eventBus.publish(DataEvents.SUBJECTS);
        eventBus.publish(DataEvents.TASKS);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public void merge(int sourceId, int targetId) {
        if (sourceId == targetId) {
            throw new ValidationException("Source and target subjects must be different.");
        }
        DatabaseManager.get().inTransaction(connection -> {
            Subject source = repository.findById(connection, sourceId)
                    .orElseThrow(() -> new ValidationException("Source subject not found."));
            Subject target = repository.findById(connection, targetId)
                    .orElseThrow(() -> new ValidationException("Target subject not found."));
            repository.merge(connection, sourceId, targetId);
            activityRepository.log(connection, "subject", targetId, "merged",
                    "Merged subject " + source.getName() + " into " + target.getName());
        });
        eventBus.publish(DataEvents.SUBJECTS);
        eventBus.publish(DataEvents.TASKS);
        eventBus.publish(DataEvents.SCHEDULES);
        eventBus.publish(DataEvents.GOALS);
        eventBus.publish(DataEvents.DOCUMENTS);
        eventBus.publish(DataEvents.POMODORO);
        eventBus.publish(DataEvents.ACTIVITY);
    }

    public int usageCount(int id) {
        return repository.usageCount(id);
    }
}
