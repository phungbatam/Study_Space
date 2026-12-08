package com.studyworkspace.service;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.SessionReflection;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.SessionReflectionRepository;
import com.studyworkspace.repository.StudySessionRepository;

public class SessionReflectionService {
    private final SessionReflectionRepository repository;
    private final StudySessionRepository sessionRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public SessionReflectionService(SessionReflectionRepository repository,
                                    StudySessionRepository sessionRepository,
                                    ActivityRepository activityRepository,
                                    AppEventBus eventBus) {
        this.repository = repository;
        this.sessionRepository = sessionRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public SessionReflection findByStudySessionId(int studySessionId) {
        return repository.findByStudySessionId(studySessionId);
    }

    public boolean hasReflection(int studySessionId) {
        return repository.findByStudySessionId(studySessionId) != null;
    }

    public int countAll() { return repository.countAll(); }

    public int countForSessionsBetween(java.time.LocalDateTime from, java.time.LocalDateTime to) {
        return repository.countForStudySessionsBetween(from, to);
    }

    public int save(SessionReflection reflection) {
        validate(reflection);
        ensureSessionExists(reflection.getStudySessionId());
        SessionReflection existing = repository.findByStudySessionId(reflection.getStudySessionId());
        boolean creating = existing == null;
        int id = repository.save(reflection);
        activityRepository.log("study_session_reflection", id, creating ? "created" : "updated",
                (creating ? "Created" : "Updated") + " reflection for session #" + reflection.getStudySessionId());
        publish();
        return id;
    }

    public void deleteByStudySessionId(int studySessionId) {
        SessionReflection existing = repository.findByStudySessionId(studySessionId);
        if (existing == null) {
            return;
        }
        repository.deleteByStudySessionId(studySessionId);
        activityRepository.log("study_session_reflection", existing.getId(), "deleted",
                "Deleted reflection for session #" + studySessionId);
        publish();
    }

    private void ensureSessionExists(int studySessionId) {
        if (studySessionId <= 0 || sessionRepository.findById(studySessionId) == null) {
            throw new ValidationException("Study session not found for reflection.");
        }
    }

    private static void validate(SessionReflection reflection) {
        if (reflection == null) throw new ValidationException("Reflection is required.");
        if (reflection.getStudySessionId() <= 0) throw new ValidationException("Reflection must be linked to a study session.");
        checkRating("Concentration", reflection.getConcentrationRating());
        checkRating("Productivity", reflection.getProductivityRating());
        checkRating("Difficulty", reflection.getDifficultyRating());
    }

    private static void checkRating(String label, Integer value) {
        if (value == null) return;
        int v = value.intValue();
        if (v < 1 || v > 5) throw new ValidationException(label + " rating must be between 1 and 5.");
    }

    private void publish() {
        eventBus.publish(DataEvents.STUDY_SESSION);
        eventBus.publish(DataEvents.ACTIVITY);
    }
}
