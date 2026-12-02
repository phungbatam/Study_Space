package com.studyworkspace.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.model.Timetable;
import com.studyworkspace.model.TimetablePeriod;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.TimetablePeriodRepository;
import com.studyworkspace.repository.TimetableRepository;

public class TimetableService {
    private final TimetableRepository repository;
    private final TimetablePeriodRepository periodRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public TimetableService(TimetableRepository repository, TimetablePeriodRepository periodRepository,
                            ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.periodRepository = periodRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public List<Timetable> findAll() {
        return repository.findAll();
    }

    public Timetable findById(int id) {
        return repository.findById(id).orElseThrow(() -> new ValidationException("Timetable not found."));
    }

    public Optional<Timetable> findActive() {
        return repository.findActive();
    }

    public Timetable save(Timetable timetable) {
        validate(timetable);
        final boolean activate = timetable.isActive();
        DatabaseManager.get().inTransaction(connection -> {
            if (activate) {
                repository.deactivateAll(connection);
            }
            if (timetable.getId() == 0) {
                int id = repository.insert(connection, timetable);
                if (id == 0) {
                    throw new ValidationException("Could not create timetable.");
                }
                timetable.setId(id);
                activityRepository.log(connection, "timetable", id, "created",
                        "Created timetable " + timetable.getName());
            } else {
                repository.update(connection, timetable);
                activityRepository.log(connection, "timetable", timetable.getId(), "updated",
                        "Updated timetable " + timetable.getName());
            }
        });
        eventBus.publish(DataEvents.TIMETABLES);
        return timetable;
    }

    public void activate(int id) {
        DatabaseManager.get().inTransaction(connection -> {
            repository.activate(connection, id);
            activityRepository.log(connection, "timetable", id, "activated", "Activated timetable #" + id);
        });
        eventBus.publish(DataEvents.TIMETABLES);
    }

    public void delete(int id) {
        DatabaseManager.get().inTransaction(connection -> {
            repository.delete(connection, id);
            activityRepository.log(connection, "timetable", id, "deleted",
                    "Deleted timetable #" + id + "; linked schedules were kept and unlinked");
        });
        eventBus.publish(DataEvents.TIMETABLES);
    }

    public List<TimetablePeriod> periods(int timetableId) {
        return periodRepository.findByTimetable(timetableId);
    }

    public TimetablePeriod savePeriod(TimetablePeriod period) {
        validatePeriod(period);
        DatabaseManager.get().inTransaction(connection -> {
            if (!repository.findById(connection, period.getTimetableId()).isPresent()) {
                throw new ValidationException("Timetable not found.");
            }
            ensureUniquePosition(connection, period);
            if (period.getId() == 0) {
                int id = periodRepository.insert(connection, period);
                if (id == 0) {
                    throw new ValidationException("Could not create timetable period.");
                }
                period.setId(id);
                activityRepository.log(connection, "timetable", period.getTimetableId(), "period-created",
                        "Added period " + period.getPosition());
            } else {
                periodRepository.update(connection, period);
                activityRepository.log(connection, "timetable", period.getTimetableId(), "period-updated",
                        "Updated period " + period.getPosition());
            }
        });
        eventBus.publish(DataEvents.TIMETABLES);
        return period;
    }

    public void replacePeriods(int timetableId, List<TimetablePeriod> periods) {
        final List<TimetablePeriod> values = periods == null
                ? new ArrayList<TimetablePeriod>() : new ArrayList<TimetablePeriod>(periods);
        Set<Integer> positions = new HashSet<Integer>();
        for (TimetablePeriod period : values) {
            period.setTimetableId(timetableId);
            validatePeriod(period);
            if (!positions.add(Integer.valueOf(period.getPosition()))) {
                throw new ValidationException("Period position " + period.getPosition() + " is duplicated.");
            }
        }
        DatabaseManager.get().inTransaction(connection -> {
            if (!repository.findById(connection, timetableId).isPresent()) {
                throw new ValidationException("Timetable not found.");
            }
            periodRepository.deleteForTimetable(connection, timetableId);
            for (TimetablePeriod period : values) {
                period.setId(periodRepository.insert(connection, period));
            }
            activityRepository.log(connection, "timetable", timetableId, "periods",
                    "Replaced timetable periods (" + values.size() + ")");
        });
        eventBus.publish(DataEvents.TIMETABLES);
    }

    public void deletePeriod(int id) {
        DatabaseManager.get().inTransaction(connection -> {
            TimetablePeriod period = periodRepository.findById(connection, id)
                    .orElseThrow(() -> new ValidationException("Timetable period not found."));
            periodRepository.delete(connection, id);
            activityRepository.log(connection, "timetable", period.getTimetableId(), "period-deleted",
                    "Deleted period " + period.getPosition());
        });
        eventBus.publish(DataEvents.TIMETABLES);
    }

    private void validate(Timetable timetable) {
        if (timetable == null) {
            throw new ValidationException("Timetable is required.");
        }
        if (timetable.getName() == null || timetable.getName().isEmpty()) {
            throw new ValidationException("Timetable name is required.");
        }
        if (timetable.getStartDate() == null || timetable.getEndDate() == null) {
            throw new ValidationException("Timetable start and end dates are required.");
        }
        if (timetable.getEndDate().isBefore(timetable.getStartDate())) {
            throw new ValidationException("Timetable end date cannot be before its start date.");
        }
    }

    private static void validatePeriod(TimetablePeriod period) {
        if (period == null) {
            throw new ValidationException("Timetable period is required.");
        }
        if (period.getTimetableId() <= 0) {
            throw new ValidationException("Timetable is required.");
        }
        if (period.getPosition() <= 0) {
            throw new ValidationException("Period position must be positive.");
        }
        if (period.getStartTime() == null || period.getEndTime() == null) {
            throw new ValidationException("Period start and end times are required.");
        }
        if (!period.getEndTime().isAfter(period.getStartTime())) {
            throw new ValidationException("Period end time must be after its start time.");
        }
    }

    private void ensureUniquePosition(java.sql.Connection connection, TimetablePeriod period) throws java.sql.SQLException {
        for (TimetablePeriod existing : periodRepository.findByTimetable(connection, period.getTimetableId())) {
            if (existing.getId() != period.getId() && existing.getPosition() == period.getPosition()) {
                throw new ValidationException("Period position " + period.getPosition() + " already exists.");
            }
        }
    }
}
