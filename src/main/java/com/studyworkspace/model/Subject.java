package com.studyworkspace.model;

import java.time.LocalDate;

public class Subject {
    private int id;
    private String name = "";
    private String description = "";
    private String color = "#6366F1";
    private LocalDate startDate;
    private String goal = "";
    private String notes = "";
    private String teacher = "";
    private String icon = "book";
    private String objectives = "";
    private LocalDate targetDate;
    private SubjectStatus status = SubjectStatus.ACTIVE;
    private int sortOrder;
    private String createdAt;
    private String updatedAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = value(description); }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color == null || color.isEmpty() ? "#6366F1" : color; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public String getGoal() { return goal; }
    public void setGoal(String goal) { this.goal = value(goal); }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = value(notes); }
    public String getTeacher() { return teacher; }
    public void setTeacher(String teacher) { this.teacher = value(teacher); }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon == null || icon.trim().isEmpty() ? "book" : icon.trim(); }
    public String getObjectives() { return objectives; }
    public void setObjectives(String objectives) { this.objectives = value(objectives); }
    public LocalDate getTargetDate() { return targetDate; }
    public void setTargetDate(LocalDate targetDate) { this.targetDate = targetDate; }
    public SubjectStatus getStatus() { return status; }
    public void setStatus(SubjectStatus status) {
        this.status = status == null ? SubjectStatus.ACTIVE : status;
    }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    private static String value(String text) { return text == null ? "" : text; }
}
