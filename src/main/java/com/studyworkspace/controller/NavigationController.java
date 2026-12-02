package com.studyworkspace.controller;

import java.awt.CardLayout;
import java.util.HashMap;
import java.util.Map;

import javax.swing.JComponent;
import javax.swing.JPanel;

public class NavigationController {
    private final JPanel container;
    private final CardLayout cardLayout = new CardLayout();
    private final Map<String, String> titles = new HashMap<String, String>();
    private final Map<String, JComponent> views = new HashMap<String, JComponent>();
    private String current;

    public NavigationController(JPanel container) {
        this.container = container;
        container.setLayout(cardLayout);
    }

    public void register(String id, String title, JComponent view) {
        container.add(view, id);
        titles.put(id, title);
        views.put(id, view);
    }

    public void show(String id) {
        if (!titles.containsKey(id)) {
            id = com.studyworkspace.config.AppConfig.PAGE_HOME;
        }
        current = id;
        cardLayout.show(container, id);
    }

    public JComponent view(String id) { return views.get(id); }

    public boolean contains(String id) { return views.containsKey(id); }

    public String current() { return current; }

    public String currentTitle() { return titles.get(current); }
}
