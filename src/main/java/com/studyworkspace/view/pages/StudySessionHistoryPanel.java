package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerDateModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.model.StudySessionPage;
import com.studyworkspace.model.StudySessionQuery;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.SessionDetailDialog;
import com.studyworkspace.view.dialogs.SessionReflectionDialog;

public class StudySessionHistoryPanel extends JPanel implements Refreshable {
    private final AppContext context;
    private final MainFrame frame;
    private final SearchField searchField = new SearchField("Search subject, topic, notes, reflection...");
    private final JComboBox<Object> subjectFilter = new JComboBox<Object>();
    private final JComboBox<Object> topicFilter = new JComboBox<Object>();
    private final JComboBox<String> typeFilter = new JComboBox<String>(new String[] {"All types", "Pomodoro/Focus", "Schedule", "Manual/Study"});
    private final JComboBox<String> reflectionFilter = new JComboBox<String>(new String[] {"All reflections", "Has reflection", "No reflection"});
    private final JComboBox<String> sortFilter = new JComboBox<String>(new String[] {"Newest first", "Oldest first", "Longest duration", "Shortest duration", "Subject", "Reflection status"});
    private final JSpinner fromDate = dateSpinner(LocalDate.now().minusDays(30));
    private final JSpinner toDate = dateSpinner(LocalDate.now());
    private final JSpinner minMinutes = new JSpinner(new javax.swing.SpinnerNumberModel(0, 0, 100000, 5));
    private final JSpinner maxMinutes = new JSpinner(new javax.swing.SpinnerNumberModel(0, 0, 100000, 5));
    private final JButton clearButton = Ui.ghost("Clear filters", Icons.get("x", 14));
    private final JButton prevButton = Ui.ghost("Previous", null);
    private final JButton nextButton = Ui.ghost("Next", null);
    private final JButton detailsButton = Ui.ghost("View details", Icons.get("file", 14));
    private final JButton reflectionButton = Ui.primary("Add/Edit reflection", Icons.get("edit", 14));

    private final JLabel totalSessionsLabel = metric("0");
    private final JLabel totalTimeLabel = metric("0m");
    private final JLabel avgLabel = metric("0m");
    private final JLabel reflectionLabel = metric("0");

    private final DefaultTableModel model = new DefaultTableModel(new String[] {"ID","Date","Subject","Topic","Type","Duration","Planned","Reflection"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final List<StudySession> rows = new ArrayList<StudySession>();

    private final JLabel statusLabel = Ui.muted("Loading...");
    private final Timer searchTimer = new Timer(350, e -> { ((Timer) e.getSource()).stop(); resetAndRefresh(); });
    private SwingWorker<StudySessionPage, Void> loader;
    private boolean refreshPending;
    private boolean suppressFilterEvents;
    private int pageOffset = 0;
    private final int pageSize = 25;
    private int totalCount = 0;

    public StudySessionHistoryPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setLayout(new BorderLayout(0, 14));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 28, 28));

        searchTimer.setRepeats(false);
        buildUi();
        wireEvents();

        context.getEventBus().subscribe(entity -> {
            if (DataEvents.POMODORO.equals(entity) || DataEvents.STUDY_SESSION.equals(entity)
                    || DataEvents.SUBJECT.equals(entity) || DataEvents.SETTINGS.equals(entity)
                    || DataEvents.ACTIVITY.equals(entity)) {
                loadSubjectOptions();
                refresh();
            }
        });
        loadSubjectOptions();
        refresh();
    }

    private void buildUi() {
        JPanel header = new JPanel(new BorderLayout(10, 6));
        header.setOpaque(false);
        JPanel titles = new JPanel(new GridLayout(2,1,0,4));
        titles.setOpaque(false);
        titles.add(Ui.heading("Study Sessions"));
        titles.add(Ui.subtitle("History and learning progress across all study sessions."));
        header.add(titles, BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(buildStats(), BorderLayout.NORTH);
        top.add(buildFilters(), BorderLayout.CENTER);

        RoundPanel tableCard = Ui.card();
        tableCard.setLayout(new BorderLayout(0, 10));
        tableCard.add(Ui.title("Session history"), BorderLayout.NORTH);
        Ui.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(0).setPreferredWidth(0);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) openDetails();
            }
        });
        tableCard.add(Ui.scroll(table), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        JPanel left = Ui.toolbar(detailsButton, reflectionButton);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(statusLabel);
        right.add(prevButton);
        right.add(nextButton);
        bottom.add(left, BorderLayout.WEST);
        bottom.add(right, BorderLayout.EAST);
        tableCard.add(bottom, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(top, BorderLayout.NORTH);
        center.add(tableCard, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    private JPanel buildStats() {
        JPanel stats = new JPanel(new GridLayout(1,4,12,12));
        stats.setOpaque(false);
        stats.add(metricCard("Total sessions", totalSessionsLabel));
        stats.add(metricCard("Total study time", totalTimeLabel));
        stats.add(metricCard("Average / session", avgLabel));
        stats.add(metricCard("With reflection", reflectionLabel));
        return stats;
    }

    private JPanel buildFilters() {
        RoundPanel panel = Ui.card();
        panel.setLayout(new GridLayout(3, 4, 10, 8));
        panel.add(labeled("Search", searchField));
        panel.add(labeled("Subject", subjectFilter));
        panel.add(labeled("Topic", topicFilter));
        panel.add(labeled("Type", typeFilter));
        panel.add(labeled("Reflection", reflectionFilter));
        panel.add(labeled("Sort", sortFilter));
        panel.add(labeled("From date", fromDate));
        panel.add(labeled("To date", toDate));
        panel.add(labeled("Min minutes (0=any)", minMinutes));
        panel.add(labeled("Max minutes (0=any)", maxMinutes));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 16));
        actions.setOpaque(false);
        actions.add(clearButton);
        panel.add(actions);
        panel.add(new JLabel());
        return panel;
    }

    private void wireEvents() {
        searchField.getField().getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { debounce(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { debounce(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { debounce(); }
        });
        subjectFilter.addActionListener(e -> { if (!suppressFilterEvents) { loadTopicOptions(); resetAndRefresh(); } });
        topicFilter.addActionListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        typeFilter.addActionListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        reflectionFilter.addActionListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        sortFilter.addActionListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        fromDate.addChangeListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        toDate.addChangeListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        minMinutes.addChangeListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        maxMinutes.addChangeListener(e -> { if (!suppressFilterEvents) resetAndRefresh(); });
        clearButton.addActionListener(e -> clearFilters());
        prevButton.addActionListener(e -> { pageOffset = Math.max(0, pageOffset - pageSize); refresh(); });
        nextButton.addActionListener(e -> { pageOffset = pageOffset + pageSize; refresh(); });
        detailsButton.addActionListener(e -> openDetails());
        reflectionButton.addActionListener(e -> openReflection());
    }

    private void debounce() { if (!suppressFilterEvents) searchTimer.restart(); }
    private void resetAndRefresh() { pageOffset = 0; refresh(); }

    public void applyFilters(Integer subjectId, Integer topicId, String sourceType) {
        suppressFilterEvents = true;
        try {
            loadSubjectOptions();
            selectSubjectId(subjectId);
            loadTopicOptions();
            selectTopicId(topicId);
            if ("POMODORO".equalsIgnoreCase(sourceType) || "FOCUS".equalsIgnoreCase(sourceType)) typeFilter.setSelectedItem("Pomodoro/Focus");
            else if ("SCHEDULE".equalsIgnoreCase(sourceType)) typeFilter.setSelectedItem("Schedule");
            else if ("MANUAL".equalsIgnoreCase(sourceType) || "STUDY".equalsIgnoreCase(sourceType)) typeFilter.setSelectedItem("Manual/Study");
            else typeFilter.setSelectedIndex(0);
        } finally {
            suppressFilterEvents = false;
        }
        resetAndRefresh();
    }

    private void clearFilters() {
        suppressFilterEvents = true;
        try {
            searchField.setText("");
            subjectFilter.setSelectedIndex(0);
            loadTopicOptions();
            topicFilter.setSelectedIndex(0);
            typeFilter.setSelectedIndex(0);
            reflectionFilter.setSelectedIndex(0);
            sortFilter.setSelectedIndex(0);
            fromDate.setValue(java.util.Date.from(LocalDate.now().minusDays(30).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()));
            toDate.setValue(java.util.Date.from(LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()));
            minMinutes.setValue(Integer.valueOf(0));
            maxMinutes.setValue(Integer.valueOf(0));
        } finally {
            suppressFilterEvents = false;
        }
        resetAndRefresh();
    }

    private void loadSubjectOptions() {
        Object selected = subjectFilter.getSelectedItem();
        Integer selectedId = selected instanceof Subject ? Integer.valueOf(((Subject) selected).getId()) : null;
        suppressFilterEvents = true;
        try {
            subjectFilter.removeAllItems();
            subjectFilter.addItem("All subjects");
            for (Subject s : context.getSubjectService().findAll()) subjectFilter.addItem(s);
            if (selectedId != null) selectSubjectId(selectedId);
        } finally { suppressFilterEvents = false; }
        loadTopicOptions();
    }

    private void loadTopicOptions() {
        Object sel = topicFilter.getSelectedItem();
        Integer selectedId = sel instanceof SubjectTopic ? Integer.valueOf(((SubjectTopic) sel).getId()) : null;
        Integer subjectId = selectedSubjectId();
        suppressFilterEvents = true;
        try {
            topicFilter.removeAllItems();
            topicFilter.addItem("All topics");
            List<SubjectTopic> topics;
            if (subjectId == null) {
                topics = new ArrayList<SubjectTopic>();
                for (Subject s : context.getSubjectService().findAll()) topics.addAll(context.getSubjectService().topics(s.getId()));
            } else {
                topics = context.getSubjectService().topics(subjectId.intValue());
            }
            for (SubjectTopic t : topics) topicFilter.addItem(t);
            if (selectedId != null) selectTopicId(selectedId);
        } finally { suppressFilterEvents = false; }
        if (topicFilter.getSelectedIndex() < 0) topicFilter.setSelectedIndex(0);
    }

    private void selectSubjectId(Integer id) {
        if (id == null) { subjectFilter.setSelectedIndex(0); return; }
        for (int i=0;i<subjectFilter.getItemCount();i++) {
            Object it = subjectFilter.getItemAt(i);
            if (it instanceof Subject && ((Subject) it).getId() == id.intValue()) { subjectFilter.setSelectedIndex(i); return; }
        }
        subjectFilter.setSelectedIndex(0);
    }
    private void selectTopicId(Integer id) {
        if (id == null) { topicFilter.setSelectedIndex(0); return; }
        for (int i=0;i<topicFilter.getItemCount();i++) {
            Object it = topicFilter.getItemAt(i);
            if (it instanceof SubjectTopic && ((SubjectTopic) it).getId() == id.intValue()) { topicFilter.setSelectedIndex(i); return; }
        }
        topicFilter.setSelectedIndex(0);
    }

    @Override
    public void refresh() {
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(this::refresh); return; }
        if (loader != null) { refreshPending = true; return; }
        final StudySessionQuery query = buildQuery();
        statusLabel.setText("Loading...");
        loader = new SwingWorker<StudySessionPage, Void>() {
            @Override protected StudySessionPage doInBackground() { return context.getStudySessionRepository().findPage(query); }
            @Override protected void done() {
                try { applyPage(get()); }
                catch (Exception e) { statusLabel.setText("Unable to load sessions."); Dialogs.error(StudySessionHistoryPanel.this, e.getMessage() == null ? "Unable to load sessions." : e.getMessage()); }
                finally { loader = null; if (refreshPending) { refreshPending = false; refresh(); } }
            }
        };
        loader.execute();
    }

    private StudySessionQuery buildQuery() {
        StudySessionQuery q = new StudySessionQuery();
        q.setSubjectId(selectedSubjectId());
        Object topic = topicFilter.getSelectedItem();
        q.setTopicId(topic instanceof SubjectTopic ? Integer.valueOf(((SubjectTopic) topic).getId()) : null);
        String type = String.valueOf(typeFilter.getSelectedItem());
        q.setSourceType("Pomodoro/Focus".equals(type) ? "POMODORO" : "Schedule".equals(type) ? "SCHEDULE" : "Manual/Study".equals(type) ? "MANUAL" : "ALL");
        String refl = String.valueOf(reflectionFilter.getSelectedItem());
        q.setReflectionStatus("Has reflection".equals(refl) ? "WITH" : "No reflection".equals(refl) ? "WITHOUT" : "ALL");
        q.setFromDate(toLocalDate(fromDate));
        q.setToDate(toLocalDate(toDate));
        int min = ((Number) minMinutes.getValue()).intValue();
        int max = ((Number) maxMinutes.getValue()).intValue();
        q.setMinMinutes(min > 0 ? Integer.valueOf(min) : null);
        q.setMaxMinutes(max > 0 ? Integer.valueOf(max) : null);
        q.setSearch(searchField.getText());
        String sort = String.valueOf(sortFilter.getSelectedItem());
        q.setSort("Oldest first".equals(sort) ? StudySessionQuery.Sort.OLDEST
                : "Longest duration".equals(sort) ? StudySessionQuery.Sort.LONGEST
                : "Shortest duration".equals(sort) ? StudySessionQuery.Sort.SHORTEST
                : "Subject".equals(sort) ? StudySessionQuery.Sort.SUBJECT
                : "Reflection status".equals(sort) ? StudySessionQuery.Sort.REFLECTION
                : StudySessionQuery.Sort.NEWEST);
        q.setLimit(pageSize);
        q.setOffset(pageOffset);
        return q;
    }

    private Integer selectedSubjectId() {
        Object s = subjectFilter.getSelectedItem();
        return s instanceof Subject ? Integer.valueOf(((Subject) s).getId()) : null;
    }

    private void applyPage(StudySessionPage page) {
        rows.clear();
        model.setRowCount(0);
        if (page == null) page = new StudySessionPage();
        totalCount = page.getTotalCount();
        if (pageOffset >= totalCount && totalCount > 0) { pageOffset = Math.max(0, ((totalCount - 1) / pageSize) * pageSize); refresh(); return; }
        for (StudySession s : page.getItems()) {
            rows.add(s);
            model.addRow(new Object[] {
                    Integer.valueOf(s.getId()),
                    s.getStart() == null ? "" : DateUtils.format(s.getStart(), "dd/MM/yyyy HH:mm"),
                    emptyFallback(s.getSubjectName(), "No subject"),
                    emptyFallback(s.getTopicName(), "No topic"),
                    sourceLabel(s),
                    DateUtils.duration(s.getDurationMinutes()),
                    s.getPlannedDurationMinutes() == null ? "Not set" : DateUtils.duration(s.getPlannedDurationMinutes()),
                    s.isReflectionPresent() ? "Has reflection" : "No reflection"
            });
        }
        totalSessionsLabel.setText(String.valueOf(page.getTotalCount()));
        totalTimeLabel.setText(DateUtils.duration(page.getTotalMinutes()));
        avgLabel.setText(DateUtils.duration((long) Math.round(page.getAverageMinutes())));
        reflectionLabel.setText(page.getReflectionCount() + " (" + page.getReflectionCompletionPercent() + "%)");

        int from = totalCount == 0 ? 0 : pageOffset + 1;
        int to = Math.min(pageOffset + rows.size(), totalCount);
        statusLabel.setText(totalCount == 0 ? "No sessions found." : ("Showing " + from + "-" + to + " of " + totalCount));
        prevButton.setEnabled(pageOffset > 0);
        nextButton.setEnabled(pageOffset + pageSize < totalCount);
    }

    private void openDetails() {
        StudySession s = selected();
        if (s == null) { Dialogs.info(this, "Select a session first."); return; }
        SessionDetailDialog.open(this, context, s);
        refresh();
    }

    private void openReflection() {
        StudySession s = selected();
        if (s == null) { Dialogs.info(this, "Select a session first."); return; }
        SessionReflectionDialog.open(this, context, s);
        refresh();
    }

    private StudySession selected() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        int modelRow = table.convertRowIndexToModel(row);
        if (modelRow < 0 || modelRow >= rows.size()) return null;
        return rows.get(modelRow);
    }

    private static String sourceLabel(StudySession s) {
        String notes = s.getNotes() == null ? "" : s.getNotes().toLowerCase();
        if (s.getScheduleId() != null && s.getStart() != null && notes.contains("pomodoro")) return "Pomodoro/Focus";
        if (notes.contains("pomodoro")) return "Pomodoro/Focus";
        if (s.getScheduleId() != null) return "Schedule";
        return "Study";
    }

    private static String emptyFallback(String value, String fallback) { return value == null || value.trim().isEmpty() ? fallback : value.trim(); }

    private static JPanel labeled(String label, java.awt.Component comp) {
        JPanel p = new JPanel(new BorderLayout(0,4)); p.setOpaque(false); p.add(Ui.muted(label), BorderLayout.NORTH); p.add(comp, BorderLayout.CENTER); return p;
    }
    private static RoundPanel metricCard(String title, JLabel value) {
        RoundPanel card = Ui.card(); card.setLayout(new BorderLayout(0,6)); card.add(Ui.muted(title), BorderLayout.NORTH); value.setFont(value.getFont().deriveFont(java.awt.Font.BOLD, 22f)); card.add(value, BorderLayout.CENTER); return card;
    }
    private static JLabel metric(String text) { JLabel l = new JLabel(text); l.setForeground(ThemeManager.text()); return l; }
    private static JSpinner dateSpinner(LocalDate date) {
        java.util.Date d = java.util.Date.from(date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
        JSpinner sp = new JSpinner(new SpinnerDateModel(d, null, null, java.util.Calendar.DAY_OF_MONTH));
        sp.setEditor(new JSpinner.DateEditor(sp, "dd/MM/yyyy"));
        return sp;
    }
    private static LocalDate toLocalDate(JSpinner spinner) {
        Object v = spinner.getValue();
        if (!(v instanceof java.util.Date)) return null;
        return ((java.util.Date) v).toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
    }
}
