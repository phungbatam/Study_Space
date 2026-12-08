package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Badge;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;

public class GoalsPanel extends JPanel implements Refreshable {
    private static final String TABLE_CARD = "table";
    private static final String EMPTY_CARD = "empty";

    private final AppContext context;
    private final ActionController actions;
    private final GoalTableModel model = new GoalTableModel();
    private final JTable table = new JTable(model);
    private final JPanel cards = new JPanel(new CardLayout());
    private final JLabel emptyIcon = new JLabel();
    private final JLabel emptyTitle = Ui.title("No goals yet");
    private final JLabel emptyDescription = Ui.subtitle("Set a goal to give your study a clear target.");
    private final JLabel countLabel = Ui.subtitle("");
    private final JButton addButton = Ui.primary("Add goal", Icons.get("plus", 16, Color.WHITE));
    private final JButton editButton = Ui.ghost("Edit", Icons.get("edit", 16));
    private final JButton deleteButton = Ui.ghost("Delete", Icons.get("trash", 16));
    private final JButton progressButton = Ui.ghost("Update progress", Icons.get("target", 16));
    private final JButton syncButton = Ui.ghost("Sync from tasks", Icons.get("check", 16));
    private final JButton openTopicButton = Ui.ghost("Open topic", Icons.get("folder", 16));
    private final javax.swing.JComboBox<String> subjectFilter = new javax.swing.JComboBox<String>();
    private final javax.swing.JComboBox<String> topicFilter = new javax.swing.JComboBox<String>();
    private List<Goal> goals = new ArrayList<Goal>();
    private List<Goal> visibleGoals = new ArrayList<Goal>();

    public GoalsPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.actions = new ActionController(context, frame);
        setLayout(new BorderLayout(0, 16));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(0, 0, 0, 0));

        Ui.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        table.getColumnModel().getColumn(5).setCellRenderer(new ProgressRenderer());
        table.getColumnModel().getColumn(6).setCellRenderer(new StatusRenderer());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    Goal goal = selectedGoal();
                    if (goal != null) {
                        actions.editGoal(GoalsPanel.this, goal);
                    }
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });

        addButton.addActionListener(e -> actions.addGoal(this));
        editButton.addActionListener(e -> {
            Goal goal = selectedGoal();
            if (goal != null) {
                actions.editGoal(this, goal);
            }
        });
        deleteButton.addActionListener(e -> {
            Goal goal = selectedGoal();
            if (goal != null) {
                actions.deleteGoal(this, goal);
            }
        });
        progressButton.addActionListener(e -> updateProgress());
        syncButton.addActionListener(e -> syncProgress());
        openTopicButton.addActionListener(e -> {
            Goal goal = selectedGoal();
            if (goal == null || goal.getSubjectId() == null) { actions.notify("Goal has no subject/topic"); return; }
            frame.openSubjectTopic(goal.getSubjectId().intValue(), goal.getTopicId());
        });

        JPanel titles = new JPanel(new java.awt.GridLayout(2, 1, 0, 4));
        titles.setOpaque(false);
        titles.add(Ui.heading("Goals"));
        titles.add(Ui.subtitle("Turn long-term plans into measurable progress."));
        countLabel.setHorizontalAlignment(JLabel.RIGHT);
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        header.add(titles, BorderLayout.WEST);
        header.add(countLabel, BorderLayout.EAST);

        subjectFilter.addActionListener(e -> { updateTopicFilter(); applyFilter(); });
        topicFilter.addActionListener(e -> applyFilter());
        RoundPanel tableCard = Ui.card();
        tableCard.setArc(16);
        tableCard.setLayout(new BorderLayout(0, 14));
        JPanel controls = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT,8,0));
        controls.setOpaque(false);
        controls.add(Ui.muted("Subject")); controls.add(subjectFilter);
        controls.add(Ui.muted("Topic")); controls.add(topicFilter);
        controls.add(addButton); controls.add(editButton); controls.add(deleteButton); controls.add(progressButton); controls.add(syncButton); controls.add(openTopicButton);
        tableCard.add(controls, BorderLayout.NORTH);
        cards.add(Ui.scroll(table), TABLE_CARD);
        tableCard.add(cards, BorderLayout.CENTER);

        JPanel empty = new JPanel(new java.awt.GridBagLayout());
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
        goals = context.getGoalService().findAll();
        updateSubjectFilter();
        applyFilter();
    }

    private void updateSubjectFilter() {
        Object cur = subjectFilter.getSelectedItem();
        javax.swing.DefaultComboBoxModel<String> m = new javax.swing.DefaultComboBoxModel<String>();
        m.addElement("All subjects");
        for (Subject s : context.getSubjectService().findAll()) m.addElement(s.getName());
        subjectFilter.setModel(m);
        if (cur != null) subjectFilter.setSelectedItem(cur);
        updateTopicFilter();
    }

    private void updateTopicFilter() {
        Object cur = topicFilter.getSelectedItem();
        javax.swing.DefaultComboBoxModel<String> m = new javax.swing.DefaultComboBoxModel<String>();
        m.addElement("All topics");
        String sub = subjectFilter.getSelectedItem() == null ? "All subjects" : subjectFilter.getSelectedItem().toString();
        for (Subject s : context.getSubjectService().findAll()) {
            if (!"All subjects".equals(sub) && !s.getName().equals(sub)) continue;
            for (SubjectTopic t : context.getSubjectService().topics(s.getId())) m.addElement(t.getName());
        }
        topicFilter.setModel(m);
        if (cur != null) topicFilter.setSelectedItem(cur);
    }

    private void applyFilter() {
        String sub = subjectFilter.getSelectedItem() == null ? "All subjects" : subjectFilter.getSelectedItem().toString();
        String top = topicFilter.getSelectedItem() == null ? "All topics" : topicFilter.getSelectedItem().toString();
        model.setRowCount(0);
        visibleGoals = new ArrayList<Goal>();
        for (Goal goal : goals) {
            if (!"All subjects".equals(sub) && !sub.equals(goal.getSubjectName())) continue;
            if (!"All topics".equals(top) && !top.equals(goal.getTopicName())) continue;
            visibleGoals.add(goal);
            model.addRow(new Object[] {
                    goal.getName(), goal.getSubjectName(), goal.getTopicName(),
                    goal.getStartDate() == null ? "-" : DateUtils.friendlyDate(goal.getStartDate()),
                    goal.getDueDate() == null ? "-" : DateUtils.friendlyDate(goal.getDueDate()),
                    goal.getProgress(), goal.getStatus(), goal.getTaskIds().size()
            });
        }
        emptyIcon.setIcon(Icons.get("target", 30, ThemeManager.muted()));
        ((CardLayout) cards.getLayout()).show(cards, visibleGoals.isEmpty() ? EMPTY_CARD : TABLE_CARD);
        countLabel.setText(visibleGoals.isEmpty() ? "" : visibleGoals.size() + " goals");
        updateButtons();
    }

    private void updateProgress() {
        Goal goal = selectedGoal();
        if (goal == null) {
            return;
        }
        Object input = JOptionPane.showInputDialog(this, "Progress (0-100):", "Update progress",
                JOptionPane.QUESTION_MESSAGE, null, null, String.valueOf(goal.getProgress()));
        if (!(input instanceof String)) {
            return;
        }
        try {
            int progress = Integer.parseInt(((String) input).trim());
            context.getGoalService().updateProgress(goal.getId(), progress);
            refresh();
            actions.notify("Goal progress updated");
        } catch (NumberFormatException e) {
            Dialogs.error(this, "Enter a whole number between 0 and 100.");
        }
    }

    private void syncProgress() {
        int changed = context.getGoalService().syncLinkedProgress();
        refresh();
        actions.notify(changed == 0 ? "Goal progress already up to date"
                : "Synced progress for " + changed + " goal" + (changed == 1 ? "" : "s"));
    }

    private Goal selectedGoal() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(row);
        return modelRow >= 0 && modelRow < visibleGoals.size() ? visibleGoals.get(modelRow) : null;
    }

    private void updateButtons() {
        boolean selected = selectedGoal() != null;
        editButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
        progressButton.setEnabled(selected);
        openTopicButton.setEnabled(selected && selectedGoal() != null && selectedGoal().getSubjectId() != null);
    }

    private static class GoalTableModel extends DefaultTableModel {
        GoalTableModel() {
            super(new String[] { "Goal", "Subject", "Topic", "Start", "Deadline", "Progress", "Status",
                    "Linked tasks" }, 0);
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 5 || columnIndex == 7) {
                return Integer.class;
            }
            if (columnIndex == 6) {
                return GoalStatus.class;
            }
            return String.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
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
            setForeground(ThemeManager.text());
            setBackground(table.getBackground());
            return this;
        }
    }

    private static class StatusRenderer extends Badge implements TableCellRenderer {
        StatusRenderer() {
            super("", ThemeManager.warningBackground(), ThemeManager.warningForeground());
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            GoalStatus status = (GoalStatus) value;
            setText(status == null ? "" : status.displayName());
            if (status == GoalStatus.COMPLETED) {
                setBadgeBackground(ThemeManager.successBackground());
                setBadgeForeground(ThemeManager.successForeground());
            } else if (status == GoalStatus.PAUSED) {
                setBadgeBackground(ThemeManager.warningBackground());
                setBadgeForeground(ThemeManager.warningForeground());
            } else if (status == GoalStatus.CANCELLED) {
                setBadgeBackground(ThemeManager.neutralBackground());
                setBadgeForeground(ThemeManager.neutralForeground());
            } else {
                setBadgeBackground(ThemeManager.infoBackground());
                setBadgeForeground(ThemeManager.infoForeground());
            }
            return this;
        }
    }
}
