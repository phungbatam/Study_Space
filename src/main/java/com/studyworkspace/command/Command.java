package com.studyworkspace.command;

import java.util.function.BooleanSupplier;

public final class Command {
    private final String id;
    private final String title;
    private final String category;
    private final String description;
    private final String keywords;
    private final Runnable action;
    private final BooleanSupplier enabled;
    private final String defaultChord;

    public Command(String id, String title, String category, String description, String keywords,
            String defaultChord, Runnable action) {
        this(id, title, category, description, keywords, defaultChord, action, null);
    }

    public Command(String id, String title, String category, String description, String keywords,
            String defaultChord, Runnable action, BooleanSupplier enabled) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Command id is required.");
        }
        if (action == null) {
            throw new IllegalArgumentException("Command action is required.");
        }
        this.id = id.trim();
        this.title = title == null || title.trim().isEmpty() ? id : title;
        this.category = category == null || category.trim().isEmpty() ? "General" : category;
        this.description = description == null ? "" : description;
        this.keywords = keywords == null ? "" : keywords;
        this.defaultChord = defaultChord == null ? "" : defaultChord;
        this.action = action;
        this.enabled = enabled;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String category() {
        return category;
    }

    public String description() {
        return description;
    }

    public String keywords() {
        return keywords;
    }

    public String defaultChord() {
        return defaultChord;
    }

    public boolean isEnabled() {
        return enabled == null || enabled.getAsBoolean();
    }

    public void run() {
        if (isEnabled()) {
            action.run();
        }
    }
}
