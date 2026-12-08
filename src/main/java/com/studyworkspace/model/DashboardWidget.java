package com.studyworkspace.model;

public class DashboardWidget {
    private final String id;
    private final String title;
    private boolean visible;

    public DashboardWidget(String id, String title, boolean visible) {
        this.id = id;
        this.title = title;
        this.visible = visible;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }

    public DashboardWidget copy() {
        return new DashboardWidget(id, title, visible);
    }
}
