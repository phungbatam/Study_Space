package com.studyworkspace.model;

public enum TaskStatus {
    NOT_STARTED, IN_PROGRESS, COMPLETED, CANCELLED;

    public String displayName() {
        switch (this) {
            case NOT_STARTED: return "Not Started";
            case IN_PROGRESS: return "In Progress";
            case COMPLETED: return "Completed";
            default: return "Cancelled";
        }
    }
}
