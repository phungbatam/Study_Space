package com.studyworkspace.model;

public class Tag {
    private int id;
    private String name = "";
    private String color = "#6366F1";

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color == null || color.trim().isEmpty() ? "#6366F1" : color.trim(); }
}
