package com.studyworkspace.model;

public enum ReminderStatus {
    PENDING("Pending"),
    SENT("Sent"),
    SNOOZED("Snoozed"),
    DISMISSED("Dismissed");

    private final String label;

    ReminderStatus(String label) {
        this.label = label;
    }

    public String displayName() {
        return label;
    }
}
