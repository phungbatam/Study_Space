package com.studyworkspace.service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleException;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.ScheduleRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.utils.DateUtils;

public class ScheduleService {
    private final ScheduleRepository repository;
    private final StudySessionRepository sessionRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public ScheduleService(ScheduleRepository repository, StudySessionRepository sessionRepository,
                           ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.sessionRepository = sessionRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public List<Schedule> findAll() {
        return repository.findAll();
    }

    public Schedule findById(int id) {
        return repository.findById(id).orElseThrow(() -> new ValidationException("Schedule not found."));
    }

    public Schedule save(Schedule schedule) {
        if (schedule.getTitle().isEmpty()) {
            throw new ValidationException("Schedule title is required.");
        }
        if (schedule.getStart() == null || schedule.getEnd() == null) {
            throw new ValidationException("Start and end time are required.");
        }
        if (!schedule.getEnd().isAfter(schedule.getStart())) {
            throw new ValidationException("End time must be after start time.");
        }
        if (schedule.getRecurrenceEnd() != null && schedule.getRecurrenceEnd().isBefore(schedule.getStart().toLocalDate())) {
            throw new ValidationException("Recurrence end date cannot be before the first session.");
        }
        if (schedule.getId() == 0) {
            int id = repository.insert(schedule);
            schedule.setId(id);
            activityRepository.log("schedule", id, "created", "Created schedule " + schedule.getTitle());
        } else {
            repository.update(schedule);
            activityRepository.log("schedule", schedule.getId(), "updated", "Updated schedule " + schedule.getTitle());
        }
        eventBus.publish(DataEvents.SCHEDULES);
        return schedule;
    }

    public void delete(int id) {
        repository.delete(id);
        activityRepository.log("schedule", id, "deleted", "Deleted schedule #" + id);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public List<ScheduleOccurrence> occurrencesBetween(LocalDateTime from, LocalDateTime to) {
        List<ScheduleOccurrence> result = new ArrayList<ScheduleOccurrence>();
        for (Schedule schedule : repository.findAll()) {
            result.addAll(expand(schedule, from, to));
        }
        Collections.sort(result, Comparator.comparing(ScheduleOccurrence::getStart));
        return result;
    }

    public List<ScheduleOccurrence> occurrencesForDate(LocalDate date) {
        return occurrencesBetween(DateUtils.startOfDay(date), DateUtils.endOfDay(date));
    }

    private List<ScheduleOccurrence> expand(Schedule schedule, LocalDateTime from, LocalDateTime to) {
        List<ScheduleOccurrence> result = new ArrayList<ScheduleOccurrence>();
        Map<String, ScheduleException> exceptions = new HashMap<String, ScheduleException>();
        for (ScheduleException exception : repository.findExceptions(schedule.getId())) {
            exceptions.put(DateUtils.toStorage(exception.getOccurrenceStart()), exception);
        }
        Duration length = Duration.between(schedule.getStart(), schedule.getEnd());
        LocalDateTime current = schedule.getStart();
        int guard = 0;
        while (current != null && !current.isAfter(to) && guard++ < 1000) {
            LocalDateTime end = current.plus(length);
            if (!end.isBefore(from)) {
                ScheduleOccurrence occurrence = new ScheduleOccurrence(schedule, current, end);
                ScheduleException exception = exceptions.get(DateUtils.toStorage(current));
                if (exception == null || !exception.isDeleted()) {
                    if (exception != null) {
                        occurrence.setStatus(exception.getStatus());
                        occurrence.setNotes(exception.getNotes());
                    } else {
                        if (schedule.getStatus() != null && schedule.getStatus() != ScheduleStatus.UPCOMING) {
                            occurrence.setStatus(schedule.getStatus());
                        }
                        occurrence.setNotes(schedule.getNotes());
                    }
                    result.add(occurrence);
                }
            }
            if (schedule.getRecurrence() == RecurrenceType.NONE) {
                break;
            }
            LocalDateTime next = nextOccurrence(current, schedule);
            if (next == null || (schedule.getRecurrenceEnd() != null && next.toLocalDate().isAfter(schedule.getRecurrenceEnd()))) {
                break;
            }
            current = next;
        }
        return result;
    }

    private LocalDateTime nextOccurrence(LocalDateTime current, Schedule schedule) {
        int step = Math.max(1, schedule.getInterval());
        switch (schedule.getRecurrence()) {
            case DAILY:
                return current.plusDays(step);
            case WEEKLY:
                return current.plusWeeks(step);
            case MONTHLY:
                return current.plusMonths(step);
            case CUSTOM:
                Set<Integer> days = parseDays(schedule.getCustomDays());
                if (days.isEmpty()) {
                    return current.plusWeeks(step);
                }
                LocalDate anchor = schedule.getStart() == null
                        ? current.toLocalDate().with(DayOfWeek.MONDAY)
                        : schedule.getStart().toLocalDate().with(DayOfWeek.MONDAY);
                LocalDate date = current.toLocalDate();
                for (int i = 1; i <= step * 7 * 2; i++) {
                    LocalDate candidate = date.plusDays(i);
                    if (!days.contains(candidate.getDayOfWeek().getValue())) {
                        continue;
                    }
                    LocalDate week = candidate.with(DayOfWeek.MONDAY);
                    long weekIndex = java.time.temporal.ChronoUnit.WEEKS.between(anchor, week);
                    if (weekIndex >= 0 && weekIndex % step == 0) {
                        return candidate.atTime(current.toLocalTime());
                    }
                }
                return null;
            default:
                return null;
        }
    }

    private Set<Integer> parseDays(String value) {
        Set<Integer> days = new HashSet<Integer>();
        if (value == null || value.isEmpty()) {
            return days;
        }
        for (String part : value.split(",")) {
            try {
                int day = Integer.parseInt(part.trim());
                if (day >= 1 && day <= 7) {
                    days.add(day);
                }
            } catch (NumberFormatException ignored) {
                // Ignore invalid custom day tokens entered by the user.
            }
        }
        return days;
    }

    public void setOccurrenceStatus(int scheduleId, LocalDateTime occurrenceStart, ScheduleStatus status) {
        setOccurrenceDetails(scheduleId, occurrenceStart, status, null);
    }

    public void setOccurrenceDetails(int scheduleId, LocalDateTime occurrenceStart, ScheduleStatus status, String notes) {
        DatabaseManager.get().inTransaction(connection -> {
            Schedule schedule = repository.findById(connection, scheduleId)
                    .orElseThrow(() -> new ValidationException("Schedule not found."));
            ScheduleException exception = findException(connection, scheduleId, occurrenceStart);
            exception.setStatus(status == null ? ScheduleStatus.UPCOMING : status);
            if (notes != null) {
                exception.setNotes(notes);
            }
            exception.setDeleted(false);
            repository.saveException(connection, exception);
            syncSession(connection, schedule, occurrenceStart, exception.getStatus());
            activityRepository.log(connection, "schedule", scheduleId, "status",
                    "Marked " + schedule.getTitle() + " as " + exception.getStatus().displayName());
        });
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public void clearOccurrence(int scheduleId, LocalDateTime occurrenceStart) {
        DatabaseManager.get().inTransaction(connection -> {
            Schedule schedule = repository.findById(connection, scheduleId)
                    .orElseThrow(() -> new ValidationException("Schedule not found."));
            repository.deleteException(connection, scheduleId, occurrenceStart);
            LocalDateTime end = occurrenceStart.plus(Duration.between(schedule.getStart(), schedule.getEnd()));
            syncSession(connection, schedule, occurrenceStart, ScheduleStatus.resolve(occurrenceStart, end));
            activityRepository.log(connection, "schedule", scheduleId, "status",
                    "Reset one occurrence of " + schedule.getTitle());
        });
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public void deleteOccurrence(int scheduleId, LocalDateTime occurrenceStart) {
        DatabaseManager.get().inTransaction(connection -> {
            ScheduleException exception = findException(connection, scheduleId, occurrenceStart);
            exception.setDeleted(true);
            exception.setStatus(ScheduleStatus.CANCELLED);
            repository.saveException(connection, exception);
            sessionRepository.deleteForOccurrence(connection, scheduleId, occurrenceStart);
            activityRepository.log(connection, "schedule", scheduleId, "deleted", "Deleted one occurrence");
        });
        eventBus.publish(DataEvents.SCHEDULES);
    }

    private void syncSession(java.sql.Connection connection, Schedule schedule, LocalDateTime occurrenceStart,
                             ScheduleStatus status) throws java.sql.SQLException {
        sessionRepository.deleteForOccurrence(connection, schedule.getId(), occurrenceStart);
        if (status != ScheduleStatus.COMPLETED) {
            return;
        }
        com.studyworkspace.model.StudySession session = new com.studyworkspace.model.StudySession();
        session.setScheduleId(schedule.getId());
        session.setSubjectId(schedule.getSubjectId());
        session.setOccurrenceStart(occurrenceStart);
        session.setStart(occurrenceStart);
        session.setEnd(occurrenceStart.plus(Duration.between(schedule.getStart(), schedule.getEnd())));
        session.setDurationMinutes((int) Duration.between(schedule.getStart(), schedule.getEnd()).toMinutes());
        session.setNotes("Completed from schedule: " + schedule.getTitle());
        sessionRepository.insert(connection, session);
    }

    public String customDaySummary(String customDays) {
        StringBuilder builder = new StringBuilder();
        for (Integer day : parseDays(customDays)) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(DayOfWeek.of(day).name().substring(0, 3));
        }
        return builder.toString();
    }

    private ScheduleException findException(java.sql.Connection connection, int scheduleId, LocalDateTime occurrenceStart)
            throws java.sql.SQLException {
        for (ScheduleException exception : repository.findExceptions(connection, scheduleId)) {
            if (occurrenceStart.equals(exception.getOccurrenceStart())) {
                return exception;
            }
        }
        ScheduleException exception = new ScheduleException();
        exception.setScheduleId(scheduleId);
        exception.setOccurrenceStart(occurrenceStart);
        exception.setStatus(ScheduleStatus.UPCOMING);
        return exception;
    }
}
