package com.studyworkspace.service;

import java.time.LocalDateTime;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.PomodoroMode;
import com.studyworkspace.model.PomodoroSession;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.PomodoroSessionRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.utils.DateUtils;

public class PomodoroService {
    private final PomodoroSessionRepository repository;
    private final StudySessionRepository sessionRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public PomodoroService(PomodoroSessionRepository repository, StudySessionRepository sessionRepository,
                           ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.sessionRepository = sessionRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public int focusMinutes() { return setting("focus.minutes", 25, 1, 180); }
    public int shortBreakMinutes() { return setting("focus.shortBreakMinutes", 5, 1, 60); }
    public int longBreakMinutes() { return setting("focus.longBreakMinutes", 15, 1, 90); }
    public int longBreakEvery() { return setting("focus.longBreakEvery", 4, 2, 12); }
    public int dailyGoalMinutes() { return setting("focus.dailyGoalMinutes", 120, 10, 960); }
    public int countdownMinutes() { return setting("focus.countdownMinutes", 10, 1, 240); }

    public PomodoroSession complete(LocalDateTime start, LocalDateTime end, Integer subjectId,
                                    Integer topicId, Integer taskId, PomodoroMode mode, String notes) {
        return complete(start, end, subjectId, topicId, taskId, mode, notes, null);
    }

    public PomodoroSession complete(LocalDateTime start, LocalDateTime end, Integer subjectId,
                                    Integer taskId, PomodoroMode mode, String notes) {
        return complete(start, end, subjectId, null, taskId, mode, notes, null);
    }

    public PomodoroSession complete(LocalDateTime start, LocalDateTime end, Integer subjectId,
                                    Integer topicId, Integer taskId, PomodoroMode mode, String notes,
                                    Integer plannedDurationMinutes) {
        if (start == null || end == null || end.isBefore(start)) {
            throw new ValidationException("A completed session needs a valid start and end time.");
        }
        int minutes = (int) DateUtils.minutesBetween(start, end);
        if (minutes < 1) {
            throw new ValidationException("A focus session must last at least one minute.");
        }
        PomodoroSession session = new PomodoroSession();
        session.setStart(start);
        session.setEnd(end);
        session.setSubjectId(subjectId);
        session.setTopicId(topicId);
        session.setTaskId(taskId);
        session.setMode(mode);
        session.setDurationMinutes(minutes);
        session.setCompleted(true);
        session.setNotes(notes);
        int id = repository.insert(session);
        session.setId(id);
        if (mode == PomodoroMode.FOCUS) {
            StudySession study = new StudySession();
            study.setSubjectId(subjectId);
            study.setTopicId(topicId);
            study.setStart(start);
            study.setEnd(end);
            study.setDurationMinutes(minutes);
            study.setPlannedDurationMinutes(plannedDurationMinutes);
            String label = notes == null || notes.trim().isEmpty() ? "" : " - " + notes.trim();
            study.setNotes("Pomodoro focus" + label);
            sessionRepository.insert(study, Integer.valueOf(id));
        }
        activityRepository.log("pomodoro", id, "completed",
                "Completed " + mode.displayName() + " session (" + minutes + "m)");
        eventBus.publish(DataEvents.POMODORO);
        eventBus.publish(DataEvents.ACTIVITY);
        return session;
    }

    public java.util.List<PomodoroSession> recent(int limit) {
        return repository.findRecent(Math.max(1, limit));
    }

    public long focusMinutes(LocalDateTime from, LocalDateTime to) {
        return repository.focusMinutesBetween(from, to);
    }

    public StudySession findLinkedStudySession(int pomodoroId) {
        return sessionRepository.findByPomodoroId(pomodoroId);
    }

    public void deleteSession(int id) {
        sessionRepository.deleteForPomodoro(id);
        repository.delete(id);
        activityRepository.log("pomodoro", id, "deleted", "Deleted pomodoro session #" + id);
        eventBus.publish(DataEvents.POMODORO);
        eventBus.publish(DataEvents.ACTIVITY);
    }

    private static int setting(String key, int fallback, int min, int max) {
        try {
            int value = Integer.parseInt(AppConfig.get(key, String.valueOf(fallback)).trim());
            return Math.max(min, Math.min(max, value));
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
