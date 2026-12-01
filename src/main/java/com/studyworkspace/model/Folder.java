package com.studyworkspace.model;

import java.time.LocalDateTime;

public class Folder {
    private int id;
    private String name = "";
    private Integer parentId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int directDocumentCount;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public Integer getParentId() { return parentId; }
    public void setParentId(Integer parentId) { this.parentId = parentId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public int getDirectDocumentCount() { return directDocumentCount; }
    public void setDirectDocumentCount(int directDocumentCount) { this.directDocumentCount = directDocumentCount; }
}
