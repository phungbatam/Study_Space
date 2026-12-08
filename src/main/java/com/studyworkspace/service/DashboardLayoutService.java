package com.studyworkspace.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.studyworkspace.model.DashboardLayout;
import com.studyworkspace.model.DashboardWidget;

public class DashboardLayoutService {
    public static final String OVERVIEW = "overview";
    public static final String INSIGHTS = "insights";
    public static final String QUICK_CAPTURE = "quickCapture";
    public static final String QUICK_ACTIONS = "quickActions";
    public static final String TASKS = "tasks";
    public static final String SCHEDULE = "schedule";
    public static final String GOALS = "goals";
    public static final String GOALS_LIST = "goalsList";
    public static final String DEADLINES = "deadlines";
    public static final String HABITS = "habits";
    public static final String PINNED_NOTES = "pinnedNotes";
    public static final String NOTES = "notes";
    public static final String UPDATES = "updates";

    private static final String SETTINGS_KEY = "home.dashboard.layout";
    private static final Map<String, String> CATALOG = new LinkedHashMap<String, String>();

    static {
        CATALOG.put(OVERVIEW, "Study overview");
        CATALOG.put(INSIGHTS, "Smart overview");
        CATALOG.put(QUICK_CAPTURE, "Quick note");
        CATALOG.put(QUICK_ACTIONS, "Quick actions");
        CATALOG.put(TASKS, "Today's tasks");
        CATALOG.put(SCHEDULE, "Today's schedule");
        CATALOG.put(GOALS, "Study goals");
        CATALOG.put(GOALS_LIST, "Goals");
        CATALOG.put(DEADLINES, "Upcoming deadlines");
        CATALOG.put(HABITS, "Habits this week");
        CATALOG.put(PINNED_NOTES, "Pinned notes");
        CATALOG.put(NOTES, "Recent notes");
        CATALOG.put(UPDATES, "Recent updates");
    }

    private final SettingsService settings;

    public DashboardLayoutService(SettingsService settings) {
        this.settings = settings;
    }

    public DashboardLayout defaultLayout() {
        DashboardLayout layout = new DashboardLayout();
        for (String id : CATALOG.keySet()) {
            layout.getWidgets().add(new DashboardWidget(id, CATALOG.get(id), true));
        }
        return layout;
    }

    public DashboardLayout layout() {
        DashboardLayout layout = new DashboardLayout();
        Map<String, Boolean> saved = parse(settings.get(SETTINGS_KEY, ""));
        for (Map.Entry<String, Boolean> entry : saved.entrySet()) {
            layout.getWidgets().add(new DashboardWidget(entry.getKey(), CATALOG.get(entry.getKey()),
                    entry.getValue().booleanValue()));
        }
        for (String id : CATALOG.keySet()) {
            if (!saved.containsKey(id)) {
                layout.getWidgets().add(new DashboardWidget(id, CATALOG.get(id), true));
            }
        }
        return layout;
    }

    public DashboardLayout visibleLayout(boolean focusMode) {
        DashboardLayout layout = layout();
        if (!focusMode) {
            return layout;
        }
        DashboardLayout filtered = new DashboardLayout();
        for (DashboardWidget widget : layout.getWidgets()) {
            if (OVERVIEW.equals(widget.getId()) || INSIGHTS.equals(widget.getId())
                    || TASKS.equals(widget.getId()) || QUICK_CAPTURE.equals(widget.getId())
                    || QUICK_ACTIONS.equals(widget.getId())) {
                DashboardWidget copy = widget.copy();
                copy.setVisible(true);
                filtered.getWidgets().add(copy);
            }
        }
        return filtered;
    }

    public void save(DashboardLayout layout) {
        StringBuilder value = new StringBuilder();
        for (DashboardWidget widget : layout.getWidgets()) {
            if (!CATALOG.containsKey(widget.getId())) {
                continue;
            }
            if (value.length() > 0) {
                value.append(',');
            }
            value.append(widget.getId()).append(':').append(widget.isVisible() ? '1' : '0');
        }
        settings.set(SETTINGS_KEY, value.toString());
    }

    public void reset() {
        settings.set(SETTINGS_KEY, "");
    }

    public static Map<String, String> catalog() {
        return CATALOG;
    }

    private static Map<String, Boolean> parse(String value) {
        Map<String, Boolean> result = new LinkedHashMap<String, Boolean>();
        if (value == null || value.trim().isEmpty()) {
            return result;
        }
        String[] parts = value.split(",");
        for (String part : parts) {
            String[] pair = part.trim().split(":");
            if (pair.length != 2 || !CATALOG.containsKey(pair[0])) {
                continue;
            }
            result.put(pair[0], Boolean.valueOf("1".equals(pair[1])));
        }
        return result;
    }

    public static List<String> defaultOrder() {
        return new ArrayList<String>(CATALOG.keySet());
    }
}
