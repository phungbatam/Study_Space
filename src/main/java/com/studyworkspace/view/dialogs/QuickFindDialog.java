package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.model.Document;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.Task;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.pages.HomePanel;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;

public final class QuickFindDialog {
    private static final int MAX_RESULTS = 60;

    private QuickFindDialog() {
    }

    public static void open(Component parent, MainFrame frame) {
        QuickFind dialog = new QuickFind(parent, frame);
        dialog.setVisible(true);
    }

    private static final class QuickFind extends JDialog {
        private final MainFrame frame;
        private final AppContext context;
        private final ActionController actions;
        private final SearchField search = new SearchField("Search subjects, tasks, schedules, goals, documents...");
        private final DefaultListModel<Result> model = new DefaultListModel<Result>();
        private final JList<Result> results = new JList<Result>(model);
        private final JLabel status = Ui.muted("Type at least 2 characters.");
        private final JButton openButton = Ui.primary("Open", Icons.get("check", 16));
        private final JButton closeButton = Ui.ghost("Close", Icons.get("x", 14));
        private final Timer searchTimer = new Timer(180, e -> update());

        private QuickFind(Component parent, MainFrame selectedFrame) {
            super(SwingUtilities.getWindowAncestor(parent), "Quick Find", ModalityType.APPLICATION_MODAL);
            this.frame = selectedFrame;
            this.context = frame.getContext();
            this.actions = new ActionController(context, frame);
            searchTimer.setRepeats(false);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);

            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBackground(ThemeManager.surface());
            root.setBorder(new EmptyBorder(16, 16, 16, 16));
            setContentPane(root);

            JPanel heading = new JPanel(new BorderLayout(0, 4));
            heading.setOpaque(false);
            heading.add(Ui.title("Quick Find"), BorderLayout.NORTH);
            heading.add(Ui.subtitle("Jump to anything in your workspace."), BorderLayout.SOUTH);

            JPanel top = new JPanel(new BorderLayout(0, 10));
            top.setOpaque(false);
            top.add(heading, BorderLayout.NORTH);
            root.add(top, BorderLayout.NORTH);

            search.getField().setColumns(40);
            search.addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { scheduleUpdate(); }
                @Override public void removeUpdate(DocumentEvent e) { scheduleUpdate(); }
                @Override public void changedUpdate(DocumentEvent e) { scheduleUpdate(); }
            });
            search.addActionListener(e -> openSelected());
            top.add(search, BorderLayout.SOUTH);

            JPanel body = new JPanel(new BorderLayout(0, 8));
            body.setOpaque(false);
            results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            results.setCellRenderer(new ResultRenderer());
            results.setVisibleRowCount(12);
            results.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        openSelected();
                    }
                }
            });
            body.add(new JScrollPane(results), BorderLayout.CENTER);
            body.add(status, BorderLayout.SOUTH);
            root.add(body, BorderLayout.CENTER);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            buttons.setOpaque(false);
            buttons.add(closeButton);
            buttons.add(openButton);
            root.add(buttons, BorderLayout.SOUTH);

            closeButton.addActionListener(e -> {
                searchTimer.stop();
                dispose();
            });
            openButton.addActionListener(e -> openSelected());
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
            getRootPane().getActionMap().put("close", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    searchTimer.stop();
                    dispose();
                }
            });
            getRootPane().setDefaultButton(openButton);

            setSize(760, 560);
            setMinimumSize(new Dimension(620, 420));
            setLocationRelativeTo(SwingUtilities.getWindowAncestor(parent));
            update();
            search.getField().requestFocusInWindow();
        }

        private void scheduleUpdate() {
            searchTimer.restart();
        }

        private void update() {
            model.clear();
            String query = search.getText().trim();
            if (query.length() < 2) {
                status.setText("Type at least 2 characters.");
                openButton.setEnabled(false);
                return;
            }
            String needle = query.toLowerCase(Locale.ROOT);
            addCommands(needle);

            for (Subject subject : context.getSubjectService().findAll()) {
                if (matches(needle, subject.getName(), subject.getDescription())) {
                    add(new Result("Subject", safe(subject.getName()), "Open subject", AppConfig.PAGE_STUDY, "subjects",
                            () -> actions.editSubject(frame, subject)));
                }
            }
            for (Task task : context.getTaskService().findAll()) {
                if (matches(needle, task.getTitle(), task.getDescription(), task.getNotes())) {
                    add(new Result("Task", safe(task.getTitle()), "Open task details", AppConfig.PAGE_STUDY, "tasks",
                            () -> actions.showTaskDetail(frame, task)));
                }
            }
            for (Goal goal : context.getGoalService().findAll()) {
                if (matches(needle, goal.getName(), goal.getDescription(), goal.getNotes())) {
                    add(new Result("Goal", safe(goal.getName()), "Open goal", AppConfig.PAGE_STUDY, "goals",
                            () -> actions.editGoal(frame, goal)));
                }
            }
            for (Tag tag : context.getTagService().findAll()) {
                if (matches(needle, tag.getName())) {
                    add(new Result("Tag", safe(tag.getName()), "Rename or recolor",
                            AppConfig.PAGE_STUDY, "tags", () -> editTag(tag)));
                }
            }

            LocalDateTime now = LocalDateTime.now();
            List<ScheduleOccurrence> occurrences = context.getScheduleService()
                    .occurrencesBetween(now.minusDays(30), now.plusDays(180));
            for (ScheduleOccurrence occurrence : occurrences) {
                if (matches(needle, occurrence.getTitle(), occurrence.getNotes())) {
                    String subtitle = DateUtils.format(occurrence.getStart(), "MMM d HH:mm");
                    add(new Result("Schedule", safe(occurrence.getTitle()), subtitle, AppConfig.PAGE_CALENDAR, null,
                            () -> actions.showScheduleDetail(frame, occurrence)));
                }
            }

            for (com.studyworkspace.model.Note note : context.getNoteService().findAll(query, null)) {
                final int noteId = note.getId();
                add(new Result("Note", safe(note.getTitle()), "Open page", AppConfig.PAGE_NOTES, null,
                        () -> frame.openNote(noteId)));
            }
            for (com.studyworkspace.model.Habit habit : context.getHabitService().findAll(true)) {
                if (matches(needle, habit.getName(), habit.getDescription())) {
                    add(new Result("Habit", safe(habit.getName()), "Open habit tracker", AppConfig.PAGE_HABITS, null,
                            () -> frame.navigate(AppConfig.PAGE_HABITS)));
                }
            }
            for (Document document : context.getDocumentService().search(query, null, null, null, false)) {
                String subtitle = document.getFilePath() == null ? "Document" : document.getFilePath();
                add(new Result("Document", safe(document.getName()), subtitle, AppConfig.PAGE_STUDY, "documents",
                        () -> actions.showDocumentDetail(frame, document)));
            }

            openButton.setEnabled(!model.isEmpty());
            status.setText(model.size() + " result" + (model.size() == 1 ? "" : "s")
                    + " · Enter or double-click to open");
            if (!model.isEmpty()) {
                results.setSelectedIndex(0);
            }
        }

        private void addCommands(String needle) {
            addCommand(needle, "New task", "Open the task form", "add task todo",
                    () -> actions.addTask(this));
            addCommand(needle, "New subject", "Open the subject form", "add subject course",
                    () -> actions.addSubject(this));
            addCommand(needle, "New goal", "Open the goal form", "add goal target",
                    () -> actions.addGoal(this));
            addCommand(needle, "New schedule", "Open the schedule form", "add class calendar",
                    () -> actions.addSchedule(this, java.time.LocalDate.now()));
            addCommand(needle, "Start focus", "Start a Pomodoro session", "timer pomodoro study",
                    () -> frame.startFocus(null, null));
            addCommand(needle, "Toggle Focus mode", "Simplify the Home dashboard", "focus mode minimal dashboard",
                    () -> {
                        JComponent home = frame.view(AppConfig.PAGE_HOME);
                        if (home instanceof HomePanel) {
                            ((HomePanel) home).toggleFocusMode();
                        }
                    });
            addCommand(needle, "Toggle dark mode", "Switch between light and dark themes", "theme appearance dark light",
                    () -> {
                        String next = ThemeManager.isDark() ? "light" : "dark";
                        context.getConfigurationManager().set("appearance.theme", next);
                    });
            addCommand(needle, "Export workspace JSON", "Save a portable snapshot", "export json backup data",
                    () -> {
                        try {
                            java.nio.file.Path path = context.getExportService().exportWorkspaceJson();
                            frame.showNotification("Workspace exported: " + path.getFileName(), false);
                        } catch (Exception e) {
                            Dialogs.error(this, message(e, "Unable to export the workspace."));
                        }
                    });
            addCommand(needle, "Start focus sound", "Play a generated ambient sound", "music rain ocean ambient",
                    () -> frame.playFocusSound());
            addCommand(needle, "Stop audio", "Stop music and focus sounds", "stop music audio ambient",
                    () -> context.getMusicService().stop());
            addPageCommand(needle, "Home", "Go to Home", "dashboard", AppConfig.PAGE_HOME);
            addPageCommand(needle, "Calendar", "Go to Calendar", "schedule", AppConfig.PAGE_CALENDAR);
            addPageCommand(needle, "Timetable", "Go to Timetable", "classes lessons weekly", AppConfig.PAGE_TIMETABLE);
            addPageCommand(needle, "Study Manager", "Go to Study Manager", "subjects tasks goals library",
                    AppConfig.PAGE_STUDY);
            addPageCommand(needle, "Focus", "Go to Focus", "timer pomodoro", AppConfig.PAGE_FOCUS);
            addPageCommand(needle, "Insights", "Go to Insights", "statistics charts", AppConfig.PAGE_INSIGHTS);
            addPageCommand(needle, "Music", "Go to Music", "songs audio focus sounds ambient", AppConfig.PAGE_MUSIC);
            addPageCommand(needle, "Notes", "Go to Notes", "notes journal write", AppConfig.PAGE_NOTES);
            addPageCommand(needle, "Habits", "Go to Habits", "habits routine tracker", AppConfig.PAGE_HABITS);
            addPageCommand(needle, "Settings", "Go to Settings", "preferences appearance backup",
                    AppConfig.PAGE_SETTINGS);
        }

        private void addCommand(String needle, String title, String subtitle, String keywords, Runnable action) {
            if (matches(needle, title.toLowerCase(Locale.ROOT), keywords)) {
                add(new Result("Command", title, subtitle, null, null, action));
            }
        }

        private void addPageCommand(String needle, String title, String subtitle, String keywords, String page) {
            if (matches(needle, title.toLowerCase(Locale.ROOT), keywords)) {
                add(new Result("Navigate", title, subtitle, page, null, () -> { }));
            }
        }

        private String message(Exception e, String fallback) {
            return e.getMessage() == null || e.getMessage().trim().isEmpty()
                    ? fallback : e.getMessage();
        }

        private void editTag(Tag tag) {
            Tag edited = TagDialog.open(frame, tag);
            if (edited == null) {
                return;
            }
            try {
                if (!tag.getName().equals(edited.getName())) {
                    context.getTagService().rename(tag.getId(), edited.getName());
                }
                context.getTagService().setColor(tag.getId(), edited.getColor());
                frame.showNotification("Tag updated", false);
            } catch (RuntimeException e) {
                Dialogs.error(frame, e.getMessage() == null ? "Unable to update the tag." : e.getMessage());
            }
        }

        private void add(Result result) {
            if (model.size() < MAX_RESULTS) {
                model.addElement(result);
            }
        }

        private void openSelected() {
            if (searchTimer.isRunning()) {
                searchTimer.stop();
                update();
            }
            Result selected = results.getSelectedValue();
            if (selected == null) {
                return;
            }
            dispose();
            selected.open(frame);
        }

        private static boolean matches(String needle, String... values) {
            for (String value : values) {
                if (value != null && value.toLowerCase(Locale.ROOT).contains(needle)) {
                    return true;
                }
            }
            return false;
        }

        private static String safe(String value) {
            return value == null || value.trim().isEmpty() ? "Untitled" : value;
        }

        private static String html(String value) {
            return safe(value).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }

        private static final class Result {
            private final String type;
            private final String title;
            private final String subtitle;
            private final String page;
            private final String tab;
            private final Runnable action;

            private Result(String type, String title, String subtitle, String page, String tab, Runnable action) {
                this.type = type;
                this.title = title;
                this.subtitle = subtitle;
                this.page = page;
                this.tab = tab;
                this.action = action;
            }

            private void open(MainFrame target) {
                if (page != null) {
                    if (AppConfig.PAGE_STUDY.equals(page) && tab != null) {
                        target.showStudyTab(tab);
                    } else {
                        target.navigate(page);
                    }
                }
                action.run();
            }
        }

        private static final class ResultRenderer extends DefaultListCellRenderer {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                Component component = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Result && component instanceof JLabel) {
                    Result result = (Result) value;
                    setText("<html><b>[" + html(result.type) + "]</b> " + html(result.title)
                            + "<br><small>" + html(result.subtitle) + "</small></html>");
                }
                return component;
            }
        }
    }
}
