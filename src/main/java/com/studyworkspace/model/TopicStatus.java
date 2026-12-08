package com.studyworkspace.model;

public enum TopicStatus {
    NOT_STARTED, IN_PROGRESS, COMPLETED;

    public String displayName() {
        switch (this) {
            case NOT_STARTED: return "Not started";
            case IN_PROGRESS: return "In progress";
            default: return "Completed";
        }
    }

    public boolean isCompleted() {
        return this == COMPLETED;
    }
}
