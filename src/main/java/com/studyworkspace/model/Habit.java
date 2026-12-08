package com.studyworkspace.model;

import java.time.LocalDateTime;

public class Habit {
    private int id;
    private String name = "";
    private String description = "";
    private String color = "#10B981";
    private String icon = "check";
    private int targetPerWeek = 7;
    private boolean archived;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int completedThisWeek;
    private int currentStreak;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description == null ? "" : description; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = (color == null || color.trim().isEmpty()) ? "#10B981" : color; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = (icon == null || icon.trim().isEmpty()) ? "check" : icon; }
    public int getTargetPerWeek() { return targetPerWeek; }
    public void setTargetPerWeek(int targetPerWeek) { this.targetPerWeek = Math.max(1, Math.min(7, targetPerWeek)); }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public int getCompletedThisWeek() { return completedThisWeek; }
    public void setCompletedThisWeek(int completedThisWeek) { this.completedThisWeek = completedThisWeek; }
    public int getCurrentStreak() { return currentStreak; }
    public void setCurrentStreak(int currentStreak) { this.currentStreak = currentStreak; }
}
