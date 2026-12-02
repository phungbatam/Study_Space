package com.studyworkspace.utils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;

import com.studyworkspace.config.AppConfig;

public final class DateUtils {
    private DateUtils() {
    }

    public static String toStorage(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    public static String toStorage(LocalDate value) {
        return value == null ? null : value.toString();
    }

    public static String toStorage(LocalTime value) {
        return value == null ? null : value.toString();
    }

    public static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static LocalDate parseDate(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static LocalTime parseTime(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return LocalTime.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static String format(LocalDate date, String pattern) {
        return date == null ? "" : date.format(DateTimeFormatter.ofPattern(pattern));
    }

    public static String format(LocalDateTime dateTime, String pattern) {
        return dateTime == null ? "" : dateTime.format(DateTimeFormatter.ofPattern(pattern));
    }

    public static String time(LocalDateTime dateTime) {
        return format(dateTime, "HH:mm");
    }

    public static String timeRange(LocalDateTime start, LocalDateTime end) {
        return time(start) + " - " + time(end);
    }

    public static String friendlyDate(LocalDate date) {
        if (date == null) {
            return "";
        }
        LocalDate today = LocalDate.now();
        if (date.equals(today)) {
            return "Today";
        }
        if (date.equals(today.plusDays(1))) {
            return "Tomorrow";
        }
        if (date.equals(today.minusDays(1))) {
            return "Yesterday";
        }
        return format(date, AppConfig.getDateFormat());
    }

    public static String dueLabel(LocalDateTime due) {
        if (due == null) {
            return "No deadline";
        }
        LocalDate dueDate = due.toLocalDate();
        LocalDate today = LocalDate.now();
        if (dueDate.equals(today)) {
            return "Today " + time(due);
        }
        if (dueDate.equals(today.plusDays(1))) {
            return "Tomorrow " + time(due);
        }
        return friendlyDate(dueDate) + " " + time(due);
    }

    public static LocalTime minTime() {
        return LocalTime.of(0, 0);
    }

    public static LocalDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay();
    }

    public static LocalDateTime endOfDay(LocalDate date) {
        return date.atTime(LocalTime.MAX);
    }

    public static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public static LocalDate monthGridStart(LocalDate date) {
        LocalDate first = date.withDayOfMonth(1);
        return weekStart(first);
    }

    public static long minutesBetween(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || end.isBefore(start)) {
            return 0;
        }
        return java.time.Duration.between(start, end).toMinutes();
    }

    public static String duration(long minutes) {
        long hours = minutes / 60;
        long rest = minutes % 60;
        if (hours == 0) {
            return rest + "m";
        }
        return hours + "h " + rest + "m";
    }
}
