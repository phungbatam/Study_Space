package com.studyworkspace.model;

public enum Priority {
    LOW, MEDIUM, HIGH, URGENT;

    public String displayName() {
        switch (this) {
            case LOW: return "Low";
            case MEDIUM: return "Medium";
            case HIGH: return "High";
            default: return "Urgent";
        }
    }
}
