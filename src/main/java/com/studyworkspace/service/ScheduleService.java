package com.studyworkspace.service;

import java.sql.Connection;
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
import com.studyworkspace.model.NotificationEntityType;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleException;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.SeriesEditMode;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.ScheduleRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.utils.DateUtils;

public class ScheduleService {
    private final ScheduleRepository repository;
    private final StudySessionRepository sessionRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;
    private final NotificationService notificationService;

    public ScheduleService(ScheduleRepository repository, StudySessionRepository sessionRepository,
                           ActivityRepository activityRepository, AppEventBus eventBus,
                           NotificationService notificationService) {
        this.repository = repository;
        this.sessionRepository = sessionRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
        this.notificationService = notificationService;
    }

    public List<Schedule> findAll() {
        return repository.findAll();
    }

    public Schedule findById(int id) {
        return repository.findById(id).orElseThrow(() -> new ValidationException("Schedule not found."));
    }

    public Schedule save(Schedule schedule) {
        validate(schedule);
        if (schedule.getId() == 0) {
            int id = repository.insert(schedule);
            schedule.setId(id);
            activityRepository.log("schedule", id, "created", "Created schedule " + schedule.getTitle());
        } else {
            repository.update(schedule);
            activityRepository.log("schedule", schedule.getId(), "updated", "Updated schedule " + schedule.getTitle());
        }
        syncScheduleNotifications(schedule);
        eventBus.publish(DataEvents.SCHEDULES);
        return schedule;
    }

    public void delete(int id) {
        repository.delete(id);
        notificationService.cancelEntity(NotificationEntityType.SCHEDULE, id);
        activityRepository.log("schedule", id, "deleted", "Deleted schedule #" + id);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public Schedule duplicateOccurrenceToNextDay(int scheduleId, LocalDateTime occurrenceStart) {
        Schedule source = findById(scheduleId);
        LocalDateTime selected = occurrenceStart == null ? source.getStart() : occurrenceStart;
        if (selected == null) {
            throw new ValidationException("Occurrence start is required.");
        }
        ScheduleException exception = null;
        for (ScheduleException candidate : repository.findExceptions(scheduleId)) {
            if (selected.equals(candidate.getOccurrenceStart())) {
                exception = candidate;
                break;
            }
        }
        if (exception != null && exception.isDeleted()) {
            throw new ValidationException("Cannot duplicate a deleted occurrence.");
        }
        Duration length = Duration.between(source.getStart(), source.getEnd());
        LocalDateTime start = effectiveStart(selected, exception).plusDays(1);
        LocalDateTime end = effectiveEnd(selected, exception, length).plusDays(1);
        Schedule copy = new Schedule();
        copy.setSubjectId(exception != null && exception.getOverrideSubjectId() != null
                ? exception.getOverrideSubjectId() : source.getSubjectId());
        copy.setTitle(exception != null && exception.getOverrideTitle() != null
                ? exception.getOverrideTitle() : source.getTitle());
        copy.setDescription(exception != null && exception.getOverrideDescription() != null
                ? exception.getOverrideDescription() : source.getDescription());
        copy.setNotes(exception == null ? source.getNotes() : notesFor(exception, source));
        copy.setStart(start);
        copy.setEnd(end);
        copy.setColor(exception != null && exception.getOverrideColor() != null
                ? exception.getOverrideColor() : source.getColor());
        copy.setPriority(source.getPriority());
        copy.setStatus(ScheduleStatus.UPCOMING);
        copy.setRecurrence(RecurrenceType.NONE);
        copy.setInterval(1);
        copy.setCustomDays("");
        copy.setRecurrenceEnd(null);
        copy.setTimetableId(source.getTimetableId());
        copy.setRoom(exception != null && exception.getOverrideRoom() != null
                ? exception.getOverrideRoom() : source.getRoom());
        copy.setTeacher(exception != null && exception.getOverrideTeacher() != null
                ? exception.getOverrideTeacher() : source.getTeacher());
        copy.setPeriodStart(source.getPeriodStart());
        copy.setPeriodEnd(source.getPeriodEnd());
        Schedule saved = save(copy);
        activityRepository.log("schedule", saved.getId(), "duplicated",
                "Duplicated " + saved.getTitle() + " to next day");
        return saved;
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
            ScheduleException exception = exceptions.get(DateUtils.toStorage(current));
            LocalDateTime start = effectiveStart(current, exception);
            LocalDateTime end = effectiveEnd(current, exception, length);
            if ((exception == null || !exception.isDeleted())
                    && !end.isBefore(from) && !start.isAfter(to)) {
                ScheduleOccurrence occurrence = new ScheduleOccurrence(schedule, current, start, end);
                applyOverride(occurrence, schedule, exception);
                result.add(occurrence);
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

    private void applyOverride(ScheduleOccurrence occurrence, Schedule schedule, ScheduleException exception) {
        if (exception == null) {
            if (schedule.getStatus() != null && schedule.getStatus() != ScheduleStatus.UPCOMING) {
                occurrence.setStatus(schedule.getStatus());
            }
            occurrence.setNotes(schedule.getNotes());
            return;
        }
        occurrence.setStatus(exception.getStatus());
        occurrence.setNotes(notesFor(exception, schedule));
        if (exception.getOverrideTitle() != null) {
            occurrence.setTitle(exception.getOverrideTitle());
        }
        if (exception.getOverrideDescription() != null) {
            occurrence.setDescription(exception.getOverrideDescription());
        }
        if (exception.getOverrideRoom() != null) {
            occurrence.setRoom(exception.getOverrideRoom());
        }
        if (exception.getOverrideTeacher() != null) {
            occurrence.setTeacher(exception.getOverrideTeacher());
        }
        if (exception.getOverrideColor() != null) {
            occurrence.setColor(exception.getOverrideColor());
        }
        if (exception.getOverrideSubjectId() != null) {
            occurrence.setSubjectId(exception.getOverrideSubjectId());
            if (!exception.getOverrideSubjectId().equals(schedule.getSubjectId())) {
                occurrence.setSubjectName("");
            }
        }
    }

    private static String notesFor(ScheduleException exception, Schedule schedule) {
        if (exception.getOverrideNotes() != null) {
            return exception.getOverrideNotes();
        }
        if (exception.getNotes() != null && !exception.getNotes().isEmpty()) {
            return exception.getNotes();
        }
        return schedule.getNotes();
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
            syncSession(connection, schedule, occurrenceStart, exception.getStatus(), exception);
            activityRepository.log(connection, "schedule", scheduleId, "status",
                    "Marked " + schedule.getTitle() + " as " + exception.getStatus().displayName());
        });
        syncNotifications(scheduleId);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public void setOccurrenceOverride(int scheduleId, LocalDateTime occurrenceStart, ScheduleException override) {
        if (override == null) {
            throw new ValidationException("Occurrence override is required.");
        }
        DatabaseManager.get().inTransaction(connection -> {
            Schedule schedule = repository.findById(connection, scheduleId)
                    .orElseThrow(() -> new ValidationException("Schedule not found."));
            LocalDateTime original = occurrenceStart == null ? schedule.getStart() : occurrenceStart;
            ScheduleException exception = findException(connection, scheduleId, original);
            if (override.getStatus() != null) {
                exception.setStatus(override.getStatus());
            }
            if (override.getNotes() != null) {
                exception.setNotes(override.getNotes());
            }
            exception.setOverrideSubjectId(override.getOverrideSubjectId());
            exception.setOverrideTitle(override.getOverrideTitle());
            exception.setOverrideDescription(override.getOverrideDescription());
            exception.setOverrideStart(override.getOverrideStart());
            exception.setOverrideEnd(override.getOverrideEnd());
            exception.setOverrideRoom(override.getOverrideRoom());
            exception.setOverrideTeacher(override.getOverrideTeacher());
            exception.setOverrideColor(override.getOverrideColor());
            exception.setOverrideNotes(override.getOverrideNotes());
            exception.setDeleted(false);
            validateEffectiveTimes(schedule, original, exception);
            repository.saveException(connection, exception);
            syncSession(connection, schedule, original, exception.getStatus(), exception);
            activityRepository.log(connection, "schedule", scheduleId, "override",
                    "Edited one occurrence of " + schedule.getTitle());
        });
        syncNotifications(scheduleId);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public void moveOccurrence(int scheduleId, LocalDateTime occurrenceStart, LocalDateTime start, LocalDateTime end) {
        DatabaseManager.get().inTransaction(connection -> {
            Schedule schedule = repository.findById(connection, scheduleId)
                    .orElseThrow(() -> new ValidationException("Schedule not found."));
            ScheduleException exception = findException(connection, scheduleId, occurrenceStart);
            exception.setOverrideStart(start);
            exception.setOverrideEnd(end);
            exception.setDeleted(false);
            validateEffectiveTimes(schedule, occurrenceStart, exception);
            repository.saveException(connection, exception);
            syncSession(connection, schedule, occurrenceStart, exception.getStatus(), exception);
            activityRepository.log(connection, "schedule", scheduleId, "moved",
                    "Moved one occurrence of " + schedule.getTitle());
        });
        syncNotifications(scheduleId);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    public Schedule editSeries(Schedule updated, int scheduleId, LocalDateTime occurrenceStart,
                               SeriesEditMode mode, boolean confirmHistory) {
        validate(updated);
        Schedule original = findById(scheduleId);
        SeriesEditMode effectiveMode = mode == null ? SeriesEditMode.THIS_AND_FUTURE : mode;
        LocalDateTime splitAt = occurrenceStart == null ? original.getStart() : occurrenceStart;
        if (effectiveMode == SeriesEditMode.THIS_OCCURRENCE) {
            ScheduleException override = new ScheduleException();
            override.setStatus(updated.getStatus());
            override.setNotes(updated.getNotes());
            override.setOverrideSubjectId(updated.getSubjectId());
            override.setOverrideTitle(updated.getTitle());
            override.setOverrideDescription(updated.getDescription());
            override.setOverrideStart(updated.getStart());
            override.setOverrideEnd(updated.getEnd());
            override.setOverrideRoom(updated.getRoom());
            override.setOverrideTeacher(updated.getTeacher());
            override.setOverrideColor(updated.getColor());
            override.setOverrideNotes(updated.getNotes());
            setOccurrenceOverride(scheduleId, splitAt, override);
            return findById(scheduleId);
        }
        if (effectiveMode == SeriesEditMode.ENTIRE_SERIES) {
            if (!confirmHistory) {
                throw new ValidationException("Editing the entire series requires explicit confirmation.");
            }
            return updateEntireSeries(updated, original);
        }
        if (!splitAt.isAfter(original.getStart())) {
            return updateEntireSeries(updated, original);
        }
        return splitSeries(updated, original, splitAt);
    }

    private Schedule updateEntireSeries(Schedule updated, Schedule original) {
        updated.setId(original.getId());
        updated.setCreatedAt(original.getCreatedAt());
        repository.update(updated);
        activityRepository.log("schedule", original.getId(), "updated", "Updated entire series " + updated.getTitle());
        syncScheduleNotifications(updated);
        eventBus.publish(DataEvents.SCHEDULES);
        return updated;
    }

    private Schedule splitSeries(Schedule updated, Schedule original, LocalDateTime splitAt) {
        final LocalDateTime newStart = updated.getStart() == null ? splitAt : updated.getStart();
        if (newStart.toLocalDate().isBefore(splitAt.toLocalDate())) {
            throw new ValidationException("The split start cannot be before the selected occurrence.");
        }
        final Schedule next = copyForSplit(updated, original, newStart);
        final LocalDate cutoff = splitAt.toLocalDate();
        DatabaseManager.get().inTransaction(connection -> {
            Schedule current = repository.findById(connection, original.getId())
                    .orElseThrow(() -> new ValidationException("Schedule not found."));
            current.setRecurrenceEnd(cutoff.minusDays(1));
            repository.update(connection, current);
            int nextId = repository.insert(connection, next);
            if (nextId == 0) {
                throw new ValidationException("Could not create the future series.");
            }
            next.setId(nextId);
            Duration shift = Duration.between(splitAt, newStart);
            for (ScheduleException exception : repository.findExceptions(connection, current.getId())) {
                if (exception.getOccurrenceStart().isBefore(splitAt)) {
                    continue;
                }
                if (!exception.getOccurrenceStart().equals(splitAt)) {
                    ScheduleException copy = copyException(exception, nextId,
                            exception.getOccurrenceStart().plus(shift));
                    repository.saveException(connection, copy);
                }
                repository.deleteException(connection, current.getId(), exception.getOccurrenceStart());
            }
            activityRepository.log(connection, "schedule", current.getId(), "split",
                    "Split series at " + splitAt);
            activityRepository.log(connection, "schedule", nextId, "created",
                    "Created future series " + next.getTitle());
        });
        syncScheduleNotifications(findById(original.getId()));
        syncScheduleNotifications(findById(next.getId()));
        eventBus.publish(DataEvents.SCHEDULES);
        return findById(next.getId());
    }

    private static Schedule copyForSplit(Schedule updated, Schedule original, LocalDateTime newStart) {
        Duration fallback = Duration.between(original.getStart(), original.getEnd());
        Schedule next = new Schedule();
        next.setSubjectId(updated.getSubjectId());
        next.setTitle(updated.getTitle());
        next.setDescription(updated.getDescription());
        next.setNotes(updated.getNotes());
        next.setStart(newStart);
        next.setEnd(updated.getEnd() == null ? newStart.plus(fallback) : updated.getEnd());
        next.setColor(updated.getColor());
        next.setPriority(updated.getPriority());
        next.setStatus(updated.getStatus());
        next.setRecurrence(updated.getRecurrence());
        next.setInterval(updated.getInterval());
        next.setCustomDays(updated.getCustomDays());
        next.setRecurrenceEnd(updated.getRecurrenceEnd());
        next.setTimetableId(updated.getTimetableId());
        next.setRoom(updated.getRoom());
        next.setTeacher(updated.getTeacher());
        next.setPeriodStart(updated.getPeriodStart());
        next.setPeriodEnd(updated.getPeriodEnd());
        return next;
    }

    private static ScheduleException copyException(ScheduleException source, int scheduleId, LocalDateTime occurrenceStart) {
        ScheduleException copy = new ScheduleException();
        copy.setScheduleId(scheduleId);
        copy.setOccurrenceStart(occurrenceStart);
        copy.setStatus(source.getStatus());
        copy.setNotes(source.getNotes());
        copy.setDeleted(source.isDeleted());
        copy.setOverrideSubjectId(source.getOverrideSubjectId());
        copy.setOverrideTitle(source.getOverrideTitle());
        copy.setOverrideDescription(source.getOverrideDescription());
        copy.setOverrideStart(source.getOverrideStart());
        copy.setOverrideEnd(source.getOverrideEnd());
        copy.setOverrideRoom(source.getOverrideRoom());
        copy.setOverrideTeacher(source.getOverrideTeacher());
        copy.setOverrideColor(source.getOverrideColor());
        copy.setOverrideNotes(source.getOverrideNotes());
        return copy;
    }

    public void clearOccurrence(int scheduleId, LocalDateTime occurrenceStart) {
        DatabaseManager.get().inTransaction(connection -> {
            Schedule schedule = repository.findById(connection, scheduleId)
                    .orElseThrow(() -> new ValidationException("Schedule not found."));
            repository.deleteException(connection, scheduleId, occurrenceStart);
            syncSession(connection, schedule, occurrenceStart, schedule.getStatus(), null);
            activityRepository.log(connection, "schedule", scheduleId, "status",
                    "Reset one occurrence of " + schedule.getTitle());
        });
        syncNotifications(scheduleId);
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
        syncNotifications(scheduleId);
        eventBus.publish(DataEvents.SCHEDULES);
    }

    private void syncSession(Connection connection, Schedule schedule, LocalDateTime occurrenceStart,
                             ScheduleStatus status, ScheduleException exception) throws java.sql.SQLException {
        sessionRepository.deleteForOccurrence(connection, schedule.getId(), occurrenceStart);
        if (status != ScheduleStatus.COMPLETED) {
            return;
        }
        Duration length = Duration.between(schedule.getStart(), schedule.getEnd());
        LocalDateTime start = effectiveStart(occurrenceStart, exception);
        LocalDateTime end = effectiveEnd(occurrenceStart, exception, length);
        com.studyworkspace.model.StudySession session = new com.studyworkspace.model.StudySession();
        session.setScheduleId(schedule.getId());
        session.setSubjectId(schedule.getSubjectId());
        session.setOccurrenceStart(occurrenceStart);
        session.setStart(start);
        session.setEnd(end);
        session.setDurationMinutes((int) Duration.between(start, end).toMinutes());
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

    private ScheduleException findException(Connection connection, int scheduleId, LocalDateTime occurrenceStart)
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

    private void syncNotifications(int scheduleId) {
        Schedule schedule = repository.findById(scheduleId).orElse(null);
        if (schedule != null) {
            syncScheduleNotifications(schedule);
        }
    }

    private void syncScheduleNotifications(Schedule schedule) {
        LocalDateTime now = LocalDateTime.now();
        List<ScheduleOccurrence> upcoming = expand(schedule,
                now.minusMinutes(notificationService.graceMinutes()), now.plusDays(90));
        notificationService.syncSchedule(schedule, upcoming);
    }

    private static LocalDateTime effectiveStart(LocalDateTime occurrenceStart, ScheduleException exception) {
        if (exception != null && exception.getOverrideStart() != null) {
            return exception.getOverrideStart();
        }
        return occurrenceStart;
    }

    private static LocalDateTime effectiveEnd(LocalDateTime occurrenceStart, ScheduleException exception, Duration length) {
        if (exception != null && exception.getOverrideEnd() != null) {
            return exception.getOverrideEnd();
        }
        if (exception != null && exception.getOverrideStart() != null) {
            return exception.getOverrideStart().plus(length);
        }
        return occurrenceStart.plus(length);
    }

    private static void validateEffectiveTimes(Schedule schedule, LocalDateTime occurrenceStart,
                                               ScheduleException exception) {
        Duration length = Duration.between(schedule.getStart(), schedule.getEnd());
        LocalDateTime start = effectiveStart(occurrenceStart, exception);
        LocalDateTime end = effectiveEnd(occurrenceStart, exception, length);
        if (!end.isAfter(start)) {
            throw new ValidationException("Occurrence end time must be after its start time.");
        }
    }

    private static void validate(Schedule schedule) {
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
    }
}
