package com.studyworkspace.model;

import java.util.ArrayList;
import java.util.List;

public class DashboardLayout {
    private final List<DashboardWidget> widgets = new ArrayList<DashboardWidget>();

    public List<DashboardWidget> getWidgets() { return widgets; }

    public List<DashboardWidget> visibleWidgets() {
        List<DashboardWidget> result = new ArrayList<DashboardWidget>();
        for (DashboardWidget widget : widgets) {
            if (widget.isVisible()) {
                result.add(widget);
            }
        }
        return result;
    }

    public DashboardWidget find(String id) {
        for (DashboardWidget widget : widgets) {
            if (widget.getId().equals(id)) {
                return widget;
            }
        }
        return null;
    }

    public DashboardLayout copy() {
        DashboardLayout copy = new DashboardLayout();
        for (DashboardWidget widget : widgets) {
            copy.widgets.add(widget.copy());
        }
        return copy;
    }
}
