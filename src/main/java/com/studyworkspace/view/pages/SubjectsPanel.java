package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectStats;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;

public class SubjectsPanel extends JPanel implements Refreshable {
    private static final String TABLE_CARD = "table";
    private static final String EMPTY_CARD = "empty";

    private final AppContext context;
    private final ActionController actions;
    private final SearchField search = new SearchField("Search subjects…");
    private final SubjectTableModel model = new SubjectTableModel();
    private final JTable table = new JTable(model);
    private final JPanel cards = new JPanel(new CardLayout());
    private final JLabel emptyIcon = new JLabel();
    private final JLabel emptyTitle = Ui.title("No subjects yet");
    private final JLabel emptyDescription = Ui.subtitle("Add a subject to start organizing your work.");
    private final JLabel countLabel = Ui.subtitle("");
    private final JButton addButton = Ui.primary("Add subject", Icons.get("plus", 16, Color.WHITE));
    private final JButton openButton = Ui.ghost("Open", Icons.get("book", 16));
    private final JButton editButton = Ui.ghost("Edit", Icons.get("edit", 16));
    private final JButton mergeButton = Ui.ghost("Merge into…", Icons.get("link", 16));
    private final JButton deleteButton = Ui.ghost("Delete", Icons.get("trash", 16));
    private List<Subject> subjects = new ArrayList<Subject>();
    private List<Subject> visible = new ArrayList<Subject>();

    public SubjectsPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.actions = new ActionController(context, frame);
        setLayout(new BorderLayout(0, 16));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(0, 0, 0, 0));

        Ui.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        table.getColumnModel().getColumn(1).setCellRenderer(new ColorRenderer());
        table.getColumnModel().getColumn(7).setCellRenderer(new ProgressRenderer());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    openSelected();
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });

        addButton.addActionListener(e -> actions.addSubject(this));
        openButton.addActionListener(e -> openSelected());
        editButton.addActionListener(e -> {
            Subject subject = selectedSubject();
            if (subject != null) {
                actions.editSubject(this, subject);
            }
        });
        mergeButton.addActionListener(e -> {
            Subject subject = selectedSubject();
            if (subject != null) {
                actions.mergeSubject(this, subject);
            }
        });
        deleteButton.addActionListener(e -> {
            Subject subject = selectedSubject();
            if (subject != null) {
                actions.deleteSubject(this, subject);
            }
        });
        search.addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilters(); }
        });

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 4));
        titles.setOpaque(false);
        titles.add(Ui.heading("Subjects"));
        titles.add(Ui.subtitle("Track every subject, its workload and study time."));
        countLabel.setHorizontalAlignment(JLabel.RIGHT);
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        header.add(titles, BorderLayout.WEST);
        header.add(countLabel, BorderLayout.EAST);

        RoundPanel tableCard = Ui.card();
        tableCard.setArc(16);
        tableCard.setLayout(new BorderLayout(0, 14));
        tableCard.add(Ui.toolbar(addButton, openButton, editButton, mergeButton, deleteButton, search), BorderLayout.NORTH);
        cards.add(Ui.scroll(table), TABLE_CARD);
        tableCard.add(cards, BorderLayout.CENTER);

        JPanel empty = new JPanel(new GridBagLayout());
        empty.setOpaque(false);
        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setOpaque(false);
        emptyIcon.setHorizontalAlignment(JLabel.CENTER);
        emptyTitle.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        emptyDescription.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        inner.add(emptyIcon);
        inner.add(Box.createVerticalStrut(12));
        inner.add(emptyTitle);
        inner.add(Box.createVerticalStrut(6));
        inner.add(emptyDescription);
        empty.add(inner);

        cards.setOpaque(false);
        cards.add(empty, EMPTY_CARD);

        add(header, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
        updateButtons();
        refresh();
    }

    @Override
    public void refresh() {
        subjects = context.getSubjectService().findAll();
        applyFilters();
    }

    private void applyFilters() {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        List<Subject> filtered = new ArrayList<Subject>();
        for (Subject subject : subjects) {
            if (!query.isEmpty() && !matches(subject.getName(), query) && !matches(subject.getDescription(), query)
                    && !matches(subject.getTeacher(), query)) {
                continue;
            }
            filtered.add(subject);
        }
        visible = filtered;

        model.setRowCount(0);
        for (Subject subject : filtered) {
            SubjectStats stats = context.getStatisticsService().subjectStats(subject.getId());
            model.addRow(new Object[] {
                    subject.getName(),
                    subject.getStatus() == null ? "Active" : subject.getStatus().displayName(),
                    subject.getColor(),
                    subject.getStartDate() == null ? "-" : DateUtils.friendlyDate(subject.getStartDate()),
                    Integer.valueOf(stats.getTotalTopics()),
                    Integer.valueOf(stats.getCompletedTopics()),
                    Integer.valueOf(stats.getTotalTasks()),
                    Integer.valueOf(stats.getCompletedTasks()),
                    DateUtils.duration(stats.getTotalMinutes()),
                    Integer.valueOf(stats.getTopicProgress())
            });
        }

        if (subjects.isEmpty()) {
            emptyIcon.setIcon(Icons.get("book", 30, ThemeManager.muted()));
            emptyTitle.setText("No subjects yet");
            emptyDescription.setText("Use Add subject to create your first subject.");
            countLabel.setText("");
        } else {
            emptyIcon.setIcon(Icons.get("search", 30, ThemeManager.muted()));
            emptyTitle.setText("No matching subjects");
            emptyDescription.setText("Try a different search term.");
            countLabel.setText(visible.size() + " of " + subjects.size() + " subjects");
        }
        ((CardLayout) cards.getLayout()).show(cards,
                subjects.isEmpty() || visible.isEmpty() ? EMPTY_CARD : TABLE_CARD);
        updateButtons();
    }

    public void focusSubject(String name) {
        refresh();
        search.setText(name == null ? "" : name);
        applyFilters();
        if (!visible.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
            table.scrollRectToVisible(table.getCellRect(0, 0, true));
        }
    }

    private boolean matches(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private void openSelected() {
        Subject subject = selectedSubject();
        if (subject == null) return;
        java.awt.Container p = getParent();
        while (p != null && !(p instanceof StudyManagerPanel)) p = p.getParent();
        if (p instanceof StudyManagerPanel) {
            ((StudyManagerPanel) p).openSubjectDetail(subject);
        }
    }

    private Subject selectedSubject() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(row);
        return modelRow >= 0 && modelRow < visible.size() ? visible.get(modelRow) : null;
    }

    private void updateButtons() {
        boolean selected = selectedSubject() != null;
        editButton.setEnabled(selected);
        mergeButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
    }

    private static class SubjectTableModel extends DefaultTableModel {
        SubjectTableModel() {
            super(new String[] { "Subject", "Color", "Start Date", "Tasks", "Done", "Sessions",
                    "Study Time", "Progress" }, 0);
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 3 || columnIndex == 4 || columnIndex == 5 || columnIndex == 7) {
                return Integer.class;
            }
            return String.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }

    private static class ColorRenderer extends DefaultTableCellRenderer {
        @Override
        protected void setValue(Object value) {
            String hex = value == null ? "" : value.toString();
            Color color = FormatUtils.color(hex, ThemeManager.accent());
            setIcon(new Icon() {
                @Override public int getIconWidth() { return 16; }
                @Override public int getIconHeight() { return 16; }
                @Override
                public void paintIcon(Component c, Graphics graphics, int x, int y) {
                    Graphics2D g = (Graphics2D) graphics.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(color);
                    g.fillRoundRect(x, y + 1, 16, 14, 8, 8);
                    g.dispose();
                }
            });
            setText(hex);
        }
    }

    private static class ProgressRenderer extends JProgressBar implements TableCellRenderer {
        ProgressRenderer() {
            super(0, 100);
            setStringPainted(true);
            setBorderPainted(false);
            setBorder(new EmptyBorder(4, 8, 4, 8));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            int progress = value instanceof Integer ? (Integer) value : 0;
            setValue(progress);
            setString(FormatUtils.percent(progress));
            setForeground(ThemeManager.accent());
            setBackground(table.getBackground());
            return this;
        }
    }
}
