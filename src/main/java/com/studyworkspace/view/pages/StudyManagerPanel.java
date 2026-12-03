package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.Insets;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.Ui;

public class StudyManagerPanel extends JPanel implements Refreshable {
    private final JTabbedPane tabs = new JTabbedPane();

    public StudyManagerPanel(AppContext context, MainFrame frame) {
        setLayout(new BorderLayout(0, 16));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 28, 28));

        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 13f));
        tabs.putClientProperty("JTabbedPane.tabInsets", new Insets(12, 18, 12, 18));
        tabs.putClientProperty("JTabbedPane.tabAreaInsets", new Insets(0, 8, 0, 8));
        tabs.putClientProperty("JTabbedPane.contentBorderInsets", new Insets(0, 0, 0, 0));
        tabs.setBorder(new EmptyBorder(12, 4, 4, 4));
        Ui.styleTabs(tabs);
        tabs.addTab("Subjects", new SubjectsPanel(context, frame));
        tabs.addTab("Tasks", new TasksPanel(context, frame));
        tabs.addTab("Goals", new GoalsPanel(context, frame));
        tabs.addTab("Resource Library", new LibraryPanel(context, frame));
        tabs.addTab("Tags", new TagsPanel(context, frame));
        tabs.addChangeListener(e -> refresh());

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel titles = new JPanel(new java.awt.GridLayout(2, 1, 0, 4));
        titles.setOpaque(false);
        titles.add(Ui.heading("Study Manager"));
        titles.add(Ui.subtitle("Subjects, tasks, goals, tags and your study resources in one place."));
        header.add(titles, BorderLayout.WEST);

        add(header, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);

        context.getEventBus().subscribe(entity -> {
            if (isRelevant(entity)) {
                refresh();
            }
        });
        refresh();
    }

    public void showTab(String tab) {
        if ("tasks".equalsIgnoreCase(tab)) {
            tabs.setSelectedIndex(1);
        } else if ("goals".equalsIgnoreCase(tab)) {
            tabs.setSelectedIndex(2);
        } else if ("documents".equalsIgnoreCase(tab) || "library".equalsIgnoreCase(tab)) {
            tabs.setSelectedIndex(3);
        } else if ("tags".equalsIgnoreCase(tab)) {
            tabs.setSelectedIndex(4);
        } else {
            tabs.setSelectedIndex(0);
        }
    }

    public void showSubject(String name) {
        tabs.setSelectedIndex(0);
        Component selected = tabs.getComponentAt(0);
        if (selected instanceof SubjectsPanel) {
            ((SubjectsPanel) selected).focusSubject(name);
        }
    }

    public void setTagFilter(String tagName) {
        Component selected = tabs.getSelectedComponent();
        if (selected instanceof TasksPanel) {
            ((TasksPanel) selected).setTagFilter(tagName);
        } else if (selected instanceof LibraryPanel) {
            ((LibraryPanel) selected).setTagFilter(tagName);
        }
    }

    @Override
    public void refresh() {
        Component selected = tabs.getSelectedComponent();
        if (selected instanceof Refreshable) {
            ((Refreshable) selected).refresh();
        }
    }

    private boolean isRelevant(String entity) {
        return DataEvents.SUBJECTS.equals(entity) || DataEvents.TASKS.equals(entity)
                || DataEvents.DAILY_PLAN.equals(entity)
                || DataEvents.GOALS.equals(entity) || DataEvents.SCHEDULES.equals(entity)
                || DataEvents.DOCUMENTS.equals(entity) || DataEvents.FOLDERS.equals(entity)
                || DataEvents.TAGS.equals(entity) || DataEvents.POMODORO.equals(entity)
                || DataEvents.REMINDERS.equals(entity) || DataEvents.TIMETABLES.equals(entity);
    }
}
