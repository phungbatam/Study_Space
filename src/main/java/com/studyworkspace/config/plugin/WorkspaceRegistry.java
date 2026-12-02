package com.studyworkspace.config.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JComponent;

public final class WorkspaceRegistry {
    private final String pluginId;
    private final List<WorkspaceItem> items = new ArrayList<WorkspaceItem>();

    WorkspaceRegistry(String pluginId) {
        this.pluginId = pluginId;
    }

    public String pluginId() {
        return pluginId;
    }

    public WorkspaceItem addPage(String id, String label, String icon, JComponent view) {
        WorkspaceItem item = new WorkspaceItem(qualify(id), label, icon, view, null, null);
        items.add(item);
        return item;
    }

    public WorkspaceItem addPage(String id, String label, String icon, Supplier<JComponent> viewFactory) {
        WorkspaceItem item = new WorkspaceItem(qualify(id), label, icon, null, viewFactory, null);
        items.add(item);
        return item;
    }

    public WorkspaceItem addAction(String id, String label, String icon, Runnable action) {
        WorkspaceItem item = new WorkspaceItem(qualify(id), label, icon, null, null, action);
        items.add(item);
        return item;
    }

    public List<WorkspaceItem> items() {
        return Collections.unmodifiableList(new ArrayList<WorkspaceItem>(items));
    }

    public void clear() {
        items.clear();
    }

    private String qualify(String id) {
        String value = id == null ? "" : id.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Workspace item id is required.");
        }
        String prefix = "plugin." + pluginId + ".";
        return value.startsWith(prefix) ? value : prefix + value;
    }

    public static final class WorkspaceItem {
        private final String id;
        private final String label;
        private final String icon;
        private final JComponent view;
        private final Supplier<JComponent> viewFactory;
        private final Runnable action;

        WorkspaceItem(String id, String label, String icon, JComponent view,
                Supplier<JComponent> viewFactory, Runnable action) {
            this.id = id;
            this.label = label == null || label.trim().isEmpty() ? id : label;
            this.icon = icon == null || icon.trim().isEmpty() ? "grid" : icon;
            this.view = view;
            this.viewFactory = viewFactory;
            this.action = action;
        }

        public String id() {
            return id;
        }

        public String label() {
            return label;
        }

        public String icon() {
            return icon;
        }

        public JComponent view() {
            return viewFactory == null ? view : viewFactory.get();
        }

        public boolean hasView() {
            return view != null || viewFactory != null;
        }

        public Runnable action() {
            return action;
        }
    }
}
