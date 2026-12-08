package com.studyworkspace.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.Habit;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.HabitRepository;

public class HabitService {
    private final HabitRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public HabitService(HabitRepository repository, ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public List<Habit> findAll(boolean includeArchived) {
        List<Habit> habits = repository.findAll(includeArchived);
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        for (Habit h : habits) {
            h.setCompletedThisWeek(repository.countCompletedBetween(h.getId(), weekStart, weekEnd));
            h.setCurrentStreak(computeStreak(h.getId(), today));
        }
        return habits;
    }

    public Habit findById(int id) {
        return repository.findById(id).orElseThrow(() -> new ValidationException("Habit not found."));
    }

    public Habit save(Habit habit) {
        if (habit.getName().trim().isEmpty()) {
            throw new ValidationException("Habit name is required.");
        }
        if (habit.getId() == 0) {
            int id = repository.insert(habit);
            habit.setId(id);
            activityRepository.log("habit", id, "created", "Created habit " + habit.getName());
        } else {
            repository.update(habit);
            activityRepository.log("habit", habit.getId(), "updated", "Updated habit " + habit.getName());
        }
        eventBus.publish(DataEvents.HABITS);
        return habit;
    }

    public void delete(int id) {
        repository.delete(id);
        activityRepository.log("habit", id, "deleted", "Deleted habit #" + id);
        eventBus.publish(DataEvents.HABITS);
    }

    public boolean isCompleted(int habitId, LocalDate date) {
        return repository.isCompleted(habitId, date);
    }

    public void toggle(int habitId, LocalDate date) {
        boolean done = repository.isCompleted(habitId, date);
        repository.setCompleted(habitId, date, !done);
        eventBus.publish(DataEvents.HABITS);
    }

    public void setCompleted(int habitId, LocalDate date, boolean completed) {
        repository.setCompleted(habitId, date, completed);
        eventBus.publish(DataEvents.HABITS);
    }

    public int completedThisWeek(int habitId) {
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return repository.countCompletedBetween(habitId, weekStart, weekStart.plusDays(6));
    }

    private int computeStreak(int habitId, LocalDate today) {
        int streak = 0;
        LocalDate cursor = today;
        // allow streak to count from yesterday if today not done yet
        if (!repository.isCompleted(habitId, cursor)) {
            cursor = cursor.minusDays(1);
        }
        while (repository.isCompleted(habitId, cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
            if (streak > 3660) break;
        }
        return streak;
    }
}
