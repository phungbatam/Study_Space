package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.AdvancedStats;
import com.studyworkspace.model.DailyStats;
import com.studyworkspace.model.Reminder;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectStats;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.TagStat;
import com.studyworkspace.model.TopicStudyStats;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.utils.DateUtils;

import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;

public class InsightsPanel extends JPanel implements Refreshable {
    private static final String[] RANGES = { "7 days", "14 days", "30 days", "90 days" };
    private static final String[] HEATMAP_DAYS = { "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "CN" };
    private static final int HEATMAP_WEEKS = 52;

    private final AppContext context;
    private final MainFrame frame;
    private final JButton rangeButton = Ui.ghost(RANGES[0], Icons.get("calendar", 14));
    private final JButton exportButton = Ui.ghost("Export CSV", Icons.get("download", 14));
    private final JLabel totalLabel = valueLabel();
    private final JLabel sessionsLabel = valueLabel();
    private final JLabel averageLabel = valueLabel();
    private final JLabel streakLabel = valueLabel();
    private final JLabel completedLabel = valueLabel();
    private final JLabel scoreLabel = valueLabel();
    private final MinutesChart chart = new MinutesChart();
    private final StudyHeatmap heatmap = new StudyHeatmap();
    private final DefaultTableModel subjectModel = new DefaultTableModel(
            new String[] { "Subject", "Study", "Sessions", "Tasks", "Done", "Progress" }, 0);
    private final DefaultTableModel tagModel = new DefaultTableModel(
            new String[] { "Tag", "Tasks", "Documents", "Focus minutes" }, 0);
    private final DefaultTableModel reminderModel = new DefaultTableModel(
            new String[] { "Task", "Due", "Remind at", "Status" }, 0);
    private final DefaultTableModel topicModel = new DefaultTableModel(
            new String[] { "Topic", "Subject", "Study time", "Sessions", "Avg/session", "Last studied" }, 0);
    private final JTable subjectTable = new JTable(subjectModel);
    private final JTable tagTable = new JTable(tagModel);
    private final JTable reminderTable = new JTable(reminderModel);
    private final JTable topicTable = new JTable(topicModel);
    private final javax.swing.JComboBox<String> subjectFilter = new javax.swing.JComboBox<String>();
    private final JLabel topicSummaryLabel = Ui.muted("");
    private final JButton snoozeButton = Ui.ghost("Snooze 15m", Icons.get("clock", 14));
    private final JButton dismissButton = Ui.ghost("Dismiss", Icons.get("x", 14));

    private int rangeDays = 7;
    private AdvancedStats currentStats;
    private List<Reminder> reminders = new ArrayList<Reminder>();
    private SwingWorker<Snapshot, Void> loader;
    private boolean refreshPending;

    public InsightsPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setLayout(new BorderLayout(0, 18));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 28, 28));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.heading("Insights"), BorderLayout.NORTH);
        header.add(Ui.subtitle("Track study time, task progress, tags, and upcoming reminders."), BorderLayout.SOUTH);
        rangeButton.addActionListener(e -> {
            int index = 0;
            for (int i = 0; i < RANGES.length; i++) {
                if (RANGES[i].equals(rangeButton.getText())) {
                    index = i;
                }
            }
            rangeDays = Integer.parseInt(RANGES[(index + 1) % RANGES.length].split(" ")[0]);
            rangeButton.setText(RANGES[(index + 1) % RANGES.length]);
            refresh();
        });
        subjectFilter.addActionListener(e -> refresh());
        exportButton.addActionListener(e -> exportCsv());
        header.add(Ui.toolbar(rangeButton, exportButton), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        GridBagConstraints centerConstraints = new GridBagConstraints();
        centerConstraints.gridx = 0;
        centerConstraints.weightx = 1;
        centerConstraints.fill = GridBagConstraints.HORIZONTAL;
        centerConstraints.anchor = GridBagConstraints.NORTH;

        centerConstraints.gridy = 0;
        center.add(buildSummary(), centerConstraints);

        JPanel visualizations = new JPanel(new BorderLayout(0, 18));
        visualizations.setOpaque(false);
        RoundPanel chartCard = Ui.card();
        chartCard.setLayout(new BorderLayout(0, 10));
        chartCard.setPreferredSize(new Dimension(760, 240));
        chartCard.setMinimumSize(new Dimension(420, 210));
        chartCard.add(Ui.title("Daily study minutes"), BorderLayout.NORTH);
        chartCard.add(chart, BorderLayout.CENTER);
        chart.setPreferredSize(new Dimension(700, 185));

        RoundPanel heatmapCard = Ui.card();
        heatmapCard.setLayout(new BorderLayout(0, 12));
        heatmapCard.setPreferredSize(new Dimension(1020, 260));
        heatmapCard.setMinimumSize(new Dimension(420, 230));
        JLabel heatmapTitle = Ui.title("52-week study activity");
        heatmapTitle.setBorder(new EmptyBorder(4, 0, 8, 0));
        heatmapCard.add(heatmapTitle, BorderLayout.NORTH);
        heatmapCard.add(heatmap, BorderLayout.CENTER);

        visualizations.add(chartCard, BorderLayout.CENTER);
        visualizations.add(heatmapCard, BorderLayout.SOUTH);
        centerConstraints.gridy = 1;
        centerConstraints.insets = new Insets(18, 0, 0, 0);
        center.add(visualizations, centerConstraints);

        JPanel topicCard = tableCard("Topic study time (actual)", topicTable);
        JPanel topicHeader = new JPanel(new BorderLayout(8,0));
        topicHeader.setOpaque(false);
        topicHeader.add(Ui.muted("Subject filter"), BorderLayout.WEST);
        topicHeader.add(subjectFilter, BorderLayout.CENTER);
        JPanel topicWrap = new JPanel(new BorderLayout(0,8));
        topicWrap.setOpaque(false);
        topicWrap.add(topicHeader, BorderLayout.NORTH);
        topicWrap.add(topicSummaryLabel, BorderLayout.SOUTH);
        topicCard.add(topicWrap, BorderLayout.SOUTH);

        JPanel tables = new JPanel(new GridLayout(1, 3, 18, 18));
        tables.setOpaque(false);
        tables.add(tableCard("Subjects", subjectTable));
        tables.add(topicCard);
        tables.add(tableCard("Tags", tagTable));
        centerConstraints.gridy = 2;
        center.add(tables, centerConstraints);

        JScrollPane scroll = new JScrollPane(center,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getViewport().setBackground(ThemeManager.surface());
        scroll.getVerticalScrollBar().setUnitIncrement(40);
        add(scroll, BorderLayout.CENTER);

        snoozeButton.addActionListener(e -> reminderAction(true));
        dismissButton.addActionListener(e -> reminderAction(false));

        context.getEventBus().subscribe(entity -> {
            if (DataEvents.ACTIVITY.equals(entity) || DataEvents.TASKS.equals(entity)
                    || DataEvents.POMODORO.equals(entity) || DataEvents.REMINDERS.equals(entity)
                    || DataEvents.TAGS.equals(entity) || DataEvents.SUBJECTS.equals(entity)
                    || DataEvents.SETTINGS.equals(entity)) {
                refreshSubjectFilterOptions();
                refresh();
            }
        });
        refreshSubjectFilterOptions();
        refresh();
    }

    private void refreshSubjectFilterOptions() {
        Object cur = subjectFilter.getSelectedItem();
        javax.swing.DefaultComboBoxModel<String> m = new javax.swing.DefaultComboBoxModel<String>();
        m.addElement("All subjects");
        for (Subject s : context.getSubjectService().findAll()) m.addElement(s.getName());
        subjectFilter.setModel(m);
        if (cur != null) subjectFilter.setSelectedItem(cur);
    }

    @Override
    public void refresh() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refresh);
            return;
        }
        if (loader != null) {
            refreshPending = true;
            return;
        }
        loader = new SwingWorker<Snapshot, Void>() {
            @Override
            protected Snapshot doInBackground() throws Exception {
                Snapshot snapshot = new Snapshot();
                snapshot.stats = context.getAdvancedStatsService().report(rangeDays);
                snapshot.heatmapStats = context.getAdvancedStatsService().report(365);
                snapshot.reminders = context.getReminderService().all(50);
                LocalDate to = LocalDate.now();
                LocalDate from = to.minusDays(Math.max(0, rangeDays - 1));
                Integer subjectId = null;
                Object sel = subjectFilter.getSelectedItem();
                if (sel != null && !"All subjects".equals(sel.toString())) {
                    for (Subject sObj : context.getSubjectService().findAll()) {
                        if (sObj.getName().equals(sel.toString())) { subjectId = Integer.valueOf(sObj.getId()); break; }
                    }
                }
                snapshot.topicStats = context.getStudyAnalyticsService().topicStats(from, to, subjectId);
                return snapshot;
            }

            @Override
            protected void done() {
                try {
                    apply(get());
                } catch (Exception e) {
                    Dialogs.error(InsightsPanel.this,
                            e.getMessage() == null ? "Unable to load insights." : e.getMessage());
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

    private JPanel buildSummary() {
        JPanel panel = new JPanel(new GridLayout(2, 3, 12, 12));
        panel.setOpaque(false);
        panel.add(summaryCard("Study time", totalLabel));
        panel.add(summaryCard("Sessions", sessionsLabel));
        panel.add(summaryCard("Daily average", averageLabel));
        panel.add(summaryCard("Streak", streakLabel));
        panel.add(summaryCard("Tasks done", completedLabel));
        panel.add(summaryCard("Focus score", scoreLabel));
        return panel;
    }

    private RoundPanel summaryCard(String title, JLabel value) {
        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 6));
        card.add(Ui.subtitle(title), BorderLayout.NORTH);
        value.setFont(value.getFont().deriveFont(Font.BOLD, 22f));
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private RoundPanel tableCard(String title, JTable table) {
        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setPreferredSize(new Dimension(320, 260));
        card.setMinimumSize(new Dimension(260, 220));
        card.add(Ui.title(title), BorderLayout.NORTH);
        Ui.styleTable(table);
        JScrollPane pane = Ui.scroll(table);
        pane.getVerticalScrollBar().setUnitIncrement(40);
        card.add(pane, BorderLayout.CENTER);
        return card;
    }

    private RoundPanel reminderCard() {
        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setPreferredSize(new Dimension(320, 260));
        card.setMinimumSize(new Dimension(260, 220));
        card.add(Ui.title("Reminders"), BorderLayout.NORTH);
        Ui.styleTable(reminderTable);
        JScrollPane pane = Ui.scroll(reminderTable);
        pane.getVerticalScrollBar().setUnitIncrement(40);
        card.add(pane, BorderLayout.CENTER);
        JPanel buttons = Ui.toolbar(snoozeButton, dismissButton);
        buttons.setBorder(new EmptyBorder(8, 0, 0, 0));
        card.add(buttons, BorderLayout.SOUTH);
        return card;
    }

    private void apply(Snapshot snapshot) {
        AdvancedStats stats = snapshot.stats;
        currentStats = stats;
        totalLabel.setText(DateUtils.duration(stats.getTotalStudyMinutes()));
        sessionsLabel.setText(String.valueOf(stats.getTotalSessions()));
        averageLabel.setText(DateUtils.duration(stats.getAverageDailyMinutes()));
        streakLabel.setText(stats.getStreakDays() + " days");
        completedLabel.setText(String.valueOf(stats.getTasksCompleted()));
        scoreLabel.setText(focusScore(stats) + " / 100");
        chart.setDays(stats.getDays());
        heatmap.setDays(snapshot.heatmapStats == null
                ? stats.getDays() : snapshot.heatmapStats.getDays());

        subjectModel.setRowCount(0);
        for (SubjectStats subject : stats.getSubjects()) {
            subjectModel.addRow(new Object[] {
                    subject.getSubjectName(),
                    DateUtils.duration(subject.getTotalMinutes()),
                    Integer.valueOf(subject.getTotalSessions()),
                    Integer.valueOf(subject.getTotalTasks()),
                    Integer.valueOf(subject.getCompletedTasks()),
                    Integer.valueOf(subject.getProgress())
            });
        }

        topicModel.setRowCount(0);
        List<TopicStudyStats> topicStats = snapshot.topicStats == null ? java.util.Collections.<TopicStudyStats>emptyList() : snapshot.topicStats;
        long totalTopicMinutes = 0;
        for (TopicStudyStats row : topicStats) {
            totalTopicMinutes += row.getTotalMinutes();
            topicModel.addRow(new Object[] {
                    row.getTopicName().isEmpty() ? ("Topic #" + row.getTopicId()) : row.getTopicName(),
                    row.getSubjectName(),
                    DateUtils.duration(row.getTotalMinutes()),
                    Integer.valueOf(row.getSessionCount()),
                    DateUtils.duration(row.getAverageMinutes()),
                    row.getLastStudiedAt() == null ? "?" : DateUtils.format(row.getLastStudiedAt(), "yyyy-MM-dd HH:mm")
            });
        }
        topicSummaryLabel.setText(topicStats.isEmpty() ? "No topic study sessions in range." :
                ("Topics studied: " + topicStats.size() + "  ?  Total: " + DateUtils.duration(totalTopicMinutes)));

        tagModel.setRowCount(0);
        for (TagStat tag : stats.getTags()) {
            tagModel.addRow(new Object[] {
                    tag.getName(),
                    Integer.valueOf(tag.getTaskCount()),
                    Integer.valueOf(tag.getDocumentCount()),
                    DateUtils.duration(tag.getStudyMinutes())
            });
        }

        reminders = snapshot.reminders == null ? Collections.<Reminder>emptyList() : snapshot.reminders;
        reminderModel.setRowCount(0);
        for (Reminder reminder : reminders) {
            reminderModel.addRow(new Object[] {
                    reminder.getTaskTitle(),
                    DateUtils.format(reminder.getDueAt(), "MMM d HH:mm"),
                    DateUtils.format(reminder.getRemindAt(), "MMM d HH:mm"),
                    reminder.getStatus().name()
            });
        }
        revalidate();
        repaint();
    }

    private void exportCsv() {
        if (currentStats == null) {
            Dialogs.error(this, "Insights are still loading.");
            return;
        }
        try {
            Path directory = AppConfig.getUserDataDir().resolve("exports");
            Files.createDirectories(directory);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            Path file = directory.resolve("insights-" + stamp + ".csv");
            StringBuilder content = new StringBuilder("\uFEFF");
            content.append("Section,Field,Value\n");
            content.append("Summary,From,").append(csvValue(currentStats.getFrom())).append('\n');
            content.append("Summary,To,").append(csvValue(currentStats.getTo())).append('\n');
            content.append("Summary,Study minutes,").append(currentStats.getTotalStudyMinutes()).append('\n');
            content.append("Summary,Sessions,").append(currentStats.getTotalSessions()).append('\n');
            content.append("Summary,Tasks completed,").append(currentStats.getTasksCompleted()).append('\n');
            content.append("Summary,Daily average minutes,").append(currentStats.getAverageDailyMinutes()).append('\n');
            content.append("Summary,Streak days,").append(currentStats.getStreakDays()).append('\n');
            content.append("Summary,Best day minutes,").append(currentStats.getBestDayMinutes()).append('\n');

            content.append("Daily,Date,Study minutes,Sessions,Tasks completed\n");
            for (DailyStats day : currentStats.getDays()) {
                content.append("Daily,").append(csvValue(day.getDate())).append(',')
                        .append(day.getStudyMinutes()).append(',')
                        .append(day.getSessions()).append(',')
                        .append(day.getTasksCompleted()).append('\n');
            }

            content.append("Subjects,Subject,Study minutes,Sessions,Tasks,Done,Progress\n");
            for (SubjectStats subject : currentStats.getSubjects()) {
                content.append("Subjects,").append(csvValue(subject.getSubjectName())).append(',')
                        .append(subject.getTotalMinutes()).append(',')
                        .append(subject.getTotalSessions()).append(',')
                        .append(subject.getTotalTasks()).append(',')
                        .append(subject.getCompletedTasks()).append(',')
                        .append(subject.getProgress()).append('\n');
            }

            content.append("Tags,Tag,Tasks,Documents,Focus minutes,Color\n");
            for (TagStat tag : currentStats.getTags()) {
                content.append("Tags,").append(csvValue(tag.getName())).append(',')
                        .append(tag.getTaskCount()).append(',')
                        .append(tag.getDocumentCount()).append(',')
                        .append(tag.getStudyMinutes()).append(',')
                        .append(csvValue(tag.getColor())).append('\n');
            }

            content.append("Reminders,Task,Due,Remind at,Status\n");
            for (Reminder reminder : reminders) {
                content.append("Reminders,").append(csvValue(reminder.getTaskTitle())).append(',')
                        .append(csvValue(reminder.getDueAt())).append(',')
                        .append(csvValue(reminder.getRemindAt())).append(',')
                        .append(csvValue(reminder.getStatus())).append('\n');
            }

            Files.write(file, content.toString().getBytes(StandardCharsets.UTF_8));
            frame.showNotification("Exported " + file.getFileName(), false);
        } catch (IOException e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to export insights." : e.getMessage());
        }
    }

    private static String csvValue(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    private void reminderAction(boolean snooze) {
        int row = reminderTable.getSelectedRow();
        if (row < 0 || row >= reminders.size()) {
            Dialogs.error(this, "Select a reminder first.");
            return;
        }
        Reminder reminder = reminders.get(row);
        if (snooze) {
            context.getReminderService().snooze(reminder.getId(), 15);
            frame.showNotification("Reminder snoozed for 15 minutes", false);
        } else {
            context.getReminderService().dismiss(reminder.getId());
            frame.showNotification("Reminder dismissed", false);
        }
        refresh();
    }

    private static JLabel valueLabel() {
        JLabel label = new JLabel("0");
        label.setForeground(ThemeManager.text());
        return label;
    }

    private static int focusScore(AdvancedStats stats) {
        int study = Math.min(40, stats.getAverageDailyMinutes() / 3);
        int streak = Math.min(30, stats.getStreakDays() * 5);
        int tasks = Math.min(30, stats.getTasksCompleted() * 3);
        return Math.max(0, Math.min(100, study + streak + tasks));
    }

    private static final class Snapshot {
        private AdvancedStats stats;
        private AdvancedStats heatmapStats;
        private List<Reminder> reminders;
        private List<TopicStudyStats> topicStats;
    }

    private static final class MinutesChart extends JPanel {
        private List<DailyStats> days = new ArrayList<DailyStats>();
        private int hoverIndex = -1;

        private MinutesChart() {
            setOpaque(false);
            setToolTipText("");
            addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                @Override
                public void mouseMoved(java.awt.event.MouseEvent e) {
                    int next = indexAt(e.getX());
                    if (next != hoverIndex) {
                        hoverIndex = next;
                        repaint();
                    }
                }
            });
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    hoverIndex = -1;
                    repaint();
                }
            });
        }

        private int indexAt(int x) {
            if (days.isEmpty()) {
                return -1;
            }
            int left = 44;
            int right = 12;
            int plotWidth = Math.max(1, getWidth() - left - right);
            double slot = plotWidth / (double) days.size();
            int index = (int) Math.floor((x - left) / slot);
            return index >= 0 && index < days.size() ? index : -1;
        }

        @Override
        public String getToolTipText(java.awt.event.MouseEvent event) {
            int index = indexAt(event.getX());
            if (index < 0 || index >= days.size()) {
                return null;
            }
            DailyStats day = days.get(index);
            return (day.getDate() == null ? "" : DateUtils.friendlyDate(day.getDate()) + ": ")
                    + DateUtils.duration(day.getStudyMinutes()) + " studied";
        }

        private void setDays(List<DailyStats> days) {
            this.days = days == null ? new ArrayList<DailyStats>() : days;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            int left = 44;
            int right = 12;
            int top = 12;
            int bottom = 32;
            int plotWidth = Math.max(1, width - left - right);
            int plotHeight = Math.max(1, height - top - bottom);
            if (days.isEmpty()) {
                g.setColor(ThemeManager.muted());
                g.drawString("No activity in this period", left + 8, top + plotHeight / 2);
                g.dispose();
                return;
            }

            int max = 1;
            for (DailyStats day : days) {
                max = Math.max(max, day.getStudyMinutes());
            }
            Color muted = ThemeManager.muted();
            g.setColor(muted);
            for (int i = 0; i <= 2; i++) {
                int y = top + plotHeight - (plotHeight * i / 2);
                g.drawLine(left, y, left + plotWidth, y);
                g.drawString(String.valueOf(max * i / 2), 8, y + 4);
            }

            double slot = plotWidth / (double) days.size();
            double barWidth = Math.max(2, slot * 0.62);
            Color accent = ThemeManager.accent();
            if (hoverIndex >= 0 && hoverIndex < days.size()) {
                int guideX = (int) Math.round(left + slot * hoverIndex + slot / 2);
                g.setColor(ThemeManager.blend(accent, ThemeManager.border(), 0.55));
                g.drawLine(guideX, top, guideX, top + plotHeight);
            }
            int labelEvery = Math.max(1, (int) Math.ceil(days.size() / Math.max(1, plotWidth / 70.0)));
            int hoveredX = -1;
            int hoveredY = -1;
            int hoveredMinutes = 0;
            for (int i = 0; i < days.size(); i++) {
                DailyStats day = days.get(i);
                int barHeight = (int) Math.round(plotHeight * day.getStudyMinutes() / (double) max);
                int x = (int) Math.round(left + slot * i + (slot - barWidth) / 2);
                int y = top + plotHeight - barHeight;
                boolean hovered = i == hoverIndex;
                Color from = hovered
                        ? ThemeManager.blend(accent, Color.WHITE, 0.24) : accent;
                Color to = ThemeManager.blend(from, Color.WHITE, 0.36);
                g.setPaint(new GradientPaint(x, y, from, x, y + barHeight, to));
                g.fillRoundRect(x, Math.max(top, y), (int) barWidth, Math.max(1, barHeight), 5, 5);
                if (hovered) {
                    hoveredX = x;
                    hoveredY = y;
                    hoveredMinutes = day.getStudyMinutes();
                }
                if (i % labelEvery == 0 || i == days.size() - 1) {
                    g.setColor(muted);
                    String label = day.getDate() == null ? "" : String.valueOf(day.getDate().getDayOfMonth());
                    g.drawString(label, x, height - 10);
                }
            }
            if (hoveredX >= 0) {
                String value = hoveredMinutes + "m";
                FontMetrics metrics = g.getFontMetrics();
                int pillWidth = metrics.stringWidth(value) + 14;
                int pillX = Math.max(left, Math.min(width - pillWidth - right,
                        hoveredX + (int) barWidth / 2 - pillWidth / 2));
                int pillY = Math.max(2, hoveredY - 24);
                g.setColor(ThemeManager.accentBackground());
                g.fillRoundRect(pillX, pillY, pillWidth, 18, 9, 9);
                g.setColor(ThemeManager.accentForeground());
                g.drawString(value, pillX + 7, pillY + 13);
            }
            g.dispose();
        }
    }

    private static final class StudyHeatmap extends JPanel {
        private static final int CELL = 14;
        private static final int GAP = 2;
        private static final int TOP = 24;
        private static final int LABEL_WIDTH = 38;

        private final Map<LocalDate, DailyStats> days = new HashMap<LocalDate, DailyStats>();
        private final List<Cell> cells = new ArrayList<Cell>();
        private final HeatmapGrid grid;
        private final DayLabels dayLabels;

        private StudyHeatmap() {
            setLayout(new BorderLayout(8, 0));
            setOpaque(false);
            grid = new HeatmapGrid(days, cells);
            dayLabels = new DayLabels();
            JScrollPane scroller = new JScrollPane(grid,
                    JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            scroller.setBorder(null);
            scroller.setOpaque(false);
            scroller.getViewport().setOpaque(false);
            scroller.getViewport().setBackground(ThemeManager.surface());
            scroller.getHorizontalScrollBar().setUnitIncrement(32);
            JPanel legend = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
            legend.setOpaque(false);
            legend.add(Ui.muted("Less"));
            int[] samples = { 0, 20, 60, 120, 240 };
            for (int minutes : samples) {
                JPanel swatch = new JPanel();
                swatch.setOpaque(true);
                swatch.setBackground(heatColor(minutes));
                swatch.setPreferredSize(new Dimension(12, 12));
                legend.add(swatch);
            }
            legend.add(Ui.muted("More"));
            add(dayLabels, BorderLayout.WEST);
            add(scroller, BorderLayout.CENTER);
            add(legend, BorderLayout.SOUTH);
            setPreferredSize(new Dimension(1000, gridHeight() + 30));
            setMinimumSize(new Dimension(240, gridHeight() + 30));
        }

        private void setDays(List<DailyStats> values) {
            days.clear();
            cells.clear();
            if (values != null) {
                for (DailyStats day : values) {
                    if (day == null || day.getDate() == null) {
                        continue;
                    }
                    days.put(day.getDate(), day);
                }
            }
            dayLabels.repaint();
            grid.repaint();
        }

        private static int gridWidth() {
            return HEATMAP_WEEKS * (CELL + GAP) + 12;
        }

        private static int gridHeight() {
            return TOP + HEATMAP_DAYS.length * CELL + (HEATMAP_DAYS.length - 1) * GAP + 12;
        }

        private static Color heatColor(int minutes) {
            Color[] palette;
            if (ThemeManager.isDark()) {
                palette = new Color[] {
                        new Color(0x2A3140), new Color(0x3B4563), new Color(0x52629B),
                        new Color(0x6C7FD6), new Color(0xA8B8FF)
                };
            } else {
                palette = new Color[] {
                        new Color(0xE8ECF3), new Color(0xC9D4FA), new Color(0x93A6F2),
                        new Color(0x5B70DE), new Color(0x3530A3)
                };
            }
            int level;
            if (minutes <= 0) {
                level = 0;
            } else if (minutes <= 30) {
                level = 1;
            } else if (minutes <= 90) {
                level = 2;
            } else if (minutes <= 180) {
                level = 3;
            } else {
                level = 4;
            }
            return palette[level];
        }

        private static final class HeatmapGrid extends JPanel {
            private final Map<LocalDate, DailyStats> days;
            private final List<Cell> cells;
            private LocalDate hoverDate;

            private HeatmapGrid(Map<LocalDate, DailyStats> days, List<Cell> cells) {
                this.days = days;
                this.cells = cells;
                setOpaque(false);
                setToolTipText("");
                setPreferredSize(new Dimension(gridWidth(), gridHeight()));
                addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                    @Override
                    public void mouseMoved(java.awt.event.MouseEvent e) {
                        LocalDate next = null;
                        for (Cell cell : cells) {
                            if (cell.bounds.contains(e.getPoint())) {
                                next = cell.date;
                                break;
                            }
                        }
                        if (next != hoverDate) {
                            hoverDate = next;
                            repaint();
                        }
                    }
                });
                addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseExited(java.awt.event.MouseEvent e) {
                        hoverDate = null;
                        repaint();
                    }
                });
            }

            @Override
            public String getToolTipText(MouseEvent event) {
                for (Cell cell : cells) {
                    if (!cell.bounds.contains(event.getPoint())) {
                        continue;
                    }
                    DailyStats day = days.get(cell.date);
                    int minutes = day == null ? 0 : day.getStudyMinutes();
                    int sessions = day == null ? 0 : day.getSessions();
                    return DateUtils.friendlyDate(cell.date) + ": " + DateUtils.duration(minutes)
                            + ", " + sessions + " sessions";
                }
                return null;
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                cells.clear();
                LocalDate start = DateUtils.weekStart(LocalDate.now()).minusWeeks(HEATMAP_WEEKS - 1L);

                Font originalFont = g.getFont();
                g.setFont(originalFont.deriveFont(Font.PLAIN, 10f));
                g.setColor(ThemeManager.muted());
                Month lastMonth = null;
                for (int week = 0; week < HEATMAP_WEEKS; week++) {
                    LocalDate weekStart = start.plusDays(week * 7L);
                    if (lastMonth != weekStart.getMonth()) {
                        String label = weekStart.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
                        g.drawString(label, week * (CELL + GAP), 12);
                        lastMonth = weekStart.getMonth();
                    }
                }
                g.setFont(originalFont);

                for (int week = 0; week < HEATMAP_WEEKS; week++) {
                    for (int dayOfWeek = 0; dayOfWeek < HEATMAP_DAYS.length; dayOfWeek++) {
                        LocalDate date = start.plusDays(week * 7L + dayOfWeek);
                        Rectangle bounds = new Rectangle(week * (CELL + GAP),
                                TOP + dayOfWeek * (CELL + GAP), CELL, CELL);
                        DailyStats day = days.get(date);
                        int minutes = day == null ? 0 : day.getStudyMinutes();
                        g.setColor(heatColor(minutes));
                        g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 4, 4);
                        if (date.equals(hoverDate)) {
                            g.setColor(ThemeManager.accent());
                            g.setStroke(new java.awt.BasicStroke(1.5f));
                            g.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 4, 4);
                        }
                        cells.add(new Cell(date, bounds));
                    }
                }
                g.dispose();
            }
        }

        private static final class DayLabels extends JPanel {
            private DayLabels() {
                setOpaque(false);
                setPreferredSize(new Dimension(LABEL_WIDTH, gridHeight()));
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Font originalFont = g.getFont();
                g.setFont(originalFont.deriveFont(Font.PLAIN, 9f));
                g.setColor(ThemeManager.muted());
                for (int day = 0; day < HEATMAP_DAYS.length; day++) {
                    int y = TOP + day * (CELL + GAP) + CELL / 2 + 3;
                    g.drawString(HEATMAP_DAYS[day], 2, y);
                }
                g.setFont(originalFont);
                g.dispose();
            }
        }

        private static final class Cell {
            private final LocalDate date;
            private final Rectangle bounds;

            private Cell(LocalDate date, Rectangle bounds) {
                this.date = date;
                this.bounds = bounds;
            }
        }
    }
}
