package com.studyworkspace.model;

public enum SubjectStatus {
    ACTIVE, ARCHIVED, COMPLETED;

    public String displayName() {
        switch (this) {
            case ACTIVE: return "Active";
            case ARCHIVED: return "Archived";
            default: return "Completed";
        }
    }
}
