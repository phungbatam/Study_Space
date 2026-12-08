package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.event.TreeSelectionListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.Document;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectStats;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TopicKind;
import com.studyworkspace.model.TopicStatus;
import com.studyworkspace.model.TopicStudyStats;
import com.studyworkspace.service.SubjectService;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.TopicDialog;
import com.studyworkspace.view.dialogs.SessionDetailDialog;
import com.studyworkspace.view.dialogs.SessionReflectionDialog;

public class SubjectDetailPanel extends JPanel implements Refreshable {
    private final AppContext context;
    private final MainFrame frame;
    private final Runnable onBack;

    private Subject subject;
    private List<SubjectTopic> topics = new ArrayList<SubjectTopic>();

    private final JLabel nameLabel = Ui.heading("Subject");
    private final JLabel metaLabel = Ui.subtitle("");
    private final JLabel progressLabel = Ui.subtitle("");
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private final JLabel statsLabel = Ui.muted("");
    private final DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode("Topics");
    private final DefaultTreeModel treeModel = new DefaultTreeModel(rootNode);
    private final JTree tree = new JTree(treeModel);
    private final JTextArea detailsArea = new JTextArea();
    private final DefaultTableModel taskModel = new DefaultTableModel(new String[] {"Task", "Status", "Due"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable taskTable = new JTable(taskModel);
    private final DefaultTableModel deadlineModel = new DefaultTableModel(new String[] {"Task","Topic","Priority","Deadline","Status"}, 0) {
        @Override public boolean isCellEditable(int r,int c){ return false; }
    };
    private final JTable deadlineTable = new JTable(deadlineModel);
        private final DefaultTableModel sessionModel = new DefaultTableModel(new String[] {"ID","Date","Duration","Topic","Type","Reflection"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable sessionTable = new JTable(sessionModel);
    private final java.util.List<StudySession> recentSessions = new java.util.ArrayList<StudySession>();
    private final DefaultTableModel resourceModel = new DefaultTableModel(new String[] {"Resource","Type","Topic","Updated"}, 0) {
        @Override public boolean isCellEditable(int r,int c){ return false; }
    };
    private final JTable resourceTable = new JTable(resourceModel);
    private final JLabel emptyLabel = Ui.subtitle("Select a topic to see details.");
    private final JPanel detailCards = new JPanel(new CardLayout());
    private SubjectTopic selectedTopic;

    public SubjectDetailPanel(AppContext context, MainFrame frame, Runnable onBack) {
        this.context = context;
        this.frame = frame;
        this.onBack = onBack;
        setLayout(new BorderLayout(0, 16));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(0, 0, 0, 0));

        JButton back = Ui.ghost("Back", Icons.get("arrow-left", 16));
        back.addActionListener(e -> { if (onBack != null) onBack.run(); });
        JButton addChapter = Ui.ghost("Add chapter", Icons.get("plus", 16));
        addChapter.addActionListener(e -> addTopic(TopicKind.CHAPTER, null));
        JButton addTopic = Ui.primary("Add topic", Icons.get("plus", 16, Color.WHITE));
        addTopic.addActionListener(e -> addTopic(TopicKind.TOPIC, selectedParentId()));
        JButton edit = Ui.ghost("Edit", Icons.get("edit", 16));
        edit.addActionListener(e -> editSelected());
        JButton delete = Ui.ghost("Delete", Icons.get("trash", 16));
        delete.addActionListener(e -> deleteSelected());
        JButton markDone = Ui.ghost("Mark done", Icons.get("check", 16));
        markDone.addActionListener(e -> setSelectedStatus(TopicStatus.COMPLETED));
        JButton markProgress = Ui.ghost("In progress", Icons.get("clock", 16));
        markProgress.addActionListener(e -> setSelectedStatus(TopicStatus.IN_PROGRESS));

        JPanel headerTop = new JPanel(new BorderLayout(12, 0));
        headerTop.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(back);
        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 4));
        titles.setOpaque(false);
        titles.add(nameLabel);
        titles.add(metaLabel);
        left.add(titles);
        headerTop.add(left, BorderLayout.WEST);
        headerTop.add(Ui.toolbar(addChapter, addTopic, edit, markProgress, markDone, delete), BorderLayout.EAST);

        RoundPanel summary = Ui.card();
        summary.setArc(16);
        summary.setLayout(new BorderLayout(0, 10));
        progressBar.setStringPainted(true);
        progressBar.setForeground(ThemeManager.accent());
        JPanel progRow = new JPanel(new BorderLayout(10, 0));
        progRow.setOpaque(false);
        progRow.add(progressLabel, BorderLayout.WEST);
        progRow.add(progressBar, BorderLayout.CENTER);
        summary.add(progRow, BorderLayout.NORTH);
        summary.add(statsLabel, BorderLayout.CENTER);

        JPanel header = new JPanel(new BorderLayout(0, 10));
        header.setOpaque(false);
        header.add(headerTop, BorderLayout.NORTH);
        header.add(summary, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.setCellRenderer(new javax.swing.tree.DefaultTreeCellRenderer() {
            @Override
            public java.awt.Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel, boolean expanded,
                                                                   boolean leaf, int row, boolean hasFocus) {
                super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
                if (value instanceof DefaultMutableTreeNode) {
                    Object u = ((DefaultMutableTreeNode) value).getUserObject();
                    if (u instanceof SubjectTopic) {
                        SubjectTopic t = (SubjectTopic) u;
                        String status = t.getStatus() == null ? "" : t.getStatus().displayName();
                        setText("[" + t.getKind().displayName() + "] " + t.getName() + "  (" + t.getProgress() + "%, " + status + ")");
                        setIcon(Icons.get(t.getKind() == TopicKind.CHAPTER ? "folder" : "file", 14, ThemeManager.muted()));
                    }
                }
                return this;
            }
        });
        tree.addTreeSelectionListener(new TreeSelectionListener() {
            @Override public void valueChanged(TreeSelectionEvent e) { onSelect(); }
        });

        RoundPanel treeCard = Ui.card();
        treeCard.setArc(16);
        treeCard.setLayout(new BorderLayout(0, 8));
        treeCard.add(Ui.title("Chapters & topics"), BorderLayout.NORTH);
        treeCard.add(Ui.scroll(tree), BorderLayout.CENTER);

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        detailsArea.setOpaque(false);
        detailsArea.setFont(detailsArea.getFont().deriveFont(13f));

        Ui.styleTable(taskTable);
        taskTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Ui.styleTable(deadlineTable);
        Ui.styleTable(sessionTable);
        sessionTable.getColumnModel().getColumn(0).setMinWidth(0);
        sessionTable.getColumnModel().getColumn(0).setMaxWidth(0);
        sessionTable.getColumnModel().getColumn(0).setPreferredWidth(0);
        sessionTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && sessionTable.getSelectedRow() >= 0) openSelectedSessionDetail();
            }
        });
        Ui.styleTable(resourceTable);

        RoundPanel detailCard = Ui.card();
        detailCard.setArc(16);
        detailCard.setLayout(new BorderLayout(0, 10));
        detailCard.add(Ui.title("Topic details"), BorderLayout.NORTH);
        JPanel detailBody = new JPanel();
        detailBody.setOpaque(false);
        detailBody.setLayout(new BoxLayout(detailBody, BoxLayout.Y_AXIS));
        detailsArea.setAlignmentX(LEFT_ALIGNMENT);
        detailBody.add(detailsArea);
        detailBody.add(Box.createVerticalStrut(10));
        JLabel tl = Ui.muted("Related tasks");
        tl.setAlignmentX(LEFT_ALIGNMENT);
        detailBody.add(tl);
        detailBody.add(Box.createVerticalStrut(6));
        JScrollPane taskScroll = Ui.scroll(taskTable);
        taskScroll.setPreferredSize(new Dimension(320, 140));
        taskScroll.setAlignmentX(LEFT_ALIGNMENT);
        detailBody.add(taskScroll);

        detailBody.add(Box.createVerticalStrut(10));
        JLabel dl = Ui.muted("Upcoming deadlines");
        dl.setAlignmentX(LEFT_ALIGNMENT); detailBody.add(dl); detailBody.add(Box.createVerticalStrut(6));
        JScrollPane dScroll = Ui.scroll(deadlineTable); dScroll.setPreferredSize(new Dimension(320,120)); dScroll.setAlignmentX(LEFT_ALIGNMENT); detailBody.add(dScroll);

        detailBody.add(Box.createVerticalStrut(10));
        JLabel sl = Ui.muted("Recent study sessions");
        sl.setAlignmentX(LEFT_ALIGNMENT); detailBody.add(sl); detailBody.add(Box.createVerticalStrut(6));
        JScrollPane sScroll = Ui.scroll(sessionTable); sScroll.setPreferredSize(new Dimension(320,120)); sScroll.setAlignmentX(LEFT_ALIGNMENT); detailBody.add(sScroll);
        javax.swing.JButton openDetails = Ui.ghost("Open details", Icons.get("file", 14));
        openDetails.addActionListener(e -> openSelectedSessionDetail());
        javax.swing.JButton editReflection = Ui.ghost("Add/Edit reflection", Icons.get("edit", 14));
        editReflection.addActionListener(e -> editSelectedSessionReflection());
        javax.swing.JButton viewAll = Ui.ghost("View all", Icons.get("calendar", 14));
        viewAll.addActionListener(e -> { if (subject != null) frame.openSessionHistory(Integer.valueOf(subject.getId()), null, null); });
        JPanel sessionActions = Ui.toolbar(openDetails, editReflection, viewAll);
        sessionActions.setAlignmentX(LEFT_ALIGNMENT);
        detailBody.add(Box.createVerticalStrut(6));
        detailBody.add(sessionActions);

        detailBody.add(Box.createVerticalStrut(10));
        JLabel rl = Ui.muted("Learning resources");
        rl.setAlignmentX(LEFT_ALIGNMENT); detailBody.add(rl); detailBody.add(Box.createVerticalStrut(6));
        JScrollPane rScroll = Ui.scroll(resourceTable); rScroll.setPreferredSize(new Dimension(320,120)); rScroll.setAlignmentX(LEFT_ALIGNMENT); detailBody.add(rScroll);
        detailCard.add(Ui.scroll(detailBody), BorderLayout.CENTER);

        JPanel empty = new JPanel(new GridBagLayout());
        empty.setOpaque(false);
        empty.add(emptyLabel);
        detailCards.setOpaque(false);
        detailCards.add(empty, "empty");
        detailCards.add(detailCard, "detail");

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeCard, detailCards);
        split.setResizeWeight(0.45);
        split.setBorder(null);
        split.setDividerSize(8);
        add(split, BorderLayout.CENTER);
    }

    public void setSubject(Subject subject) {
        this.subject = subject;
        refresh();
    }

    public Subject getSubject() { return subject; }
    public AppContext getContextRef() { return context; }

    public void selectTopic(Integer topicId) {
        if (topicId == null) return;
        selectTopicNode(rootNode, topicId.intValue());
    }

    private boolean selectTopicNode(DefaultMutableTreeNode node, int topicId) {
        for (int i = 0; i < node.getChildCount(); i++) {
            DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
            Object u = child.getUserObject();
            if (u instanceof SubjectTopic && ((SubjectTopic) u).getId() == topicId) {
                TreePath path = new TreePath(child.getPath());
                tree.setSelectionPath(path);
                tree.scrollPathToVisible(path);
                return true;
            }
            if (selectTopicNode(child, topicId)) return true;
        }
        return false;
    }

    @Override
    public void refresh() {
        if (subject == null) return;
        // reload subject from DB for fresh stats/fields
        try {
            subject = context.getSubjectService().findById(subject.getId());
        } catch (RuntimeException ignored) { }
        nameLabel.setText(subject.getName());
        String meta = (subject.getStatus() == null ? "Active" : subject.getStatus().displayName());
        if (subject.getTeacher() != null && !subject.getTeacher().trim().isEmpty()) meta += "  •  " + subject.getTeacher().trim();
        if (subject.getTargetDate() != null) meta += "  •  Target " + DateUtils.friendlyDate(subject.getTargetDate());
        metaLabel.setText(meta);

        topics = context.getSubjectService().topics(subject.getId());
        SubjectService.SubjectTopicProgress p = context.getSubjectService().subjectProgress(subject.getId());
        progressBar.setValue(p.getPercent());
        progressBar.setString(p.getPercent() + "%");
        progressLabel.setText("Progress: " + p.getCompleted() + "/" + p.getTotal() + " topics completed");

        SubjectStats stats = context.getStatisticsService().subjectStats(subject.getId());
        long minutes = stats.getTotalMinutes();
        int relatedTasks = 0;
        for (Task t : context.getTaskService().findAll()) {
            if (t.getSubjectId() != null && t.getSubjectId().intValue() == subject.getId()) relatedTasks++;
        }
        int relatedGoals = 0;
        for (Goal g : context.getGoalService().findAll()) {
            if (g.getSubjectId() != null && g.getSubjectId().intValue() == subject.getId()) relatedGoals++;
        }
        long topicStudyMinutes = 0;
        try {
            for (TopicStudyStats ts : context.getStudyAnalyticsService().subjectTopicBreakdown(subject.getId(), null, null)) {
                topicStudyMinutes += ts.getTotalMinutes();
            }
        } catch (RuntimeException ignored) { }
        long displayMinutes = topicStudyMinutes > 0 ? topicStudyMinutes : minutes;
        statsLabel.setText("Chapters/Topics: " + p.getTotal() + "  |  In progress: " + p.getInProgress()
                + "  |  Not started: " + p.getNotStarted() + "  |  Study time: " + DateUtils.duration(displayMinutes)
                + "  |  Tasks: " + relatedTasks + "  |  Goals: " + relatedGoals
                + "  |  Est. topic minutes: " + p.getEstimatedMinutes());

        rebuildTree();
        refreshSubjectPanels();
        showDetails(selectedTopic);
    }

    private void refreshSubjectPanels() {
        deadlineModel.setRowCount(0);
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.util.List<Task> upcoming = new java.util.ArrayList<Task>();
        for (Task t : context.getTaskService().findAll()) {
            if (t.getSubjectId() == null || subject == null || t.getSubjectId().intValue() != subject.getId()) continue;
            if (t.getDueAt() == null || t.getDueAt().isBefore(now)) continue;
            if (t.getStatus() != null && "COMPLETED".equals(t.getStatus().name())) continue;
            upcoming.add(t);
        }
        upcoming.sort(java.util.Comparator.comparing(Task::getDueAt));
        for (int i=0;i<upcoming.size() && i<20;i++) {
            Task t = upcoming.get(i);
            deadlineModel.addRow(new Object[]{t.getTitle(), t.getTopicName(), t.getPriority()==null?"":t.getPriority().displayName(),
                    DateUtils.format(t.getDueAt(),"yyyy-MM-dd HH:mm"), t.getStatus()==null?"":t.getStatus().displayName()});
        }

        sessionModel.setRowCount(0);
        recentSessions.clear();
        try {
            java.util.List<StudySession> sessions = new com.studyworkspace.repository.StudySessionRepository().findRecentBySubject(subject.getId(), 15);
            for (StudySession ss : sessions) {
                recentSessions.add(ss);
                String type = (ss.getNotes()!=null && ss.getNotes().toLowerCase().contains("pomodoro")) ? "Pomodoro/Focus" : (ss.getScheduleId() != null ? "Schedule" : "Study");
                String reflection = "No reflection";
                try { reflection = context.getSessionReflectionService().hasReflection(ss.getId()) ? "Has reflection" : "No reflection"; }
                catch (RuntimeException ignored2) { }
                sessionModel.addRow(new Object[]{Integer.valueOf(ss.getId()),
                        ss.getStart()==null?"":DateUtils.format(ss.getStart(),"yyyy-MM-dd HH:mm"),
                        DateUtils.duration(ss.getDurationMinutes()),
                        ss.getTopicName() == null ? "" : ss.getTopicName(), type, reflection});
            }
        } catch (RuntimeException ignored) {}

        resourceModel.setRowCount(0);
        try {
            for (Document d : context.getDocumentService().findAll()) {
                if (d.getSubjectId() == null || d.getSubjectId().intValue() != subject.getId()) continue;
                resourceModel.addRow(new Object[]{d.getName(), d.getFormat(), d.getTopicName(),
                        d.getUpdatedAt()==null?"":DateUtils.format(d.getUpdatedAt(),"yyyy-MM-dd")});
            }
        } catch (RuntimeException ignored) {}
    }

    private void rebuildTree() {
        rootNode.removeAllChildren();
        Map<Integer, DefaultMutableTreeNode> nodes = new HashMap<Integer, DefaultMutableTreeNode>();
        // create nodes
        for (SubjectTopic t : topics) {
            nodes.put(Integer.valueOf(t.getId()), new DefaultMutableTreeNode(t));
        }
        // attach
        for (SubjectTopic t : topics) {
            DefaultMutableTreeNode node = nodes.get(Integer.valueOf(t.getId()));
            if (t.getParentId() != null && nodes.containsKey(t.getParentId())) {
                nodes.get(t.getParentId()).add(node);
            } else {
                rootNode.add(node);
            }
        }
        treeModel.reload();
        for (int i = 0; i < tree.getRowCount(); i++) tree.expandRow(i);
        // restore selection
        if (selectedTopic != null && nodes.containsKey(Integer.valueOf(selectedTopic.getId()))) {
            TreePath path = new TreePath(nodes.get(Integer.valueOf(selectedTopic.getId())).getPath());
            tree.setSelectionPath(path);
        }
    }

    private Integer selectedParentId() {
        if (selectedTopic == null) return null;
        if (selectedTopic.getKind() == TopicKind.CHAPTER) return Integer.valueOf(selectedTopic.getId());
        return selectedTopic.getParentId();
    }

    private void addTopic(TopicKind kind, Integer parentId) {
        if (subject == null) return;
        SubjectTopic t = new SubjectTopic();
        t.setSubjectId(subject.getId());
        t.setKind(kind);
        t.setParentId(parentId);
        SubjectTopic edited = TopicDialog.open(this, t, subject.getId(), topics, context.getTagService());
        if (edited != null) {
            try {
                context.getSubjectService().saveTopic(edited);
                frame.showNotification("Topic saved", false);
                refresh();
            } catch (RuntimeException ex) {
                Dialogs.error(this, ex.getMessage());
            }
        }
    }

    private void editSelected() {
        if (selectedTopic == null) { Dialogs.error(this, "Select a topic first."); return; }
        SubjectTopic edited = TopicDialog.open(this, selectedTopic, subject.getId(), topics, context.getTagService());
        if (edited != null) {
            try {
                context.getSubjectService().saveTopic(edited);
                selectedTopic = edited;
                frame.showNotification("Topic updated", false);
                refresh();
            } catch (RuntimeException ex) {
                Dialogs.error(this, ex.getMessage());
            }
        }
    }

    private void deleteSelected() {
        if (selectedTopic == null) { Dialogs.error(this, "Select a topic first."); return; }
        if (!Dialogs.confirm(this, "Delete topic", "Delete '" + selectedTopic.getName() + "' and its subtopics?")) return;
        try {
            context.getSubjectService().deleteTopic(selectedTopic.getId());
            selectedTopic = null;
            frame.showNotification("Topic deleted", false);
            refresh();
        } catch (RuntimeException ex) {
            Dialogs.error(this, ex.getMessage());
        }
    }

    private void setSelectedStatus(TopicStatus status) {
        if (selectedTopic == null) { Dialogs.error(this, "Select a topic first."); return; }
        selectedTopic.setStatus(status);
        if (status == TopicStatus.COMPLETED) selectedTopic.setProgress(100);
        if (status == TopicStatus.NOT_STARTED) selectedTopic.setProgress(0);
        try {
            context.getSubjectService().saveTopic(selectedTopic);
            refresh();
        } catch (RuntimeException ex) {
            Dialogs.error(this, ex.getMessage());
        }
    }

    private StudySession selectedSession() {
        int row = sessionTable.getSelectedRow();
        if (row < 0) return null;
        int modelRow = sessionTable.convertRowIndexToModel(row);
        if (modelRow < 0 || modelRow >= recentSessions.size()) return null;
        return recentSessions.get(modelRow);
    }

    private void openSelectedSessionDetail() {
        StudySession ss = selectedSession();
        if (ss == null) { Dialogs.info(this, "Select a study session first."); return; }
        try { SessionDetailDialog.open(this, context, ss); refreshSubjectPanels(); }
        catch (RuntimeException e) { Dialogs.error(this, e.getMessage() == null ? "Unable to open session details." : e.getMessage()); }
    }

    private void editSelectedSessionReflection() {
        StudySession ss = selectedSession();
        if (ss == null) { Dialogs.info(this, "Select a study session first."); return; }
        try { SessionReflectionDialog.open(this, context, ss); refreshSubjectPanels(); }
        catch (RuntimeException e) { Dialogs.error(this, e.getMessage() == null ? "Unable to open reflection." : e.getMessage()); }
    }

    private void onSelect() {
        Object comp = tree.getLastSelectedPathComponent();
        if (comp instanceof DefaultMutableTreeNode) {
            Object u = ((DefaultMutableTreeNode) comp).getUserObject();
            if (u instanceof SubjectTopic) {
                selectedTopic = (SubjectTopic) u;
                showDetails(selectedTopic);
                return;
            }
        }
        selectedTopic = null;
        showDetails(null);
    }

    private void showDetails(SubjectTopic t) {
        CardLayout cl = (CardLayout) detailCards.getLayout();
        if (t == null) { cl.show(detailCards, "empty"); taskModel.setRowCount(0); return; }
        StringBuilder sb = new StringBuilder();
        sb.append(t.getKind().displayName()).append(": ").append(t.getName()).append("\n");
        sb.append("Status: ").append(t.getStatus() == null ? "-" : t.getStatus().displayName());
        sb.append("    Priority: ").append(t.getPriority() == null ? "-" : t.getPriority().displayName()).append("\n");
        sb.append("Progress: ").append(t.getProgress()).append("%");
        if (t.getEstimatedMinutes() != null) sb.append("    Estimated: ").append(t.getEstimatedMinutes()).append(" min");
        sb.append("\n");
        if (t.getDescription() != null && !t.getDescription().trim().isEmpty()) sb.append("\nDescription:\n").append(t.getDescription().trim()).append("\n");
        if (t.getObjectives() != null && !t.getObjectives().trim().isEmpty()) sb.append("\nObjectives:\n").append(t.getObjectives().trim()).append("\n");
        if (t.getNotes() != null && !t.getNotes().trim().isEmpty()) sb.append("\nNotes:\n").append(t.getNotes().trim()).append("\n");
        if (t.getCompletedAt() != null) sb.append("\nCompleted: ").append(DateUtils.format(t.getCompletedAt(), "yyyy-MM-dd HH:mm")).append("\n");
        detailsArea.setText(sb.toString());
        detailsArea.setCaretPosition(0);

        taskModel.setRowCount(0);
        for (Task task : context.getTaskService().findAll()) {
            if (task.getTopicId() != null && task.getTopicId().intValue() == t.getId()) {
                taskModel.addRow(new Object[] {task.getTitle(), task.getStatus() == null ? "" : task.getStatus().displayName(),
                        task.getDueAt() == null ? "" : DateUtils.format(task.getDueAt(), "yyyy-MM-dd")});
            }
        }
        cl.show(detailCards, "detail");
    }
}
