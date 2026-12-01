package com.studyworkspace.model;

public enum RecurrenceType {
    NONE, DAILY, WEEKLY, MONTHLY, CUSTOM;

    public String displayName() {
        switch (this) {
            case NONE: return "Does not repeat";
            case DAILY: return "Daily";
            case WEEKLY: return "Weekly";
            case MONTHLY: return "Monthly";
            default: return "Custom days";
        }
    }
}
