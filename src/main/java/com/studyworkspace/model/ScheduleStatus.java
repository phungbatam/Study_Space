package com.studyworkspace.model;

import java.time.LocalDateTime;

public enum ScheduleStatus {
    UPCOMING, IN_PROGRESS, COMPLETED, CANCELLED;

    public static ScheduleStatus resolve(LocalDateTime start, LocalDateTime end) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(start)) {
            return UPCOMING;
        }
        if (now.isAfter(end)) {
            return COMPLETED;
        }
        return IN_PROGRESS;
    }

    public String displayName() {
        switch (this) {
            case UPCOMING: return "Upcoming";
            case IN_PROGRESS: return "In Progress";
            case COMPLETED: return "Completed";
            default: return "Cancelled";
        }
    }
}
