package com.studyworkspace.utils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

import com.studyworkspace.model.RecurrenceType;

public final class RecurrenceUtils {
    private RecurrenceUtils() {
    }

    public static LocalDateTime next(LocalDateTime current, RecurrenceType recurrence, int interval,
                                     String customDays) {
        if (current == null || recurrence == null || recurrence == RecurrenceType.NONE) {
            return null;
        }
        int step = Math.max(1, interval);
        switch (recurrence) {
            case DAILY:
                return current.plusDays(step);
            case WEEKLY:
                return current.plusWeeks(step);
            case MONTHLY:
                return current.plusMonths(step);
            case CUSTOM:
                Set<Integer> days = parseDays(customDays);
                if (days.isEmpty()) {
                    return current.plusWeeks(step);
                }
                LocalDate anchor = current.toLocalDate().with(DayOfWeek.MONDAY);
                for (int i = 1; i <= step * 7 * 2; i++) {
                    LocalDate candidate = current.toLocalDate().plusDays(i);
                    if (!days.contains(Integer.valueOf(candidate.getDayOfWeek().getValue()))) {
                        continue;
                    }
                    LocalDate week = candidate.with(DayOfWeek.MONDAY);
                    long weekIndex = ChronoUnit.WEEKS.between(anchor, week);
                    if (weekIndex % step == 0) {
                        return candidate.atTime(current.toLocalTime());
                    }
                }
                return null;
            default:
                return null;
        }
    }

    private static Set<Integer> parseDays(String value) {
        Set<Integer> days = new HashSet<Integer>();
        if (value == null || value.trim().isEmpty()) {
            return days;
        }
        for (String part : value.split(",")) {
            try {
                int day = Integer.parseInt(part.trim());
                if (day >= 1 && day <= 7) {
                    days.add(Integer.valueOf(day));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return days;
    }
}
