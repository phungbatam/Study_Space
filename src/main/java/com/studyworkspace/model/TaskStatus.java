package com.studyworkspace.model;

public enum TaskStatus {
    BACKLOG, NOT_STARTED, IN_PROGRESS, COMPLETED, CANCELLED;

    public String displayName() {
        switch (this) {
            case BACKLOG: return "Backlog";
            case NOT_STARTED: return "Todo";
            case IN_PROGRESS: return "In Progress";
            case COMPLETED: return "Completed";
            default: return "Cancelled";
        }
    }

    public boolean isOpen() {
        return this != COMPLETED && this != CANCELLED;
    }
}
