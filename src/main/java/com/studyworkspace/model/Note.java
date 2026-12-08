package com.studyworkspace.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Note {
    private int id;
    private String title = "";
    private String content = "";
    private Integer subjectId;
    private String subjectName;
    private boolean pinned;
    private String color = "#6366F1";
    private Integer parentNoteId;
    private String icon = "file";
    private final java.util.List<com.studyworkspace.model.Tag> tags = new java.util.ArrayList<com.studyworkspace.model.Tag>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title == null ? "" : title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content == null ? "" : content; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }
    public boolean isPinned() { return pinned; }
    public void setPinned(boolean pinned) { this.pinned = pinned; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = (color == null || color.trim().isEmpty()) ? "#6366F1" : color; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Integer getParentNoteId() { return parentNoteId; }
    public void setParentNoteId(Integer parentNoteId) { this.parentNoteId = parentNoteId; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = (icon == null || icon.trim().isEmpty()) ? "file" : icon.trim(); }
    public java.util.List<com.studyworkspace.model.Tag> getTags() { return tags; }
    public String tagLabel() {
        StringBuilder sb = new StringBuilder();
        for (com.studyworkspace.model.Tag t : tags) { if (sb.length() > 0) sb.append(", "); sb.append(t.getName()); }
        return sb.toString();
    }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String preview() {
        String text = content.replace('\n', ' ').trim();
        return text.length() > 120 ? text.substring(0, 117) + "..." : text;
    }
}
