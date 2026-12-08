package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.model.DailyPlan;
import com.studyworkspace.model.Priority;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Badge;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.service.ValidationException;

public class TasksPanel extends JPanel implements Refreshable {
    private static final String TABLE_CARD = "table";
    private static final String KANBAN_CARD = "kanban";
    private static final String EMPTY_CARD = "empty";
    private static final String VIEW_MODE_KEY = "tasks.viewMode";
    private static final String ALL_SUBJECTS = "All subjects";
    private static final String ALL_TOPICS = "All topics";
    private static final String ALL_STATUSES = "All statuses";
    private static final String ALL_PRIORITIES = "All priorities";
    private static final String ALL_DEADLINES = "All deadlines";
    private static final String ALL_TAGS = "All tags";
    private static final String TODAY = "Today";
    private static final String UPCOMING = "Upcoming";
    private static final String OVERDUE = "Overdue";
    private static final String NO_DEADLINE = "No deadline";
    private static final String ALL_VIEWS = "All tasks";
    private static final String VIEW_TODAY = "Today";
    private static final String VIEW_TOMORROW = "Tomorrow";
    private static final String VIEW_UPCOMING = "Upcoming";
    private static final String VIEW_OVERDUE = "Overdue";
    private static final String VIEW_UNPLANNED = "Unplanned";
    private static final String GROUP_NONE = "No grouping";
    private static final String GROUP_STATUS = "Group: Status";
    private static final String GROUP_PRIORITY = "Group: Priority";
    private static final String GROUP_SUBJECT = "Group: Subject";
    private static final String GROUP_TOPIC = "Group: Topic";
    private static final String GROUP_DEADLINE = "Group: Deadline";

    private final AppContext context;
    private final ActionController actions;
    private final SearchField search = new SearchField("Search tasks...");
    private final JComboBox<String> viewFilter = new JComboBox<String>(new String[] {
            ALL_VIEWS, VIEW_TODAY, VIEW_TOMORROW, VIEW_UPCOMING, VIEW_OVERDUE, VIEW_UNPLANNED });
    private final JComboBox<String> subjectFilter = new JComboBox<String>(new DefaultComboBoxModel<String>());
    private final JComboBox<String> topicFilter = new JComboBox<String>(new String[] { ALL_TOPICS });
    private final JComboBox<String> statusFilter = new JComboBox<String>(statusOptions());
    private final JComboBox<String> priorityFilter = new JComboBox<String>(priorityOptions());
    private final JComboBox<String> deadlineFilter = new JComboBox<String>(
            new String[] { ALL_DEADLINES, TODAY, UPCOMING, OVERDUE, NO_DEADLINE });
    private final JComboBox<String> tagFilter = new JComboBox<String>(new String[] { ALL_TAGS });
    private final JComboBox<String> groupBy = new JComboBox<String>(new String[] {
            GROUP_NONE, GROUP_STATUS, GROUP_PRIORITY, GROUP_SUBJECT, GROUP_TOPIC, GROUP_DEADLINE });
    private final TaskTableModel model = new TaskTableModel();
    private final JTable table = new JTable(model);
    private final TableRowSorter<TaskTableModel> sorter;
    private final JPanel cards = new JPanel(new CardLayout());
    private final JLabel emptyIcon = new JLabel();
    private final JLabel emptyTitle = Ui.title("No tasks yet");
    private final JLabel emptyDescription = Ui.subtitle("Add a task to start planning your work.");
    private final JLabel countLabel = Ui.subtitle("");
    private final JButton addButton = Ui.primary("Add task", Icons.get("plus", 16, Color.WHITE));
    private final JButton editButton = Ui.ghost("Edit", Icons.get("edit", 16));
    private final JButton duplicateButton = Ui.ghost("Duplicate", Icons.get("copy", 16));
    private final JButton deleteButton = Ui.ghost("Delete", Icons.get("trash", 16));
    private final JButton toggleButton = Ui.ghost("Toggle complete", Icons.get("check", 16));
    private final JButton detailButton = Ui.ghost("Detail", Icons.get("info", 16));
    private final JButton moveTodayButton = Ui.ghost("Move to today", Icons.get("calendar", 16));
    private final JButton rescheduleButton = Ui.ghost("Reschedule", Icons.get("calendar", 16));
    private final JButton openTopicButton = Ui.ghost("Open topic", Icons.get("folder", 16));
    private final JButton viewToggleButton = Ui.ghost("Kanban", Icons.get("grid", 16));
    private final JPanel kanbanBoard = new JPanel();
    private List<Task> tasks = new ArrayList<Task>();
    private List<Task> visible = new ArrayList<Task>();
    private boolean kanbanView;

    public TasksPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.actions = new ActionController(context, frame);
        this.kanbanView = "kanban".equalsIgnoreCase(
                context.getSettingsService().get(VIEW_MODE_KEY, "list"));
        setLayout(new BorderLayout(0, 16));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(0, 0, 0, 0));

        viewFilter.setPreferredSize(new Dimension(140, 32));
        subjectFilter.setPreferredSize(new Dimension(160, 32));
        topicFilter.setPreferredSize(new Dimension(160, 32));
        statusFilter.setPreferredSize(new Dimension(140, 32));
        priorityFilter.setPreferredSize(new Dimension(140, 32));
        deadlineFilter.setPreferredSize(new Dimension(150, 32));
        tagFilter.setPreferredSize(new Dimension(140, 32));
        groupBy.setPreferredSize(new Dimension(150, 32));

        Ui.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        table.getColumnModel().getColumn(3).setCellRenderer(new PlanRenderer());
        table.getColumnModel().getColumn(4).setCellRenderer(new StartRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(new DueRenderer());
        table.getColumnModel().getColumn(6).setCellRenderer(new PriorityRenderer());
        table.getColumnModel().getColumn(7).setCellRenderer(new StatusRenderer());
        sorter = new TableRowSorter<TaskTableModel>(model);
        sorter.setComparator(3, new Comparator<LocalDate>() {
            @Override
            public int compare(LocalDate first, LocalDate second) {
                if (first == null) { return second == null ? 0 : 1; }
                if (second == null) { return -1; }
                return first.compareTo(second);
            }
        });
        sorter.setComparator(4, new Comparator<LocalDateTime>() {
            @Override
            public int compare(LocalDateTime first, LocalDateTime second) { return compareDateTimes(first, second); }
        });
        sorter.setComparator(5, new Comparator<LocalDateTime>() {
            @Override
            public int compare(LocalDateTime first, LocalDateTime second) { return compareDateTimes(first, second); }
        });
        sorter.setComparator(6, new Comparator<Priority>() {
            @Override
            public int compare(Priority first, Priority second) {
                return (first == null ? "" : first.displayName()).compareTo(second == null ? "" : second.displayName());
            }
        });
        sorter.setComparator(7, new Comparator<TaskStatus>() {
            @Override
            public int compare(TaskStatus first, TaskStatus second) {
                return (first == null ? "" : first.displayName()).compareTo(second == null ? "" : second.displayName());
            }
        });
        table.setRowSorter(sorter);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    Task task = selectedTask();
                    if (task != null) {
                        actions.showTaskDetail(TasksPanel.this, task);
                    }
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });

        ActionListener filterChanged = e -> applyFilters();
        viewFilter.addActionListener(filterChanged);
        subjectFilter.addActionListener(e -> { updateTopicOptions(); applyFilters(); });
        topicFilter.addActionListener(filterChanged);
        statusFilter.addActionListener(filterChanged);
        priorityFilter.addActionListener(filterChanged);
        deadlineFilter.addActionListener(filterChanged);
        tagFilter.addActionListener(filterChanged);
        groupBy.addActionListener(filterChanged);
        search.addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilters(); }
        });

        addButton.addActionListener(e -> actions.addTask(this));
        editButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task != null) {
                actions.editTask(this, task);
            }
        });
        duplicateButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task != null) {
                context.getTaskService().duplicate(task.getId());
                actions.notify("Task duplicated");
                refresh();
            }
        });
        deleteButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task != null && Dialogs.confirm(this, "Delete task",
                    "Delete task '" + task.getTitle() + "'?")) {
                context.getTaskService().delete(task.getId());
                actions.notify("Task deleted");
                refresh();
            }
        });
        toggleButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task != null) {
                actions.toggleTask(this, task);
            }
        });
        detailButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task != null) {
                actions.showTaskDetail(this, task);
            }
        });
        moveTodayButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task != null) {
                context.getDailyPlanService().moveTaskToToday(task.getId());
                actions.notify("Task moved to today");
                refresh();
            }
        });
        rescheduleButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task == null) {
                return;
            }
            LocalDate initial = task.getPlanDate() == null ? LocalDate.now() : task.getPlanDate();
            LocalDate date = Dialogs.pickDate(this, "Reschedule task", initial);
            if (date == null) {
                return;
            }
            context.getDailyPlanService().moveTaskToDate(task.getId(), date);
            actions.notify("Task rescheduled");
            refresh();
        });
        openTopicButton.addActionListener(e -> {
            Task task = selectedTask();
            if (task == null || task.getSubjectId() == null) { actions.notify("Task has no subject/topic"); return; }
            frame.openSubjectTopic(task.getSubjectId().intValue(), task.getTopicId());
        });
        viewToggleButton.addActionListener(e -> toggleView());

        JPanel titles = new JPanel(new java.awt.GridLayout(2, 1, 0, 4));
        titles.setOpaque(false);
        titles.add(Ui.heading("Tasks"));
        titles.add(Ui.subtitle("Plan, prioritize and keep track of what needs doing."));
        countLabel.setHorizontalAlignment(JLabel.RIGHT);
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        header.add(titles, BorderLayout.WEST);
        header.add(countLabel, BorderLayout.EAST);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(Ui.toolbar(search, viewFilter, subjectFilter, topicFilter, statusFilter));
        controls.add(Box.createVerticalStrut(8));
        controls.add(Ui.toolbar(priorityFilter, deadlineFilter, tagFilter, groupBy, viewToggleButton));
        controls.add(Box.createVerticalStrut(8));
        controls.add(Ui.toolbar(addButton, editButton, duplicateButton, deleteButton, toggleButton, detailButton,
                moveTodayButton, rescheduleButton, openTopicButton));

        RoundPanel tableCard = Ui.card();
        tableCard.setArc(16);
        tableCard.setLayout(new BorderLayout(0, 14));
        tableCard.add(controls, BorderLayout.NORTH);
        kanbanBoard.setOpaque(false);
        kanbanBoard.setLayout(new BoxLayout(kanbanBoard, BoxLayout.X_AXIS));
        cards.add(Ui.scroll(table), TABLE_CARD);
        javax.swing.JScrollPane kanbanScroll = Ui.scroll(kanbanBoard);
        kanbanScroll.setHorizontalScrollBarPolicy(javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        cards.add(kanbanScroll, KANBAN_CARD);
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
        tasks = context.getTaskService().findAll();
        updateSubjectOptions();
        updateTopicOptions();
        updateTagOptions();
        applyFilters();
    }

    private void updateTagOptions() {
        Object current = tagFilter.getSelectedItem();
        DefaultComboBoxModel<String> options = new DefaultComboBoxModel<String>();
        options.addElement(ALL_TAGS);
        for (com.studyworkspace.model.Tag tag : context.getTagService().findAll()) {
            options.addElement(tag.getName());
        }
        if (current != null && options.getIndexOf(current) >= 0) {
            options.setSelectedItem(current);
        }
        tagFilter.setModel(options);
    }

    public void setTagFilter(String tagName) {
        if (tagName == null || tagName.trim().isEmpty()) {
            tagFilter.setSelectedItem(ALL_TAGS);
        } else {
            boolean exists = false;
            for (int i = 0; i < tagFilter.getItemCount(); i++) {
                if (tagName.equals(tagFilter.getItemAt(i))) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                tagFilter.addItem(tagName);
            }
            tagFilter.setSelectedItem(tagName);
        }
        applyFilters();
    }

    private void updateSubjectOptions() {
        Object current = subjectFilter.getSelectedItem();
        DefaultComboBoxModel<String> options = new DefaultComboBoxModel<String>();
        options.addElement(ALL_SUBJECTS);
        for (Subject subject : context.getSubjectService().findAll()) {
            options.addElement(subject.getName());
        }
        if (current != null && options.getIndexOf(current) >= 0) {
            options.setSelectedItem(current);
        }
        subjectFilter.setModel(options);
    }

    private void updateTopicOptions() {
        Object current = topicFilter.getSelectedItem();
        DefaultComboBoxModel<String> options = new DefaultComboBoxModel<String>();
        options.addElement(ALL_TOPICS);
        String selectedSubject = text(subjectFilter.getSelectedItem());
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<String>();
        if (ALL_SUBJECTS.equals(selectedSubject)) {
            for (com.studyworkspace.model.Subject subject : context.getSubjectService().findAll()) {
                for (com.studyworkspace.model.SubjectTopic topic : context.getSubjectService().topics(subject.getId())) {
                    names.add(topic.getName());
                }
            }
        } else {
            for (com.studyworkspace.model.Subject subject : context.getSubjectService().findAll()) {
                if (subject.getName().equals(selectedSubject)) {
                    for (com.studyworkspace.model.SubjectTopic topic : context.getSubjectService().topics(subject.getId())) {
                        names.add(topic.getName());
                    }
                    break;
                }
            }
        }
        for (String name : names) options.addElement(name);
        if (current != null && options.getIndexOf(current) >= 0) options.setSelectedItem(current);
        topicFilter.setModel(options);
    }

    private void applyFilters() {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        String view = text(viewFilter.getSelectedItem());
        String subject = text(subjectFilter.getSelectedItem());
        String topic = text(topicFilter.getSelectedItem());
        String status = text(statusFilter.getSelectedItem());
        String priority = text(priorityFilter.getSelectedItem());
        String deadline = text(deadlineFilter.getSelectedItem());
        String tag = text(tagFilter.getSelectedItem());
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        Set<Integer> viewIds = viewTaskIds(view, today, now);

        List<Task> filtered = new ArrayList<Task>();
        for (Task task : tasks) {
            if (viewIds != null && !viewIds.contains(Integer.valueOf(task.getId()))) {
                continue;
            }
            if (!query.isEmpty() && !matches(task.getTitle(), query) && !matches(task.getDescription(), query)
                    && !matches(task.getNotes(), query) && !matches(task.getSubjectName(), query)
                    && !matches(task.getTopicName(), query)
                    && !matches(repeatLabel(task), query) && !matches(tagNames(task), query)) {
                continue;
            }
            if (!ALL_SUBJECTS.equals(subject) && !subject.equals(task.getSubjectName())) {
                continue;
            }
            if (!ALL_TOPICS.equals(topic) && !topic.equals(task.getTopicName())) {
                continue;
            }
            TaskStatus taskStatus = task.getStatus();
            if (!ALL_STATUSES.equals(status) && !status.equals(taskStatus == null ? "" : taskStatus.displayName())) {
                continue;
            }
            Priority taskPriority = task.getPriority();
            if (!ALL_PRIORITIES.equals(priority)
                    && !priority.equals(taskPriority == null ? "" : taskPriority.displayName())) {
                continue;
            }
            if (!matchesDeadline(task, deadline, today, now)) {
                continue;
            }
            if (!ALL_TAGS.equals(tag) && !hasTag(task, tag)) {
                continue;
            }
            filtered.add(task);
        }
        visible = filtered;
        String group = text(groupBy.getSelectedItem());
        List<Task> sorted = new ArrayList<Task>(filtered);
        if (GROUP_STATUS.equals(group)) {
            sorted.sort(java.util.Comparator.comparing((Task t) -> t.getStatus() == null ? "" : t.getStatus().displayName())
                    .thenComparing(t -> t.getTitle() == null ? "" : t.getTitle(), String.CASE_INSENSITIVE_ORDER));
        } else if (GROUP_PRIORITY.equals(group)) {
            sorted.sort(java.util.Comparator.comparing((Task t) -> t.getPriority() == null ? 99 : t.getPriority().ordinal())
                    .thenComparing(t -> t.getTitle() == null ? "" : t.getTitle(), String.CASE_INSENSITIVE_ORDER));
        } else if (GROUP_SUBJECT.equals(group)) {
            sorted.sort(java.util.Comparator.comparing((Task t) -> t.getSubjectName() == null ? "~~~" : t.getSubjectName(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(t -> t.getTitle() == null ? "" : t.getTitle(), String.CASE_INSENSITIVE_ORDER));
        } else if (GROUP_TOPIC.equals(group)) {
            sorted.sort(java.util.Comparator.comparing((Task t) -> t.getTopicName() == null || t.getTopicName().isEmpty() ? "~~~" : t.getTopicName(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(t -> t.getTitle() == null ? "" : t.getTitle(), String.CASE_INSENSITIVE_ORDER));
        } else if (GROUP_DEADLINE.equals(group)) {
            sorted.sort(java.util.Comparator.comparing((Task t) -> t.getDueAt() == null ? LocalDateTime.of(2999,1,1,0,0) : t.getDueAt())
                    .thenComparing(t -> t.getTitle() == null ? "" : t.getTitle(), String.CASE_INSENSITIVE_ORDER));
        }
        visible = sorted;

        model.setRowCount(0);
        for (Task task : sorted) {
            model.addRow(new Object[] {
                    task.getTitle(),
                    task.getSubjectName(),
                    task.getTopicName(),
                    task.getPlanDate(),
                    task.getStartAt(),
                    task.getDueAt(),
                    task.getPriority(),
                     task.getStatus(),
                     repeatLabel(task),
                     tagNames(task),
                     estimateLabel(task),
                     spentLabel(task)
            });
        }

        if (tasks.isEmpty()) {
            emptyIcon.setIcon(Icons.get("list", 30, ThemeManager.muted()));
            emptyTitle.setText("No tasks yet");
            emptyDescription.setText("Use Add task to create your first task.");
            countLabel.setText("");
        } else {
            emptyIcon.setIcon(Icons.get("search", 30, ThemeManager.muted()));
            emptyTitle.setText("No matching tasks");
            emptyDescription.setText("Adjust the filters or search term.");
            countLabel.setText(visible.size() + " of " + tasks.size() + " tasks");
        }
        if (tasks.isEmpty() || visible.isEmpty()) {
            ((CardLayout) cards.getLayout()).show(cards, EMPTY_CARD);
        } else if (kanbanView) {
            buildKanban();
            ((CardLayout) cards.getLayout()).show(cards, KANBAN_CARD);
        } else {
            ((CardLayout) cards.getLayout()).show(cards, TABLE_CARD);
        }
        updateViewToggle();
        updateButtons();
    }

    private void toggleView() {
        kanbanView = !kanbanView;
        context.getSettingsService().set(VIEW_MODE_KEY, kanbanView ? "kanban" : "list");
        applyFilters();
    }

    private void updateViewToggle() {
        viewToggleButton.setText(kanbanView ? "List" : "Kanban");
        viewToggleButton.setIcon(Icons.get(kanbanView ? "list" : "grid", 16));
        viewToggleButton.setToolTipText(kanbanView ? "Switch to table view" : "Switch to board view");
    }

    private void buildKanban() {
        kanbanBoard.removeAll();
        for (TaskStatus status : TaskStatus.values()) {
            kanbanBoard.add(kanbanColumn(status));
            kanbanBoard.add(Box.createHorizontalStrut(12));
        }
        kanbanBoard.revalidate();
        kanbanBoard.repaint();
    }

    private JPanel kanbanColumn(TaskStatus status) {
        List<Task> column = new ArrayList<Task>();
        for (Task task : visible) {
            if (task.getStatus() == status) {
                column.add(task);
            }
        }
        column.sort(Comparator
                .comparing((Task task) -> task.getPriority() == null ? 0 : task.getPriority().ordinal())
                .reversed()
                .thenComparing(task -> task.getDueAt(),
                        Comparator.nullsLast(Comparator.naturalOrder())));

        JPanel wrapper = new JPanel(new BorderLayout(0, 10));
        wrapper.setOpaque(false);
        wrapper.setPreferredSize(new Dimension(232, 0));
        wrapper.setMinimumSize(new Dimension(232, 0));
        wrapper.setMaximumSize(new Dimension(232, Integer.MAX_VALUE));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JLabel title = Ui.heading(status.displayName());
        header.add(title, BorderLayout.WEST);
        header.add(Ui.muted(String.valueOf(column.size())), BorderLayout.EAST);
        wrapper.add(header, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        if (column.isEmpty()) {
            JLabel empty = Ui.muted("No tasks");
            empty.setBorder(new EmptyBorder(6, 2, 6, 2));
            body.add(empty);
        } else {
            for (Task task : column) {
                body.add(kanbanCard(task));
                body.add(Box.createVerticalStrut(8));
            }
        }
        wrapper.add(body, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel kanbanCard(Task task) {
        RoundPanel card = Ui.card();
        card.setArc(12);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(new EmptyBorder(10, 12, 10, 12));
        card.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    actions.showTaskDetail(TasksPanel.this, task);
                }
            }
        });

        JLabel title = new JLabel(task.getTitle());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        title.setToolTipText(task.getDescription());
        card.add(title, BorderLayout.NORTH);

        JPanel meta = new JPanel();
        meta.setOpaque(false);
        meta.setLayout(new BoxLayout(meta, BoxLayout.Y_AXIS));
        if (task.getSubjectName() != null && !task.getSubjectName().isEmpty()) {
            meta.add(Ui.muted(task.getSubjectName()));
        }
        String detail = "";
        if (task.getDueAt() != null) {
            detail = DateUtils.dueLabel(task.getDueAt());
        }
        if (task.getEstimatedMinutes() != null) {
            detail = detail.isEmpty() ? "Est. " + DateUtils.duration(task.getEstimatedMinutes())
                    : detail + " · est. " + DateUtils.duration(task.getEstimatedMinutes());
        }
        if (task.getChildCount() > 0) {
            detail = detail.isEmpty() ? task.getChildCount() + " subtasks"
                    : detail + " · " + task.getChildCount() + " subtasks";
        }
        if (!detail.isEmpty()) {
            JLabel label = Ui.muted(detail);
            if (task.getDueAt() != null && task.getDueAt().isBefore(LocalDateTime.now())
                    && task.getStatus() != TaskStatus.COMPLETED
                    && task.getStatus() != TaskStatus.CANCELLED) {
                label.setForeground(ThemeManager.danger());
            }
            meta.add(label);
        }
        card.add(meta, BorderLayout.CENTER);

        JPanel actionsRow = new JPanel(new BorderLayout(6, 0));
        actionsRow.setOpaque(false);
        if (task.getPriority() != null) {
            actionsRow.add(new Badge(task.getPriority().displayName(), ThemeManager.infoBackground(),
                    ThemeManager.infoForeground()), BorderLayout.WEST);
        }
        JPanel move = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 2, 0));
        move.setOpaque(false);
        JButton back = Ui.iconButton(Icons.get("chevron-left", 12), "Move to previous status");
        back.setEnabled(task.getStatus().ordinal() > 0);
        back.addActionListener(e -> moveStatus(task, -1));
        JButton forward = Ui.iconButton(Icons.get("chevron-right", 12), "Move to next status");
        forward.setEnabled(task.getStatus().ordinal() < TaskStatus.values().length - 1);
        forward.addActionListener(e -> moveStatus(task, 1));
        move.add(back);
        move.add(forward);
        actionsRow.add(move, BorderLayout.EAST);
        card.add(actionsRow, BorderLayout.SOUTH);
        return card;
    }

    private void moveStatus(Task task, int delta) {
        TaskStatus[] statuses = TaskStatus.values();
        int index = Arrays.asList(statuses).indexOf(task.getStatus()) + delta;
        if (index < 0 || index >= statuses.length) {
            return;
        }
        try {
            context.getTaskService().setStatus(task.getId(), statuses[index]);
            actions.notify("Task moved to " + statuses[index].displayName());
            refresh();
        } catch (ValidationException ex) {
            Dialogs.error(this, ex.getMessage());
        }
    }

    private String estimateLabel(Task task) {
        return task.getEstimatedMinutes() == null ? "—" : DateUtils.duration(task.getEstimatedMinutes());
    }

    private String spentLabel(Task task) {
        return task.getActualMinutes() == null ? "—" : DateUtils.duration(task.getActualMinutes());
    }

    private boolean matchesDeadline(Task task, String deadline, LocalDate today, LocalDateTime now) {
        LocalDateTime due = task.getDueAt();
        TaskStatus status = task.getStatus();
        boolean open = status != TaskStatus.COMPLETED && status != TaskStatus.CANCELLED;
        if (TODAY.equals(deadline)) {
            return due != null && due.toLocalDate().equals(today);
        }
        if (UPCOMING.equals(deadline)) {
            return due != null && due.toLocalDate().isAfter(today);
        }
        if (OVERDUE.equals(deadline)) {
            return due != null && due.isBefore(now) && open;
        }
        if (NO_DEADLINE.equals(deadline)) {
            return due == null;
        }
        return true;
    }

    private Set<Integer> viewTaskIds(String view, LocalDate today, LocalDateTime now) {
        if (ALL_VIEWS.equals(view)) {
            return null;
        }
        Set<Integer> ids = new HashSet<Integer>();
        if (VIEW_TODAY.equals(view)) {
            addPlanIds(ids, context.getDailyPlanService().plan(today, now));
        } else if (VIEW_TOMORROW.equals(view)) {
            addPlanIds(ids, context.getDailyPlanService().plan(today.plusDays(1), now));
        } else if (VIEW_UPCOMING.equals(view)) {
            addIds(ids, context.getTaskService().findUpcoming(today));
        } else if (VIEW_OVERDUE.equals(view)) {
            addIds(ids, context.getTaskService().findOverdue(now));
        } else if (VIEW_UNPLANNED.equals(view)) {
            addIds(ids, context.getTaskService().findUnplanned());
        }
        return ids;
    }

    private static void addPlanIds(Set<Integer> ids, DailyPlan plan) {
        addIds(ids, plan.getPlannedTasks());
        addIds(ids, plan.getDueTasks());
    }

    private static void addIds(Set<Integer> ids, List<Task> tasks) {
        if (tasks == null) {
            return;
        }
        for (Task task : tasks) {
            ids.add(Integer.valueOf(task.getId()));
        }
    }

    private static int compareDateTimes(LocalDateTime first, LocalDateTime second) {
        if (first == null) {
            return second == null ? 0 : 1;
        }
        if (second == null) {
            return -1;
        }
        return first.compareTo(second);
    }

    private Task selectedTask() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(row);
        return modelRow >= 0 && modelRow < visible.size() ? visible.get(modelRow) : null;
    }

    private void updateButtons() {
        Task task = kanbanView ? null : selectedTask();
        boolean selected = task != null;
        editButton.setEnabled(selected);
        duplicateButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
        toggleButton.setEnabled(selected);
        detailButton.setEnabled(selected);
        moveTodayButton.setEnabled(selected);
        rescheduleButton.setEnabled(selected);
        openTopicButton.setEnabled(selected && task.getSubjectId() != null);
        if (task != null) {
            toggleButton.setText(task.getStatus() == TaskStatus.COMPLETED ? "Mark open" : "Complete");
        } else {
            toggleButton.setText("Toggle complete");
        }
    }

    private boolean matches(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private boolean hasTag(Task task, String name) {
        for (com.studyworkspace.model.Tag tag : task.getTags()) {
            if (tag.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private String repeatLabel(Task task) {
        if (task.getRecurrence() == com.studyworkspace.model.RecurrenceType.NONE) {
            return "—";
        }
        String text = task.getRecurrence().displayName() + " · every " + task.getInterval();
        if (task.getRecurrenceEnd() != null) {
            text += " · until " + DateUtils.format(task.getRecurrenceEnd(), AppConfig.getDateFormat());
        }
        return text;
    }

    private String tagNames(Task task) {
        StringBuilder builder = new StringBuilder();
        for (com.studyworkspace.model.Tag tag : task.getTags()) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(tag.getName());
        }
        return builder.toString();
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private static String[] statusOptions() {
        List<String> options = new ArrayList<String>();
        options.add(ALL_STATUSES);
        for (TaskStatus status : TaskStatus.values()) {
            options.add(status.displayName());
        }
        return options.toArray(new String[options.size()]);
    }

    private static String[] priorityOptions() {
        List<String> options = new ArrayList<String>();
        options.add(ALL_PRIORITIES);
        for (Priority priority : Priority.values()) {
            options.add(priority.displayName());
        }
        return options.toArray(new String[options.size()]);
    }

    private static class TaskTableModel extends DefaultTableModel {
        TaskTableModel() {
            super(new String[] { "Task", "Subject", "Topic", "Plan", "Start", "Deadline", "Priority", "Status", "Repeat",
                    "Tags", "Estimate", "Spent" }, 0);
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 3) {
                return LocalDate.class;
            }
            if (columnIndex == 4 || columnIndex == 5) {
                return LocalDateTime.class;
            }
            if (columnIndex == 6) {
                return Priority.class;
            }
            if (columnIndex == 7) {
                return TaskStatus.class;
            }
            return String.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }

    private static class PlanRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (value instanceof LocalDate) {
                setText(DateUtils.friendlyDate((LocalDate) value));
            } else {
                setText("Unplanned");
                if (!isSelected) {
                    setForeground(ThemeManager.muted());
                }
            }
            return component;
        }
    }

    private static class StartRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (value instanceof LocalDateTime) {
                setText(DateUtils.time((LocalDateTime) value));
            } else {
                setText("—");
                if (!isSelected) {
                    setForeground(ThemeManager.muted());
                }
            }
            return component;
        }
    }

    private static class DueRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (value instanceof LocalDateTime) {
                LocalDateTime due = (LocalDateTime) value;
                setText(DateUtils.dueLabel(due));
                if (!isSelected && due.isBefore(LocalDateTime.now())) {
                    setForeground(ThemeManager.danger());
                }
            } else {
                setText(NO_DEADLINE);
            }
            if (!isSelected && !(value instanceof LocalDateTime)) {
                setForeground(ThemeManager.muted());
            }
            return component;
        }
    }

    private static class PriorityRenderer extends Badge implements TableCellRenderer {
        PriorityRenderer() {
            super("", ThemeManager.infoBackground(), ThemeManager.infoForeground());
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Priority priority = (Priority) value;
            setText(priority == null ? "" : priority.displayName());
            if (priority == Priority.URGENT) {
                setBadgeBackground(ThemeManager.dangerBackground());
                setBadgeForeground(ThemeManager.dangerForeground());
            } else if (priority == Priority.HIGH) {
                setBadgeBackground(ThemeManager.warningBackground());
                setBadgeForeground(ThemeManager.warningForeground());
            } else if (priority == Priority.LOW) {
                setBadgeBackground(ThemeManager.neutralBackground());
                setBadgeForeground(ThemeManager.neutralForeground());
            } else {
                setBadgeBackground(ThemeManager.infoBackground());
                setBadgeForeground(ThemeManager.infoForeground());
            }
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
            TaskStatus status = (TaskStatus) value;
            setText(status == null ? "" : status.displayName());
            if (status == TaskStatus.COMPLETED) {
                setBadgeBackground(ThemeManager.successBackground());
                setBadgeForeground(ThemeManager.successForeground());
            } else if (status == TaskStatus.IN_PROGRESS) {
                setBadgeBackground(ThemeManager.infoBackground());
                setBadgeForeground(ThemeManager.infoForeground());
            } else if (status == TaskStatus.CANCELLED) {
                setBadgeBackground(ThemeManager.neutralBackground());
                setBadgeForeground(ThemeManager.neutralForeground());
            } else {
                setBadgeBackground(ThemeManager.warningBackground());
                setBadgeForeground(ThemeManager.warningForeground());
            }
            return this;
        }
    }

    private static class NotesRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            String notes = value == null ? "" : value.toString();
            setText(FormatUtils.truncate(notes, 90));
            setToolTipText(notes.isEmpty() ? null : notes);
            return component;
        }
    }
}
