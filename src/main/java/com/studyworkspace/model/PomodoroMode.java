package com.studyworkspace.model;

public enum PomodoroMode {
    FOCUS("Focus"),
    SHORT_BREAK("Short break"),
    LONG_BREAK("Long break");

    private final String label;

    PomodoroMode(String label) {
        this.label = label;
    }

    public String displayName() {
        return label;
    }
}
