package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.i18n.Messages;
import com.studyworkspace.model.ActivityLog;
import com.studyworkspace.model.DashboardStats;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.model.Priority;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Badge;
import com.studyworkspace.view.components.HeroPanel;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.ProgressStrip;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.components.WrapLayout;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.StudyGoalDialog;

public class HomePanel extends JPanel implements Refreshable {
    private static final String WEEKLY_GOAL_KEY = "home.weeklyGoalMinutes";
    private static final String TASK_GOAL_KEY = "home.dailyTaskGoal";
    private static final String[] TASK_FILTERS = { "All", "Open", "Done" };

    private final AppContext context;
    private final MainFrame frame;
    private final ActionController actions;
    private final JPanel content = new JPanel(new GridBagLayout());
    private final JPanel headerBody = transparent(new GridBagLayout());
    private final JPanel overviewGrid = transparent(new WrapLayout(14, 14));
    private final JPanel goalsBody = transparent(new GridBagLayout());
    private final JPanel goalsListBody = transparent(new GridBagLayout());
    private final JPanel scheduleBody = transparent(new WrapLayout(14, 14));
    private final JPanel tasksBody = transparent(new GridBagLayout());
    private final JPanel deadlinesBody = transparent(new GridBagLayout());
    private final JPanel updatesBody = transparent(new GridBagLayout());
    private final JPanel historyBody = transparent(new BorderLayout(0, 8));
    private final JLabel historySummary = Ui.muted("No recent updates");
    private final JButton historyToggle = Ui.ghost("Show history", Icons.get("chevron-right", 14));
    private final JLabel heroIcon = new JLabel();
    private final JButton taskFilterButton = Ui.ghost(TASK_FILTERS[0], Icons.get("list", 14));
    private final JButton focusModeButton = Ui.ghost("Focus mode", Icons.get("target", 14));
    private final Timer clockTimer = new Timer(60000, e -> {
        if (isVisible()) {
            refresh();
        }
    });

    private SwingWorker<DashboardStats, Void> loader;
    private boolean refreshPending;
    private boolean skipNextRefresh;
    private boolean focusMode = AppConfig.isFocusMode();
    private boolean historyExpanded;
    private int taskFilter;

    public HomePanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        this.actions = new ActionController(context, frame);
        setLayout(new BorderLayout());
        setBackground(ThemeManager.surface());
        content.setBackground(ThemeManager.surface());
        content.setBorder(new EmptyBorder(28, 32, 32, 32));

        JScrollPane scroll = Ui.scroll(content);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        add(scroll, BorderLayout.CENTER);
        taskFilterButton.addActionListener(e -> {
            taskFilter = (taskFilter + 1) % TASK_FILTERS.length;
            taskFilterButton.setText(TASK_FILTERS[taskFilter]);
            refresh();
        });
        focusModeButton.addActionListener(e -> toggleFocusMode());
        historyToggle.addActionListener(e -> toggleHistory());
        historyBody.add(historySummary, BorderLayout.NORTH);
        historyBody.add(updatesBody, BorderLayout.CENTER);
        updatesBody.setVisible(false);
        updateFocusModeButton();
        buildLayout();

        context.getEventBus().subscribe(entity -> {
            if (isDashboardEvent(entity)) {
                refresh();
            }
        });
        clockTimer.start();
        refresh();
        skipNextRefresh = AppConfig.PAGE_HOME.equals(AppConfig.getStartupPage());
    }

    @Override
    public void refresh() {
        if (skipNextRefresh) {
            skipNextRefresh = false;
            return;
        }
        // MainFrame.navigate and data events both call refresh on the EDT; overlap
        // safely.
        if (loader != null) {
            refreshPending = true;
            return;
        }
        loader = new SwingWorker<DashboardStats, Void>() {
            @Override
            protected DashboardStats doInBackground() throws Exception {
                DashboardStats result = context.getStatisticsService().dashboard();
                result.setGoals(context.getGoalService().findAll());
                return result;
            }

            @Override
            protected void done() {
                try {
                    applyStats(get());
                } catch (Exception e) {
                    String message = e.getMessage() == null ? "Unable to load the dashboard." : e.getMessage();
                    Dialogs.error(HomePanel.this, message);
                } finally {
                    loader = null;
                    if (refreshPending) {
                        refreshPending = false;
                        refresh();
                    }
                }
            }
        };
        loader.execute();
    }

    private void buildLayout() {
        HeroPanel header = new HeroPanel();
        header.setBorder(new EmptyBorder(24, 20, 24, 20));
        header.setLayout(new BorderLayout(24, 8));
        heroIcon.setHorizontalAlignment(JLabel.CENTER);
        RoundPanel iconTile = new RoundPanel(new GridBagLayout());
        iconTile.setArc(20);
        iconTile.setBackground(ThemeManager.accentBackground());
        iconTile.setBorderColor(ThemeManager.strongBorder());
        iconTile.setPreferredSize(new Dimension(64, 64));
        iconTile.setMaximumSize(new Dimension(64, 64));
        iconTile.add(heroIcon);
        JPanel headerTrailing = new JPanel();
        headerTrailing.setOpaque(false);
        headerTrailing.setLayout(new BoxLayout(headerTrailing, BoxLayout.X_AXIS));
        focusModeButton.setAlignmentY(JComponent.CENTER_ALIGNMENT);
        iconTile.setAlignmentY(JComponent.CENTER_ALIGNMENT);
        headerTrailing.add(Box.createHorizontalGlue());
        headerTrailing.add(focusModeButton);
        headerTrailing.add(Box.createHorizontalStrut(10));
        headerTrailing.add(iconTile);
        header.add(headerBody, BorderLayout.CENTER);
        header.add(headerTrailing, BorderLayout.EAST);
        addSection(header, 0);

        addSection(section("Study overview", "study", overviewGrid), 1);

        int row = 2;
        if (!focusMode) {
            JButton editGoals = Ui.ghost("Edit goals", Icons.get("edit", 14));
            editGoals.addActionListener(e -> editGoals());
            addSection(section("Study goals", "target", goalsBody, editGoals), row++);

            JPanel goalsToolbar = transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            JButton allGoals = Ui.ghost("All goals", Icons.get("chevron-right", 14));
            allGoals.addActionListener(e -> frame.showStudyTab("goals"));
            JButton addGoal = Ui.ghost("Add goal", Icons.get("plus", 14));
            addGoal.addActionListener(e -> actions.addGoal(this));
            goalsToolbar.add(allGoals);
            goalsToolbar.add(addGoal);
            addSection(section("Goals", "target", goalsListBody, goalsToolbar), row++);

            JPanel scheduleToolbar = transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            JButton openTimetable = Ui.ghost("Timetable", Icons.get("grid", 14));
            openTimetable.addActionListener(e -> frame.navigate(AppConfig.PAGE_TIMETABLE));
            scheduleToolbar.add(openTimetable);
            addSection(section("Today's schedule", "calendar", scheduleBody, scheduleToolbar), row++);
        }

        JPanel taskToolbar = transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton quickTask = Ui.ghost("Quick add", Icons.get("plus", 14));
        quickTask.addActionListener(e -> actions.addQuickTask(this, false));
        taskToolbar.add(taskFilterButton);
        taskToolbar.add(quickTask);
        addSection(section("Today's tasks", "list", tasksBody, taskToolbar), row++);

        if (!focusMode) {
            JButton quickDeadline = Ui.ghost("Add deadline", Icons.get("plus", 14));
            quickDeadline.addActionListener(e -> actions.addQuickTask(this, true));
            addSection(section("Upcoming deadlines", "flag", deadlinesBody, quickDeadline), row++);

            JPanel historyToolbar = transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            JButton clearUpdates = Ui.ghost("Clear history", Icons.get("trash", 14));
            clearUpdates.addActionListener(e -> clearRecentUpdates());
            historyToolbar.add(clearUpdates);
            historyToolbar.add(historyToggle);
            addSection(section("Recent updates", "clock", historyBody, historyToolbar), row);
        }
    }

    public void toggleFocusMode() {
        focusMode = !focusMode;
        context.getSettingsService().set("home.focusMode", String.valueOf(focusMode));
        updateFocusModeButton();
        content.removeAll();
        buildLayout();
        revalidate();
        repaint();
        refresh();
    }

    private void toggleHistory() {
        historyExpanded = !historyExpanded;
        updatesBody.setVisible(historyExpanded);
        historyToggle.setText(historyExpanded ? Messages.tr("Hide history") : Messages.tr("Show history"));
        historyToggle.setIcon(Icons.get(historyExpanded ? "chevron-left" : "chevron-right", 14));
        historyBody.revalidate();
        historyBody.repaint();
    }

    private void updateFocusModeButton() {
        focusModeButton.setText(focusMode ? "Show all" : "Focus mode");
        focusModeButton.setIcon(Icons.get(focusMode ? "home" : "target", 14));
        focusModeButton.setToolTipText(focusMode
                ? "Show goals, schedule, deadlines and updates"
                : "Keep only the overview and today's tasks");
    }

    private void addSection(JPanel card, int row) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.insets = new Insets(row == 0 ? 0 : 18, 0, 0, 0);
        content.add(card, gbc);
    }

    private RoundPanel section(String title, String icon, JPanel body) {
        return section(title, icon, body, null, 14);
    }

    private RoundPanel section(String title, String icon, JPanel body, int gap) {
        return section(title, icon, body, null, gap);
    }

    private RoundPanel section(String title, String icon, JPanel body, JComponent trailing) {
        return section(title, icon, body, trailing, 14);
    }

    private RoundPanel section(String title, String icon, JPanel body, JComponent trailing, int gap) {
        RoundPanel card = Ui.card();
        card.setArc(16);
        card.setLayout(new BorderLayout(0, gap));
        JPanel heading = transparent(new BorderLayout(10, 0));
        JPanel titlePanel = transparent(new BorderLayout(10, 0));
        titlePanel.add(Ui.title(title), BorderLayout.WEST);
        titlePanel.add(new JLabel(Icons.get(icon, 16, ThemeManager.muted())), BorderLayout.EAST);
        heading.add(titlePanel, BorderLayout.WEST);
        if (trailing != null) {
            heading.add(trailing, BorderLayout.EAST);
        }
        card.add(heading, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private void applyStats(DashboardStats stats) {
        headerBody.removeAll();
        overviewGrid.removeAll();
        goalsBody.removeAll();
        goalsListBody.removeAll();
        scheduleBody.removeAll();
        tasksBody.removeAll();
        deadlinesBody.removeAll();
        updatesBody.removeAll();

        buildHeader(stats);
        buildOverview(stats);
        buildGoals(stats);
        buildGoalsList(stats);
        List<ScheduleOccurrence> schedules = new ArrayList<ScheduleOccurrence>(safe(stats.getTodaySchedules()));
        Collections.sort(schedules, new Comparator<ScheduleOccurrence>() {
            @Override
            public int compare(ScheduleOccurrence first, ScheduleOccurrence second) {
                int byPriority = priorityRank(second.getSchedule().getPriority())
                        - priorityRank(first.getSchedule().getPriority());
                return byPriority != 0 ? byPriority : first.getStart().compareTo(second.getStart());
            }
        });
        List<Task> tasks = new ArrayList<Task>(safe(stats.getTodayTasks()));
        if (taskFilter == 1) {
            List<Task> open = new ArrayList<Task>();
            for (Task task : tasks) {
                if (isOpenTask(task)) {
                    open.add(task);
                }
            }
            tasks = open;
        } else if (taskFilter == 2) {
            List<Task> done = new ArrayList<Task>();
            for (Task task : tasks) {
                if (task.getStatus() == TaskStatus.COMPLETED) {
                    done.add(task);
                }
            }
            tasks = done;
        }
        fillWrapped(scheduleBody, schedules, this::scheduleRow,
                "calendar", "No classes today", "Your schedule is clear.",
                "Add schedule", () -> actions.addSchedule(this, LocalDate.now()));
        fill(tasksBody, tasks, this::taskRow,
                "list", "No tasks today", "Nothing matches this filter yet.",
                "Add task", () -> actions.addQuickTask(this, false));
        fill(deadlinesBody, safe(stats.getUpcomingDeadlines()), this::deadlineRow,
                "flag", "No upcoming deadlines", "Nothing due in the next seven days.",
                "Add deadline", () -> actions.addQuickTask(this, true));
        List<ActivityLog> updates = safe(stats.getRecentUpdates());
        historySummary.setText(updates.isEmpty()
                ? Messages.tr("No recent updates")
                : Messages.tr("Updates:") + " " + updates.size());
        fill(updatesBody, updates.subList(0, Math.min(4, updates.size())), this::updateRow,
                "clock", "No recent updates", "Changes will appear here.",
                "Refresh", this::refresh);

        content.revalidate();
        content.repaint();
    }

    private void buildHeader(DashboardStats stats) {
        LocalTime now = LocalTime.now();
        String greeting = now.getHour() < 12 ? "Good morning"
                : now.getHour() < 18 ? "Good afternoon" : "Good evening";
        heroIcon.setIcon(Icons.get(now.getHour() < 18 ? "sun" : "moon", 40, ThemeManager.accent()));
        addAt(headerBody, Ui.heading(greeting + ", " + AppConfig.getUserName()), 0, 0, 0);
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", new Locale("vi")));
        addAt(headerBody, Ui.subtitle(date), 1, 8, 0);
        addAt(headerBody, Ui.subtitle(summary(stats)), 2, 12, 0);
        ScheduleOccurrence next = stats.getNextSchedule();
        String nextText = next == null ? "No upcoming classes — open the timetable to plan your week."
                : "Next class: " + text(next.getTitle(), "Untitled") + " · "
                + DateUtils.format(next.getStart(), "HH:mm") + " · "
                + text(next.getSubjectName(), "No subject")
                + (next.getRoom() == null || next.getRoom().trim().isEmpty() ? "" : " · Room " + next.getRoom());
        addAt(headerBody, Ui.subtitle(nextText), 3, 8, 0);
    }

    private String summary(DashboardStats stats) {
        int events = safe(stats.getTodaySchedules()).size() + safe(stats.getTodayTasks()).size();
        if (events == 0 && stats.getStudyMinutesToday() == 0) {
            return "A clear day ahead — plan a schedule or task to get started.";
        }
        return safe(stats.getTodaySchedules()).size() + " sessions  ·  " + stats.getTasksOpenToday()
                + " tasks open  ·  " + DateUtils.duration(stats.getStudyMinutesToday()) + " studied today";
    }

    private void buildOverview(DashboardStats stats) {
        overviewGrid.add(metric("Study time", DateUtils.duration(stats.getStudyMinutesToday()), "clock", -1));
        overviewGrid.add(metric("Sessions today", String.valueOf(stats.getSessionsToday()), "calendar", -1));
        ScheduleOccurrence next = stats.getNextSchedule();
        overviewGrid.add(metric("Next class", next == null ? "—" : DateUtils.format(next.getStart(), "HH:mm"),
                "grid", -1));
        overviewGrid.add(metric("Tasks completed", String.valueOf(stats.getTasksCompletedToday()), "check", -1));
        overviewGrid.add(metric("Tasks open", String.valueOf(stats.getTasksOpenToday()), "list", -1));
        overviewGrid
                .add(metric("Completion rate", stats.getCompletionRate() + "%", "target", stats.getCompletionRate()));
    }

    private void buildGoals(DashboardStats stats) {
        int dailyGoal = intSetting("focus.dailyGoalMinutes", 120, 10, 960);
        int weeklyGoal = intSetting(WEEKLY_GOAL_KEY, dailyGoal * 7, 50, 6720);
        int taskGoal = intSetting(TASK_GOAL_KEY, 5, 1, 50);
        addGoalRow(0, "Daily focus",
                DateUtils.duration(stats.getStudyMinutesToday()) + " / " + DateUtils.duration(dailyGoal),
                percent(stats.getStudyMinutesToday(), dailyGoal), "Focus",
                e -> frame.startFocus(null, null));
        addGoalRow(1, "Weekly focus",
                DateUtils.duration(stats.getStudyMinutesWeek()) + " / " + DateUtils.duration(weeklyGoal),
                percent(stats.getStudyMinutesWeek(), weeklyGoal), "Study Manager",
                e -> frame.showStudyTab("tasks"));
        addGoalRow(2, "Tasks today",
                stats.getTasksCompletedToday() + " / " + taskGoal + " tasks",
                percent(stats.getTasksCompletedToday(), taskGoal), "Calendar",
                e -> frame.navigate(AppConfig.PAGE_CALENDAR));
    }

    private void buildGoalsList(DashboardStats stats) {
        List<Goal> goals = new ArrayList<Goal>(safe(stats.getGoals()));
        Collections.sort(goals, new Comparator<Goal>() {
            @Override
            public int compare(Goal first, Goal second) {
                boolean firstOpen = first.getStatus() != GoalStatus.COMPLETED
                        && first.getStatus() != GoalStatus.CANCELLED;
                boolean secondOpen = second.getStatus() != GoalStatus.COMPLETED
                        && second.getStatus() != GoalStatus.CANCELLED;
                if (firstOpen != secondOpen) {
                    return firstOpen ? -1 : 1;
                }
                if (first.getDueDate() == null) {
                    return second.getDueDate() == null ? 0 : 1;
                }
                if (second.getDueDate() == null) {
                    return -1;
                }
                return first.getDueDate().compareTo(second.getDueDate());
            }
        });
        if (goals.size() > 6) {
            goals = new ArrayList<Goal>(goals.subList(0, 6));
        }
        fill(goalsListBody, goals, this::goalRow,
                "target", "No goals yet", "Create a goal to track your progress.",
                "Add goal", () -> actions.addGoal(this));
    }

    private RoundPanel goalRow(Goal goal) {
        RoundPanel row = rowPanel();
        JPanel info = transparent(new GridBagLayout());
        addAt(info, Ui.title(text(goal.getName(), "Untitled goal")), 0, 0, 0);
        String detail = text(goal.getSubjectName(), "No subject")
                + "  ·  " + (goal.getDueDate() == null
                        ? "No deadline"
                        : DateUtils.friendlyDate(goal.getDueDate()));
        addAt(info, Ui.subtitle(detail), 1, 4, 0);
        addAt(info, progressRow(goal.getProgress(), goal.getProgress() >= 100), 2, 6, 0);
        info.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                actions.editGoal(HomePanel.this, goal);
            }
        });
        row.add(info, BorderLayout.CENTER);

        JPanel trailing = transparent(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        trailing.add(goalStatusBadge(goal.getStatus()));
        JButton edit = Ui.iconButton(Icons.get("edit", 14), "Edit goal");
        edit.addActionListener(e -> actions.editGoal(this, goal));
        trailing.add(edit);
        row.add(trailing, BorderLayout.EAST);
        return row;
    }

    private Badge goalStatusBadge(GoalStatus status) {
        if (status == GoalStatus.COMPLETED) {
            return new Badge(status.displayName(), ThemeManager.successBackground(), ThemeManager.successForeground());
        }
        if (status == GoalStatus.PAUSED) {
            return new Badge(status.displayName(), ThemeManager.warningBackground(), ThemeManager.warningForeground());
        }
        if (status == GoalStatus.CANCELLED) {
            return new Badge(status.displayName(), ThemeManager.neutralBackground(), ThemeManager.neutralForeground());
        }
        return new Badge(status == null ? GoalStatus.ACTIVE.displayName() : status.displayName(),
                ThemeManager.infoBackground(), ThemeManager.infoForeground());
    }

    private void addGoalRow(int row, String caption, String valueText, int progress,
            String shortcut, ActionListener listener) {
        RoundPanel item = rowPanel();
        item.setBorder(new EmptyBorder(10, 12, 10, 12));
        item.setLayout(new BorderLayout(12, 8));
        JPanel info = transparent(new GridBagLayout());
        addAt(info, Ui.subtitle(caption + "  ·  " + valueText), 0, 0, 0);
        addAt(info, progressRow(progress, progress >= 100), 1, 6, 0);
        item.add(info, BorderLayout.CENTER);
        JButton shortcutButton = Ui.ghost(shortcut, Icons.get("chevron-right", 14));
        shortcutButton.addActionListener(listener);
        item.add(shortcutButton, BorderLayout.EAST);
        addAt(goalsBody, item, row, 0, row == 2 ? 0 : 8);
    }

    private void editGoals() {
        int dailyGoal = intSetting("focus.dailyGoalMinutes", 120, 10, 960);
        int weeklyGoal = intSetting(WEEKLY_GOAL_KEY, dailyGoal * 7, 50, 6720);
        int taskGoal = intSetting(TASK_GOAL_KEY, 5, 1, 50);
        StudyGoalDialog.GoalValues values = StudyGoalDialog.open(this, dailyGoal, weeklyGoal, taskGoal);
        if (values == null) {
            return;
        }
        context.getSettingsService().set("focus.dailyGoalMinutes", String.valueOf(values.getDailyMinutes()));
        context.getSettingsService().set(WEEKLY_GOAL_KEY, String.valueOf(values.getWeeklyMinutes()));
        context.getSettingsService().set(TASK_GOAL_KEY, String.valueOf(values.getTaskGoal()));
        frame.showNotification("Study goals updated", false);
    }

    private int intSetting(String key, int fallback, int min, int max) {
        int boundedFallback = Math.max(min, Math.min(max, fallback));
        try {
            int value = Integer.parseInt(context.getSettingsService().get(key, String.valueOf(boundedFallback)));
            return Math.max(min, Math.min(max, value));
        } catch (RuntimeException e) {
            return boundedFallback;
        }
    }

    private int percent(long value, int goal) {
        return goal <= 0 ? 0 : (int) Math.min(100, value * 100L / goal);
    }

    private boolean isOpenTask(Task task) {
        return task.getStatus() != TaskStatus.COMPLETED && task.getStatus() != TaskStatus.CANCELLED;
    }

    private RoundPanel metric(String caption, String value, String icon, int progress) {
        RoundPanel card = Ui.card();
        card.setArc(14);
        card.setBackground(listBackground());
        card.setBorder(new EmptyBorder(12, 12, 12, 12));
        Ui.installCardHover(card, listBackground(), ThemeManager.hoverBackground());
        card.setPreferredSize(new Dimension(186, progress < 0 ? 100 : 116));
        card.setLayout(new GridBagLayout());

        JPanel top = transparent(new BorderLayout(8, 0));
        top.add(Ui.subtitle(caption), BorderLayout.WEST);
        top.add(new JLabel(Icons.get(icon, 16, ThemeManager.accent())), BorderLayout.EAST);
        addAt(card, top, 0, 0, 0);

        JLabel number = new JLabel(value);
        number.setFont(number.getFont().deriveFont(Font.BOLD, 22f));
        addAt(card, number, 1, 8, 0);

        if (progress >= 0) {
            ProgressStrip strip = new ProgressStrip();
            strip.setValue(progress);
            strip.setPreferredSize(new Dimension(160, 8));
            addAt(card, strip, 2, 10, 0);
        }
        return card;
    }

    private RoundPanel scheduleRow(ScheduleOccurrence occurrence) {
        RoundPanel row = Ui.card();
        row.setArc(12);
        row.setBackground(listBackground());
        row.setBorder(new EmptyBorder(12, 12, 12, 12));
        Ui.installCardHover(row, listBackground(), ThemeManager.hoverBackground());
        row.setLayout(new BorderLayout(0, 0));
        Dimension cardSize = new Dimension(312, 148);
        row.setPreferredSize(cardSize);
        row.setMinimumSize(cardSize);
        row.setMaximumSize(cardSize);

        JPanel stripeHolder = transparent(new BorderLayout());
        stripeHolder.setBorder(new EmptyBorder(12, 0, 12, 12));
        JPanel stripe = new JPanel();
        stripe.setBackground(FormatUtils.color(occurrence.getColor(), ThemeManager.accent()));
        stripe.setPreferredSize(new Dimension(4, 1));
        stripeHolder.add(stripe, BorderLayout.CENTER);
        row.add(stripeHolder, BorderLayout.WEST);

        JPanel info = transparent(new BorderLayout(0, 10));
        info.setBorder(new EmptyBorder(12, 0, 12, 14));
        info.setMinimumSize(new Dimension(0, 122));
        JPanel top = transparent(new GridBagLayout());
        top.setMinimumSize(new Dimension(0, 58));
        addAt(top, wrappedLabel(text(occurrence.getTitle(), "Untitled schedule"),
                getFont().deriveFont(Font.BOLD, 15f), ThemeManager.text()), 0, 0, 0);
        String detail = text(occurrence.getSubjectName(), "No subject")
                + "  ·  " + DateUtils.timeRange(occurrence.getStart(), occurrence.getEnd());
        if (occurrence.getRoom() != null && !occurrence.getRoom().trim().isEmpty()) {
            detail += "  ·  Room " + occurrence.getRoom();
        } else if (occurrence.getTeacher() != null && !occurrence.getTeacher().trim().isEmpty()) {
            detail += "  ·  " + occurrence.getTeacher();
        }
        addAt(top, wrappedLabel(detail, getFont().deriveFont(13f), ThemeManager.muted()), 1, 5, 0);
        info.add(top, BorderLayout.CENTER);

        JPanel meta = transparent(new BorderLayout(8, 0));
        meta.setMinimumSize(new Dimension(0, 34));
        JPanel badges = transparent(new FlowLayout(FlowLayout.LEFT, 6, 0));
        badges.add(priorityBadge(occurrence.getSchedule().getPriority()));
        badges.add(statusBadge(occurrence.getStatus()));
        meta.add(badges, BorderLayout.CENTER);
        JPanel actionButtons = transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        boolean done = occurrence.getStatus() == ScheduleStatus.COMPLETED;
        boolean cancelled = occurrence.getStatus() == ScheduleStatus.CANCELLED;
        boolean focusable = !done && !cancelled && !occurrence.getEnd().isBefore(LocalDateTime.now());
        if (focusable) {
            String tooltip = occurrence.getStatus() == ScheduleStatus.IN_PROGRESS
                    ? "Continue focus"
                    : "Start focus";
            JButton focus = Ui.iconButton(Icons.get("clock", 14, ThemeManager.accent()), tooltip);
            focus.addActionListener(e -> frame.startFocus(occurrence.getSchedule().getSubjectId(), null));
            focus.addMouseListener(consumeClicks());
            actionButtons.add(focus);
        }
        JToggleButton toggle = new JToggleButton(Icons.get("check", 14, done ? Color.WHITE : ThemeManager.muted()));
        toggle.setSelected(done);
        toggle.setToolTipText(done ? "Mark as upcoming" : "Mark as completed");
        toggle.setBorderPainted(false);
        toggle.setContentAreaFilled(true);
        toggle.setOpaque(true);
        toggle.setBackground(done ? ThemeManager.accent() : listBackground());
        toggle.setBorder(new EmptyBorder(6, 8, 6, 8));
        toggle.setPreferredSize(new Dimension(34, 34));
        toggle.addMouseListener(consumeClicks());
        toggle.addActionListener(e -> context.getScheduleService().setOccurrenceStatus(
                occurrence.getId(), occurrence.getStart(),
                occurrence.getStatus() == ScheduleStatus.COMPLETED
                        ? ScheduleStatus.UPCOMING
                        : ScheduleStatus.COMPLETED));
        actionButtons.add(toggle);
        meta.add(actionButtons, BorderLayout.EAST);
        info.add(meta, BorderLayout.SOUTH);
        row.add(info, BorderLayout.CENTER);

        row.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                actions.showScheduleDetail(HomePanel.this, occurrence);
            }
        });
        return row;
    }

    private RoundPanel taskRow(Task task) {
        RoundPanel row = rowPanel();
        JCheckBox check = new JCheckBox();
        check.setSelected(task.getStatus() == TaskStatus.COMPLETED);
        check.setToolTipText("Toggle task completion");
        check.setOpaque(false);
        check.setBorder(new EmptyBorder(0, 0, 0, 10));
        check.addActionListener(e -> actions.toggleTask(this, task));
        row.add(check, BorderLayout.WEST);

        JPanel info = transparent(new GridBagLayout());
        addAt(info, Ui.title(text(task.getTitle(), "Untitled task")), 0, 0, 0);
        addAt(info, Ui.subtitle(text(task.getSubjectName(), "No subject")
                + "  ·  " + DateUtils.dueLabel(task.getDueAt())), 1, 4, 0);
        row.add(info, BorderLayout.CENTER);

        JPanel trailing = transparent(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        trailing.add(priorityBadge(task.getPriority()));
        trailing.add(taskBadge(task.getStatus()));
        JButton edit = Ui.iconButton(Icons.get("edit", 14), "Edit task");
        edit.addActionListener(e -> actions.editTask(this, task));
        trailing.add(edit);
        JButton delete = Ui.iconButton(Icons.get("trash", 14), "Delete task");
        delete.addActionListener(e -> actions.deleteTask(this, task));
        trailing.add(delete);
        JButton detail = Ui.iconButton(Icons.get("info", 14), "Task details");
        detail.addActionListener(e -> actions.showTaskDetail(this, task));
        trailing.add(detail);
        row.add(trailing, BorderLayout.EAST);
        return row;
    }

    private RoundPanel deadlineRow(Task task) {
        RoundPanel row = rowPanel();
        JPanel info = transparent(new GridBagLayout());
        addAt(info, Ui.title(text(task.getTitle(), "Untitled task")), 0, 0, 0);
        addAt(info, Ui.subtitle(text(task.getSubjectName(), "No subject")
                + "  ·  " + DateUtils.dueLabel(task.getDueAt())), 1, 4, 0);
        row.add(info, BorderLayout.CENTER);
        JPanel trailing = transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        trailing.add(deadlineBadge(task.getDueAt()));
        trailing.add(priorityBadge(task.getPriority()));
        row.add(trailing, BorderLayout.EAST);
        row.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                actions.showTaskDetail(HomePanel.this, task);
            }
        });
        return row;
    }

    private RoundPanel updateRow(ActivityLog log) {
        RoundPanel row = rowPanel();
        JPanel info = transparent(new BorderLayout(8, 0));
        info.add(new JLabel(Icons.get(entityIcon(log.getEntityType()), 14, ThemeManager.accent())),
                BorderLayout.WEST);
        info.add(Ui.muted(text(log.getSummary(), log.getAction()) + "  ·  "
                + DateUtils.time(log.getCreatedAt())), BorderLayout.CENTER);
        row.add(info, BorderLayout.CENTER);

        JButton delete = Ui.iconButton(Icons.get("trash", 14), "Delete this update");
        delete.addActionListener(e -> deleteRecentUpdate(log));
        JPanel trailing = transparent(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        trailing.add(delete);
        row.add(trailing, BorderLayout.EAST);
        return row;
    }

    private void deleteRecentUpdate(ActivityLog log) {
        if (!Dialogs.confirm(this, "Delete update", "Remove this recent update?")) {
            return;
        }
        context.getStatisticsService().deleteActivity(log.getId());
        frame.showNotification("Recent update deleted", false);
    }

    private void clearRecentUpdates() {
        if (!Dialogs.confirm(this, "Clear history", "Delete all recent updates? This cannot be undone.")) {
            return;
        }
        context.getStatisticsService().clearActivityHistory();
        frame.showNotification("Recent updates cleared", false);
    }

    private <T> void fill(JPanel body, List<T> items, RowFactory<T> factory,
            String icon, String emptyTitle, String emptyDescription,
            String actionText, Runnable action) {
        if (items.isEmpty()) {
            addAt(body, emptyStateWithAction(icon, emptyTitle, emptyDescription, actionText, action), 0, 0, 0);
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            addAt(body, factory.row(items.get(i)), i, 0, i == items.size() - 1 ? 0 : 8);
        }
    }

    private <T> void fillWrapped(JPanel body, List<T> items, RowFactory<T> factory,
            String icon, String emptyTitle, String emptyDescription,
            String actionText, Runnable action) {
        if (items.isEmpty()) {
            body.setLayout(new GridBagLayout());
            body.setPreferredSize(new Dimension(0, 208));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.weightx = 1;
            gbc.weighty = 1;
            gbc.anchor = GridBagConstraints.CENTER;
            body.add(emptyStateWithAction(icon, emptyTitle, emptyDescription, actionText, action), gbc);
            return;
        }
        body.setLayout(new WrapLayout(14, 14));
        body.setPreferredSize(null);
        for (T item : items) {
            body.add(factory.row(item));
        }
    }

    private JPanel emptyStateWithAction(String icon, String title, String description,
            String actionText, Runnable action) {
        JPanel panel = transparent(new BorderLayout(0, 12));
        panel.add(Ui.emptyState(Icons.get(icon, 28, ThemeManager.muted()), title, description), BorderLayout.CENTER);
        JPanel actionPanel = transparent(new FlowLayout(FlowLayout.CENTER, 0, 0));
        JButton button = Ui.primary(actionText, Icons.get("plus", 14));
        button.addActionListener(e -> action.run());
        actionPanel.add(button);
        panel.add(actionPanel, BorderLayout.SOUTH);
        return panel;
    }

    private int priorityRank(Priority priority) {
        if (priority == null) {
            return 2;
        }
        switch (priority) {
            case URGENT:
                return 4;
            case HIGH:
                return 3;
            case LOW:
                return 1;
            default:
                return 2;
        }
    }

    private void addAt(JPanel panel, JComponent child, int row, int top, int bottom) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(top, 0, bottom, 0);
        panel.add(child, gbc);
    }

    private JPanel progressRow(int progress, boolean success) {
        JPanel row = transparent(new BorderLayout(8, 0));
        ProgressStrip strip = new ProgressStrip();
        strip.setValue(progress);
        strip.setSuccess(success);
        row.add(strip, BorderLayout.CENTER);
        row.add(Ui.muted(progress + "%"), BorderLayout.EAST);
        row.setPreferredSize(new Dimension(180, 16));
        return row;
    }

    private RoundPanel rowPanel() {
        RoundPanel row = Ui.card();
        row.setArc(12);
        row.setBackground(listBackground());
        row.setBorder(new EmptyBorder(12, 12, 12, 12));
        Ui.installCardHover(row, listBackground(), ThemeManager.hoverBackground());
        row.setLayout(new BorderLayout(12, 8));
        return row;
    }

    private Color listBackground() {
        return ThemeManager.sidebarItemBackground();
    }

    private JPanel transparent(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private MouseAdapter consumeClicks() {
        return new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                e.consume();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                e.consume();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                e.consume();
            }
        };
    }

    private Badge statusBadge(ScheduleStatus status) {
        if (status == ScheduleStatus.COMPLETED) {
            return new Badge(status.displayName(), ThemeManager.successBackground(), ThemeManager.successForeground());
        }
        if (status == ScheduleStatus.IN_PROGRESS) {
            return new Badge(status.displayName(), ThemeManager.infoBackground(), ThemeManager.infoForeground());
        }
        if (status == ScheduleStatus.CANCELLED) {
            return new Badge(status.displayName(), ThemeManager.neutralBackground(), ThemeManager.neutralForeground());
        }
        return new Badge(status == null ? ScheduleStatus.UPCOMING.displayName() : status.displayName(),
                ThemeManager.warningBackground(), ThemeManager.warningForeground());
    }

    private Badge taskBadge(TaskStatus status) {
        if (status == TaskStatus.COMPLETED) {
            return new Badge(status.displayName(), ThemeManager.successBackground(), ThemeManager.successForeground());
        }
        if (status == TaskStatus.IN_PROGRESS) {
            return new Badge(status.displayName(), ThemeManager.infoBackground(), ThemeManager.infoForeground());
        }
        if (status == TaskStatus.CANCELLED) {
            return new Badge(status.displayName(), ThemeManager.neutralBackground(), ThemeManager.neutralForeground());
        }
        return new Badge(status == null ? TaskStatus.NOT_STARTED.displayName() : status.displayName(),
                ThemeManager.warningBackground(), ThemeManager.warningForeground());
    }

    private Badge deadlineBadge(LocalDateTime dueAt) {
        if (dueAt == null) {
            return new Badge("No date", ThemeManager.neutralBackground(), ThemeManager.neutralForeground());
        }
        long minutes = Duration.between(LocalDateTime.now(), dueAt).toMinutes();
        if (minutes < 0) {
            return new Badge("Overdue", ThemeManager.dangerBackground(), ThemeManager.dangerForeground());
        }
        if (minutes == 0) {
            return new Badge("Due now", ThemeManager.dangerBackground(), ThemeManager.dangerForeground());
        }
        if (minutes < 60) {
            return new Badge(minutes + "m left", ThemeManager.dangerBackground(), ThemeManager.dangerForeground());
        }
        if (minutes < 1440) {
            return new Badge((minutes / 60) + "h left", ThemeManager.warningBackground(),
                    ThemeManager.warningForeground());
        }
        long days = minutes / 1440;
        return days <= 2
                ? new Badge(days + "d left", ThemeManager.warningBackground(), ThemeManager.warningForeground())
                : new Badge(days + "d left", ThemeManager.infoBackground(), ThemeManager.infoForeground());
    }

    private Badge priorityBadge(Priority priority) {
        if (priority == Priority.URGENT) {
            return new Badge(priority.displayName(), ThemeManager.dangerBackground(), ThemeManager.dangerForeground());
        }
        if (priority == Priority.HIGH) {
            return new Badge(priority.displayName(), ThemeManager.warningBackground(),
                    ThemeManager.warningForeground());
        }
        if (priority == Priority.LOW) {
            return new Badge(priority.displayName(), ThemeManager.neutralBackground(),
                    ThemeManager.neutralForeground());
        }
        return new Badge(priority == null ? Priority.MEDIUM.displayName() : priority.displayName(),
                ThemeManager.infoBackground(), ThemeManager.infoForeground());
    }

    private String entityIcon(String entityType) {
        if ("schedule".equalsIgnoreCase(entityType)) {
            return "calendar";
        }
        if ("task".equalsIgnoreCase(entityType)) {
            return "list";
        }
        if ("subject".equalsIgnoreCase(entityType)) {
            return "book";
        }
        if ("document".equalsIgnoreCase(entityType)) {
            return "file";
        }
        if ("folder".equalsIgnoreCase(entityType)) {
            return "folder";
        }
        if ("goal".equalsIgnoreCase(entityType)) {
            return "target";
        }
        return "info";
    }

    private JLabel wrappedLabel(String value, Font font, Color color) {
        String escaped = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        JLabel label = new JLabel("<html><body style='width:258px'>" + escaped + "</body></html>");
        label.setFont(font);
        label.setForeground(color);
        label.setVerticalAlignment(SwingConstants.TOP);
        label.setMinimumSize(new Dimension(0, 18));
        return label;
    }

    private String text(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private <T> List<T> safe(List<T> items) {
        return items == null ? Collections.<T>emptyList() : items;
    }

    private boolean isDashboardEvent(String entity) {
        return DataEvents.SUBJECTS.equals(entity) || DataEvents.SCHEDULES.equals(entity)
                || DataEvents.TASKS.equals(entity) || DataEvents.GOALS.equals(entity)
                || DataEvents.DOCUMENTS.equals(entity) || DataEvents.FOLDERS.equals(entity)
                || DataEvents.SETTINGS.equals(entity) || DataEvents.ACTIVITY.equals(entity)
                || DataEvents.POMODORO.equals(entity) || DataEvents.REMINDERS.equals(entity);
    }

    private interface RowFactory<T> {
        JComponent row(T item);
    }
}
