package com.studyworkspace.model;

public enum GoalStatus {
    ACTIVE, COMPLETED, PAUSED, CANCELLED;

    public String displayName() {
        switch (this) {
            case ACTIVE: return "Active";
            case COMPLETED: return "Completed";
            case PAUSED: return "Paused";
            default: return "Cancelled";
        }
    }
}
