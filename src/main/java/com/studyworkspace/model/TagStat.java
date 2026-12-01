package com.studyworkspace.model;

public class TagStat {
    private int tagId;
    private String name = "";
    private String color = "#6366F1";
    private int items;
    private int taskCount;
    private int documentCount;
    private int studyMinutes;

    public int getTagId() { return tagId; }
    public void setTagId(int tagId) { this.tagId = tagId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color == null ? "#6366F1" : color; }
    public int getItems() { return items; }
    public void setItems(int items) { this.items = Math.max(0, items); }
    public int getTaskCount() { return taskCount; }
    public void setTaskCount(int taskCount) { this.taskCount = Math.max(0, taskCount); }
    public int getDocumentCount() { return documentCount; }
    public void setDocumentCount(int documentCount) { this.documentCount = Math.max(0, documentCount); }
    public int getStudyMinutes() { return studyMinutes; }
    public void setStudyMinutes(int studyMinutes) { this.studyMinutes = Math.max(0, studyMinutes); }
}
