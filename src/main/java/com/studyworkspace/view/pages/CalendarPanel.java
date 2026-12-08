package com.studyworkspace.view.pages;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GradientPaint;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.model.Priority;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Badge;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SegmentedControl;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;

public class CalendarPanel extends JPanel implements Refreshable {
    private static final int DAY_MODE = 0;
    private static final int WEEK_MODE = 1;
    private static final int MONTH_MODE = 2;
    private static final int HOUR_START = 7;
    private static final int HOUR_END = 22;
    private static final int HOUR_HEIGHT = 64;
    private static final int GUTTER_WIDTH = 64;
    private static final int DAY_HEIGHT = (HOUR_END - HOUR_START) * HOUR_HEIGHT + 20;

    private final AppContext context;
    private final ActionController actions;
    private final MainFrame frame;
    private final JPanel body = new JPanel(new BorderLayout());
    private final JLabel modeLabel = Ui.subtitle("Day view");
    private final JLabel periodLabel = Ui.subtitle("");
    private final SegmentedControl modeControl = new SegmentedControl(
            new String[] { "Day", "Week", "Month" }, DAY_MODE);
    private final javax.swing.JComboBox<String> subjectFilter = new javax.swing.JComboBox<String>();
    private final javax.swing.JComboBox<String> topicFilter = new javax.swing.JComboBox<String>();

    private LocalDate selectedDate = LocalDate.now();
    private int mode = DAY_MODE;
    private SwingWorker<List<ScheduleOccurrence>, Void> loader;
    private LoadRequest pending;
    private final Timer clockTimer = new Timer(60000, e -> {
        if (isVisible()) {
            repaint();
        }
    });

    public CalendarPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.actions = new ActionController(context, frame);
        this.frame = frame;
        setLayout(new BorderLayout(0, 18));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 28, 28));
        modeLabel.setFont(modeLabel.getFont().deriveFont(Font.BOLD, 13f));
        modeLabel.setForeground(ThemeManager.accent());
        body.setOpaque(false);

        add(buildHeader(), BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);

        modeControl.onSelectionChanged(index -> {
            mode = index;
            updateHeader();
            refresh();
        });
        subjectFilter.addActionListener(e -> { refreshTopicFilter(); refresh(); });
        topicFilter.addActionListener(e -> refresh());
        context.getEventBus().subscribe(entity -> {
            if (DataEvents.SCHEDULES.equals(entity) || DataEvents.SUBJECTS.equals(entity)
                    || DataEvents.TIMETABLES.equals(entity)) {
                refresh();
            }
        });
        refreshFilters();
        updateHeader();
        refresh();
        clockTimer.start();
    }

    @Override
    public void refresh() {
        LoadRequest request = new LoadRequest(mode, selectedDate);
        if (loader != null) {
            pending = request;
            return;
        }
        startLoad(request);
    }

    private JComponent buildHeader() {
        RoundPanel header = Ui.card();
        header.setArc(18);
        header.setLayout(new BorderLayout(0, 12));

        JPanel top = transparent(new BorderLayout(16, 0));
        JPanel identity = transparent(new FlowLayout(FlowLayout.LEFT, 12, 0));
        identity.add(Ui.heading("Calendar"));
        identity.add(modeLabel);
        top.add(identity, BorderLayout.WEST);

        JPanel controls = transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton previous = Ui.ghost("Previous", Icons.get("chevron-left", 16, ThemeManager.muted()));
        previous.setToolTipText("Previous period");
        previous.addActionListener(e -> navigate(-1));
        JButton today = Ui.ghost("Today", Icons.get("calendar", 16, ThemeManager.accent()));
        today.addActionListener(e -> goToToday());
        JButton next = Ui.ghost("Next", Icons.get("chevron-right", 16, ThemeManager.muted()));
        next.setToolTipText("Next period");
        next.addActionListener(e -> navigate(1));
        JButton timetable = Ui.ghost("Timetable", Icons.get("grid", 16, ThemeManager.accent()));
        timetable.addActionListener(e -> frame.navigate(AppConfig.PAGE_TIMETABLE));
        JButton add = Ui.primary("Add schedule", Icons.get("plus", 16, Color.WHITE));
        add.addActionListener(e -> actions.addSchedule(this, selectedDate));
        controls.add(previous);
        controls.add(today);
        controls.add(next);
        controls.add(timetable);
        controls.add(new JLabel("Subject:"));
        controls.add(subjectFilter);
        controls.add(new JLabel("Topic:"));
        controls.add(topicFilter);
        controls.add(add);
        top.add(controls, BorderLayout.EAST);

        JPanel bottom = transparent(new BorderLayout(16, 0));
        bottom.add(modeControl, BorderLayout.WEST);
        bottom.add(periodLabel, BorderLayout.CENTER);

        header.add(top, BorderLayout.NORTH);
        header.add(bottom, BorderLayout.SOUTH);
        return header;
    }

    private void updateHeader() {
        modeLabel.setText(modeName(mode));
        LocalDate[] range = visibleRange(selectedDate, mode);
        if (mode == MONTH_MODE) {
            periodLabel.setText(DateUtils.format(selectedDate, "MMMM yyyy"));
        } else if (mode == WEEK_MODE) {
            periodLabel.setText(DateUtils.format(range[0], "dd MMM") + " – "
                    + DateUtils.format(range[1], "dd MMM yyyy"));
        } else {
            periodLabel.setText(DateUtils.format(selectedDate, "EEEE, dd MMMM yyyy"));
        }
    }

    private void navigate(int delta) {
        if (mode == WEEK_MODE) {
            selectedDate = selectedDate.plusWeeks(delta);
        } else if (mode == MONTH_MODE) {
            LocalDate target = selectedDate.plusMonths(delta);
            selectedDate = target.withDayOfMonth(Math.min(selectedDate.getDayOfMonth(), target.lengthOfMonth()));
        } else {
            selectedDate = selectedDate.plusDays(delta);
        }
        updateHeader();
        refresh();
    }

    private void goToToday() {
        selectedDate = LocalDate.now();
        updateHeader();
        refresh();
    }

    private void goToDate(LocalDate date) {
        selectedDate = date;
        mode = DAY_MODE;
        modeControl.setSelected(DAY_MODE);
        updateHeader();
        refresh();
    }


    private void refreshFilters() {
        Object curS = subjectFilter.getSelectedItem();
        javax.swing.DefaultComboBoxModel<String> sm = new javax.swing.DefaultComboBoxModel<String>();
        sm.addElement("All subjects");
        for (com.studyworkspace.model.Subject s : context.getSubjectService().findAll()) sm.addElement(s.getName());
        subjectFilter.setModel(sm);
        if (curS != null) subjectFilter.setSelectedItem(curS);
        refreshTopicFilter();
    }
    private void refreshTopicFilter() {
        Object curT = topicFilter.getSelectedItem();
        javax.swing.DefaultComboBoxModel<String> tm = new javax.swing.DefaultComboBoxModel<String>();
        tm.addElement("All topics");
        String sub = subjectFilter.getSelectedItem() == null ? "All subjects" : subjectFilter.getSelectedItem().toString();
        for (com.studyworkspace.model.Subject s : context.getSubjectService().findAll()) {
            if (!"All subjects".equals(sub) && !s.getName().equals(sub)) continue;
            for (com.studyworkspace.model.SubjectTopic t : context.getSubjectService().topics(s.getId())) tm.addElement(t.getName());
        }
        topicFilter.setModel(tm);
        if (curT != null) topicFilter.setSelectedItem(curT);
    }
    private List<ScheduleOccurrence> applyFilters(List<ScheduleOccurrence> input) {
        String sub = subjectFilter.getSelectedItem() == null ? "All subjects" : subjectFilter.getSelectedItem().toString();
        String top = topicFilter.getSelectedItem() == null ? "All topics" : topicFilter.getSelectedItem().toString();
        // Topic filter: resolve topic -> subject and apply subject filter (schedules have no topic_id).
        if (!"All topics".equals(top) && "All subjects".equals(sub)) {
            for (com.studyworkspace.model.Subject s : context.getSubjectService().findAll()) {
                for (com.studyworkspace.model.SubjectTopic t : context.getSubjectService().topics(s.getId())) {
                    if (t.getName().equals(top)) { sub = s.getName(); break; }
                }
            }
        }
        if ("All subjects".equals(sub)) return input;
        List<ScheduleOccurrence> out = new ArrayList<ScheduleOccurrence>();
        for (ScheduleOccurrence o : input) {
            String sName = o.getSchedule() == null ? "" : o.getSchedule().getSubjectName();
            if (sub.equals(sName)) out.add(o);
        }
        return out;
    }
    private void startLoad(LoadRequest request) {
        loader = new SwingWorker<List<ScheduleOccurrence>, Void>() {
            @Override
            protected List<ScheduleOccurrence> doInBackground() throws Exception {
                return context.getScheduleService().occurrencesBetween(request.from, request.to);
            }

            @Override
            protected void done() {
                List<ScheduleOccurrence> result = null;
                Exception failure = null;
                try {
                    result = get();
                } catch (Exception e) {
                    failure = e;
                } finally {
                    loader = null;
                }
                LoadRequest next = pending;
                pending = null;
                if (next != null) {
                    startLoad(next);
                    return;
                }
                if (failure != null) {
                    String message = failure.getMessage();
                    Dialogs.error(CalendarPanel.this,
                            message == null || message.trim().isEmpty() ? "Unable to load the calendar." : message);
                    return;
                }
                apply(request, safe(result));
            }
        };
        loader.execute();
    }

    private void apply(LoadRequest request, List<ScheduleOccurrence> occurrences) {
        List<ScheduleOccurrence> filtered = applyFilters(occurrences);
        Map<LocalDate, List<ScheduleOccurrence>> grouped = groupByDate(filtered);
        JComponent view;
        if (request.mode == MONTH_MODE) {
            view = buildMonthView(request.date, grouped);
        } else if (request.mode == WEEK_MODE) {
            view = buildWeekView(request.date, grouped);
        } else {
            view = buildDayView(request.date, filtered);
        }
        body.removeAll();
        body.add(view, BorderLayout.CENTER);
        body.revalidate();
        body.repaint();
    }

    private JComponent buildDayView(LocalDate date, List<ScheduleOccurrence> occurrences) {
        JScrollPane scroll = scroll(new DayCanvas(date, occurrences));
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return scroll;
    }

    private JComponent buildWeekView(LocalDate anchor, Map<LocalDate, List<ScheduleOccurrence>> grouped) {
        RoundPanel card = Ui.card();
        card.setArc(18);
        card.setLayout(new BorderLayout(0, 12));

        LocalDate start = DateUtils.weekStart(anchor);
        JPanel grid = transparent(new GridLayout(1, 7, 10, 0));
        for (int i = 0; i < 7; i++) {
            LocalDate date = start.plusDays(i);
            List<ScheduleOccurrence> events = grouped.get(date);
            JPanel column = transparent(new BorderLayout(0, 8));
            column.add(buildWeekHeader(date, events), BorderLayout.NORTH);

            ChipList list = new ChipList();
            for (ScheduleOccurrence occurrence : safe(events)) {
                list.add(weekChip(occurrence));
            }
            column.add(scroll(list), BorderLayout.CENTER);
            grid.add(column);
        }
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildWeekHeader(LocalDate date, List<ScheduleOccurrence> events) {
        boolean today = date.equals(LocalDate.now());
        Color background = today ? blend(ThemeManager.accent(), listBackground(), 0.88) : listBackground();
        RoundPanel header = new RoundPanel();
        header.setArc(10);
        header.setBackground(background);
        header.setBorderColor(today ? ThemeManager.accent() : ThemeManager.border());
        header.setBorder(new EmptyBorder(10, 10, 10, 10));
        header.setLayout(new BorderLayout(8, 2));

        JPanel title = vertical();
        JLabel weekday = Ui.subtitle(date.getDayOfWeek()
                .getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toUpperCase(Locale.ENGLISH));
        weekday.setFont(weekday.getFont().deriveFont(Font.BOLD, 10f));
        weekday.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel number = new JLabel(String.valueOf(date.getDayOfMonth()));
        number.setFont(number.getFont().deriveFont(Font.BOLD, 18f));
        number.setForeground(today ? ThemeManager.accent() : primaryText());
        number.setAlignmentX(Component.LEFT_ALIGNMENT);
        title.add(weekday);
        title.add(number);
        header.add(title, BorderLayout.WEST);

        int count = events == null ? 0 : events.size();
        JLabel countLabel = Ui.muted(count + (count == 1 ? " item" : " items"));
        countLabel.setHorizontalAlignment(JLabel.RIGHT);
        header.add(countLabel, BorderLayout.EAST);
        onClickDeep(header, () -> goToDate(date));
        return header;
    }

    private JComponent buildMonthView(LocalDate anchor, Map<LocalDate, List<ScheduleOccurrence>> grouped) {
        RoundPanel card = Ui.card();
        card.setArc(18);
        card.setLayout(new BorderLayout(0, 10));

        JPanel weekdays = transparent(new GridLayout(1, 7, 6, 0));
        for (DayOfWeek day : DayOfWeek.values()) {
            JLabel label = Ui.muted(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                    .toUpperCase(Locale.ENGLISH));
            label.setHorizontalAlignment(JLabel.CENTER);
            weekdays.add(label);
        }
        card.add(weekdays, BorderLayout.NORTH);

        LocalDate start = DateUtils.monthGridStart(anchor);
        JPanel grid = transparent(new GridLayout(6, 7, 6, 6));
        for (int i = 0; i < 42; i++) {
            LocalDate date = start.plusDays(i);
            grid.add(buildMonthCell(date, anchor, grouped.get(date)));
        }
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildMonthCell(LocalDate date, LocalDate anchor, List<ScheduleOccurrence> events) {
        boolean today = date.equals(LocalDate.now());
        boolean outside = date.getYear() != anchor.getYear() || date.getMonthValue() != anchor.getMonthValue();
        Color background = outside ? blend(ThemeManager.elevated(), ThemeManager.surface(), 0.6) : listBackground();
        if (today) {
            background = blend(ThemeManager.accent(), background, 0.9);
        }
        RoundPanel cell = new RoundPanel();
        cell.setArc(10);
        cell.setBackground(background);
        cell.setBorderColor(today ? ThemeManager.accent() : ThemeManager.border());
        cell.setBorder(new EmptyBorder(6, 6, 6, 6));
        cell.setLayout(new BorderLayout(0, 4));

        JLabel number = new JLabel(String.valueOf(date.getDayOfMonth()));
        number.setFont(number.getFont().deriveFont(Font.BOLD, 13f));
        number.setForeground(outside ? ThemeManager.muted()
                : today ? ThemeManager.accent() : primaryText());
        cell.add(number, BorderLayout.NORTH);

        JPanel chips = vertical();
        List<ScheduleOccurrence> dayEvents = safe(events);
        int visible = Math.min(3, dayEvents.size());
        for (int i = 0; i < visible; i++) {
            chips.add(monthChip(dayEvents.get(i)));
            if (i < visible - 1) {
                chips.add(Box.createVerticalStrut(3));
            }
        }
        if (dayEvents.size() > 3) {
            JLabel more = Ui.muted("+" + (dayEvents.size() - 3) + " more");
            more.setFont(more.getFont().deriveFont(Font.PLAIN, 10f));
            more.setAlignmentX(Component.LEFT_ALIGNMENT);
            onClick(more, () -> goToDate(date));
            chips.add(Box.createVerticalStrut(3));
            chips.add(more);
        }
        chips.add(Box.createVerticalGlue());
        cell.add(chips, BorderLayout.CENTER);

        Runnable dayAction = () -> goToDate(date);
        onClick(cell, dayAction);
        onClick(number, dayAction);
        onClick(chips, dayAction);
        return cell;
    }

    private Badge monthChip(ScheduleOccurrence occurrence) {
        Color base = eventColor(occurrence);
        Color background = blend(base, ThemeManager.elevated(), 0.86);
        Badge chip = new Badge(FormatUtils.truncate(text(occurrence.getTitle(), "Untitled"), 15),
                background, foregroundFor(background));
        chip.setFont(chip.getFont().deriveFont(Font.PLAIN, 10f));
        chip.setBorder(new EmptyBorder(2, 6, 2, 6));
        chip.setAlignmentX(Component.LEFT_ALIGNMENT);
        chip.setMaximumSize(new Dimension(Integer.MAX_VALUE, chip.getPreferredSize().height));
        chip.setToolTipText(tooltip(occurrence));
        onClick(chip, () -> actions.showScheduleDetail(CalendarPanel.this, occurrence));
        return chip;
    }

    private JComponent weekChip(ScheduleOccurrence occurrence) {
        Color base = eventColor(occurrence);
        Color background = blend(base, ThemeManager.elevated(), 0.9);
        RoundPanel chip = Ui.card();
        chip.setArc(10);
        chip.setBackground(background);
        chip.setBorderColor(blend(base, ThemeManager.border(), 0.6));
        chip.setBorder(new EmptyBorder(8, 8, 8, 8));
        chip.setLayout(new BorderLayout(8, 0));

        RoundPanel stripe = new RoundPanel();
        stripe.setArc(3);
        stripe.setBorderColor(null);
        stripe.setBackground(base);
        stripe.setPreferredSize(new Dimension(4, 48));
        chip.add(stripe, BorderLayout.WEST);

        JPanel info = vertical();
        JLabel time = Ui.subtitle(DateUtils.timeRange(occurrence.getStart(), occurrence.getEnd()));
        time.setFont(time.getFont().deriveFont(Font.PLAIN, 10f));
        time.setForeground(foregroundFor(background));
        time.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = new JLabel(FormatUtils.truncate(text(occurrence.getTitle(), "Untitled"), 22));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 12f));
        title.setForeground(foregroundFor(background));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        Badge badge = occurrenceBadge(occurrence, true);
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(time);
        info.add(Box.createVerticalStrut(3));
        info.add(title);
        info.add(Box.createVerticalStrut(5));
        info.add(badge);
        chip.add(info, BorderLayout.CENTER);
        chip.setAlignmentX(Component.LEFT_ALIGNMENT);
        chip.setMaximumSize(new Dimension(Integer.MAX_VALUE, chip.getPreferredSize().height));
        chip.setToolTipText(tooltip(occurrence));
        onClickDeep(chip, () -> actions.showScheduleDetail(CalendarPanel.this, occurrence));
        return chip;
    }

    private Badge occurrenceBadge(ScheduleOccurrence occurrence, boolean includePriority) {
        ScheduleStatus status = occurrence.getStatus();
        Color background;
        Color foreground;
        if (status == ScheduleStatus.COMPLETED) {
            background = ThemeManager.successBackground();
            foreground = ThemeManager.successForeground();
        } else if (status == ScheduleStatus.IN_PROGRESS) {
            background = ThemeManager.infoBackground();
            foreground = ThemeManager.infoForeground();
        } else if (status == ScheduleStatus.CANCELLED) {
            background = ThemeManager.neutralBackground();
            foreground = ThemeManager.neutralForeground();
        } else {
            background = ThemeManager.warningBackground();
            foreground = ThemeManager.warningForeground();
        }
        String label = shortStatus(status);
        boolean classEvent = occurrence.getSchedule() != null
                && occurrence.getSchedule().getTimetableId() != null;
        if (classEvent) {
            label = "Class · " + label;
        }
        Priority priority = priorityOf(occurrence);
        if (includePriority && priority != null) {
            label = priority.displayName() + " · " + label;
        }
        Badge badge = new Badge(label, background, foreground);
        badge.setFont(badge.getFont().deriveFont(Font.BOLD, 9f));
        badge.setBorder(new EmptyBorder(2, 6, 2, 6));
        return badge;
    }

    private final class DayCanvas extends JPanel implements Scrollable {
        private final LocalDate date;
        private final List<Placement> placements = new ArrayList<Placement>();

        private DayCanvas(LocalDate date, List<ScheduleOccurrence> occurrences) {
            this.date = date;
            setLayout(null);
            setBackground(listBackground());
            setPreferredSize(new Dimension(640, DAY_HEIGHT));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1 && e.getX() >= GUTTER_WIDTH) {
                        actions.addSchedule(CalendarPanel.this, DayCanvas.this.date);
                    }
                }
            });

            List<ScheduleOccurrence> sorted = new ArrayList<ScheduleOccurrence>();
            for (ScheduleOccurrence occurrence : occurrences) {
                if (occurrence == null || occurrence.getStart() == null || occurrence.getEnd() == null) {
                    continue;
                }
                long start = minutesFrom(date, occurrence.getStart());
                long end = minutesFrom(date, occurrence.getEnd());
                if (end <= HOUR_START * 60L || start >= HOUR_END * 60L) {
                    continue;
                }
                sorted.add(occurrence);
            }
            Collections.sort(sorted, new Comparator<ScheduleOccurrence>() {
                @Override
                public int compare(ScheduleOccurrence first, ScheduleOccurrence second) {
                    return Long.compare(minutesFrom(date, first.getStart()), minutesFrom(date, second.getStart()));
                }
            });

            List<Placement> group = new ArrayList<Placement>();
            List<Long> columnEnds = new ArrayList<Long>();
            long groupEnd = Long.MIN_VALUE;
            for (ScheduleOccurrence occurrence : sorted) {
                long start = minutesFrom(date, occurrence.getStart());
                long end = minutesFrom(date, occurrence.getEnd());
                if (!group.isEmpty() && start >= groupEnd) {
                    finishGroup(group);
                    group.clear();
                    columnEnds.clear();
                    groupEnd = Long.MIN_VALUE;
                }
                int column = -1;
                for (int i = 0; i < columnEnds.size(); i++) {
                    if (columnEnds.get(i).longValue() <= start) {
                        column = i;
                        break;
                    }
                }
                if (column < 0) {
                    column = columnEnds.size();
                    columnEnds.add(Long.valueOf(end));
                } else {
                    columnEnds.set(column, Long.valueOf(end));
                }
                // Clip overnight and late events to 07:00-22:00 before mapping minutes to pixels.
                long visibleStart = Math.max(start, HOUR_START * 60L);
                long visibleEnd = Math.min(end, HOUR_END * 60L);
                int top = yForMinute(visibleStart);
                int height = Math.max(44, yForMinute(visibleEnd) - top);
                group.add(new Placement(new EventBlock(occurrence, height < 60), top, height, column));
                groupEnd = Math.max(groupEnd, end);
            }
            finishGroup(group);
            for (Placement placement : placements) {
                add(placement.block);
            }
        }

        private void finishGroup(List<Placement> group) {
            if (group.isEmpty()) {
                return;
            }
            int columns = 1;
            for (Placement placement : group) {
                columns = Math.max(columns, placement.column + 1);
            }
            for (Placement placement : group) {
                placement.columns = columns;
                placements.add(placement);
            }
        }

        private int yForMinute(long minute) {
            return (int) Math.round((minute - HOUR_START * 60L) * HOUR_HEIGHT / 60.0);
        }

        @Override
        public void doLayout() {
            int available = Math.max(120, getWidth() - GUTTER_WIDTH - 24);
            for (Placement placement : placements) {
                double columnWidth = available / (double) placement.columns;
                int x = GUTTER_WIDTH + 12 + (int) Math.round(placement.column * columnWidth) + 2;
                int width = Math.max(36, (int) Math.round(columnWidth) - 6);
                placement.block.setBounds(x, placement.top, width, placement.height);
            }
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            Color canvas = listBackground();
            g.setPaint(new GradientPaint(0, 0, blend(canvas, Color.WHITE, 0.08),
                    0, DAY_HEIGHT, blend(canvas, ThemeManager.surface(), 0.20)));
            g.fillRect(0, 0, width, DAY_HEIGHT);
            g.setPaint(new GradientPaint(0, 0, blend(canvas, ThemeManager.border(), 0.32),
                    GUTTER_WIDTH, 0, blend(canvas, ThemeManager.border(), 0.52)));
            g.fillRect(0, 0, GUTTER_WIDTH, DAY_HEIGHT);
            g.setColor(ThemeManager.strongBorder());
            g.drawLine(GUTTER_WIDTH, 0, GUTTER_WIDTH, DAY_HEIGHT);
            FontMetrics metrics = g.getFontMetrics();
            Color band = blend(canvas, ThemeManager.accent(), ThemeManager.isDark() ? 0.05 : 0.035);
            for (int hour = HOUR_START; hour <= HOUR_END; hour++) {
                int y = (hour - HOUR_START) * HOUR_HEIGHT;
                g.setColor(band);
                g.fillRect(GUTTER_WIDTH + 1, y + HOUR_HEIGHT / 2, width - GUTTER_WIDTH - 1, HOUR_HEIGHT / 2);
                g.setColor(ThemeManager.border());
                g.drawLine(GUTTER_WIDTH, y, width, y);
                g.setColor(ThemeManager.muted());
                g.drawString(String.format(Locale.ENGLISH, "%02d:00", Integer.valueOf(hour)),
                        10, y + metrics.getAscent() + 2);
            }
            if (date.equals(LocalDate.now())) {
                LocalTime now = LocalTime.now();
                long minutes = now.getHour() * 60L + now.getMinute();
                if (minutes >= HOUR_START * 60L && minutes <= HOUR_END * 60L) {
                    int y = yForMinute(minutes);
                    String nowLabel = String.format(Locale.ENGLISH, "%02d:%02d",
                            Integer.valueOf(now.getHour()), Integer.valueOf(now.getMinute()));
                    int pillWidth = metrics.stringWidth(nowLabel) + 12;
                    g.setColor(ThemeManager.dangerBackground());
                    g.fillRoundRect(8, y - 9, pillWidth, 18, 9, 9);
                    g.setColor(ThemeManager.dangerForeground());
                    g.drawString(nowLabel, 14, y + 4);
                    g.setColor(ThemeManager.danger());
                    g.setStroke(new BasicStroke(2f));
                    g.drawLine(GUTTER_WIDTH, y, width, y);
                    g.setStroke(new BasicStroke());
                    g.fillOval(GUTTER_WIDTH - 5, y - 4, 8, 8);
                }
            }
            g.dispose();
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return HOUR_HEIGHT / 2;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return HOUR_HEIGHT;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private final class EventBlock extends RoundPanel {
        private EventBlock(final ScheduleOccurrence occurrence, boolean compact) {
            Color base = eventColor(occurrence);
            Color background = blend(base, ThemeManager.elevated(),
                    occurrence.getStatus() == ScheduleStatus.CANCELLED ? 0.86 : 0.76);
            setArc(10);
            setBackground(background);
            setBorderColor(blend(base, ThemeManager.border(), 0.55));
            setBorder(compact ? new EmptyBorder(4, 8, 4, 8) : new EmptyBorder(6, 8, 6, 8));
            setLayout(new BorderLayout(4, 2));
            Color foreground = foregroundFor(background);

            JLabel title = new JLabel(FormatUtils.truncate(text(occurrence.getTitle(), "Untitled"),
                    compact ? 18 : 26));
            title.setFont(title.getFont().deriveFont(Font.BOLD, 12f));
            title.setForeground(foreground);
            title.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (compact) {
                add(title, BorderLayout.NORTH);
            } else {
                JPanel info = vertical();
                JLabel time = Ui.subtitle(DateUtils.timeRange(occurrence.getStart(), occurrence.getEnd()));
                time.setFont(time.getFont().deriveFont(Font.PLAIN, 10f));
                time.setForeground(foreground);
                time.setAlignmentX(Component.LEFT_ALIGNMENT);
                info.add(title);
                info.add(Box.createVerticalStrut(2));
                info.add(time);
                add(info, BorderLayout.CENTER);
            }

            JPanel badgeRow = transparent(new BorderLayout());
            Badge badge = occurrenceBadge(occurrence, true);
            badgeRow.add(badge, BorderLayout.WEST);
            add(badgeRow, BorderLayout.SOUTH);
            setToolTipText(tooltip(occurrence));
            onClickDeep(this, () -> actions.showScheduleDetail(CalendarPanel.this, occurrence));
        }
    }

    private final class ChipList extends JPanel implements Scrollable {
        private ChipList() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(false);
            setBorder(new EmptyBorder(0, 0, 10, 0));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 32;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 64;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private final class Placement {
        private final EventBlock block;
        private final int top;
        private final int height;
        private final int column;
        private int columns = 1;

        private Placement(EventBlock block, int top, int height, int column) {
            this.block = block;
            this.top = top;
            this.height = height;
            this.column = column;
        }
    }

    private static final class LoadRequest {
        private final int mode;
        private final LocalDate date;
        private final LocalDateTime from;
        private final LocalDateTime to;

        private LoadRequest(int mode, LocalDate date) {
            this.mode = mode;
            this.date = date;
            LocalDate[] range = visibleRange(date, mode);
            this.from = DateUtils.startOfDay(range[0]);
            this.to = DateUtils.endOfDay(range[1]);
        }
    }

    private static LocalDate[] visibleRange(LocalDate date, int mode) {
        if (mode == WEEK_MODE) {
            LocalDate start = DateUtils.weekStart(date);
            return new LocalDate[] { start, start.plusDays(6) };
        }
        if (mode == MONTH_MODE) {
            LocalDate start = DateUtils.monthGridStart(date);
            return new LocalDate[] { start, start.plusDays(41) };
        }
        return new LocalDate[] { date, date };
    }

    private static String modeName(int mode) {
        if (mode == WEEK_MODE) {
            return "Week view";
        }
        if (mode == MONTH_MODE) {
            return "Month view";
        }
        return "Day view";
    }

    private static long minutesFrom(LocalDate date, LocalDateTime value) {
        return Duration.between(date.atStartOfDay(), value).toMinutes();
    }

    private Map<LocalDate, List<ScheduleOccurrence>> groupByDate(List<ScheduleOccurrence> occurrences) {
        Map<LocalDate, List<ScheduleOccurrence>> grouped = new HashMap<LocalDate, List<ScheduleOccurrence>>();
        for (ScheduleOccurrence occurrence : occurrences) {
            if (occurrence == null || occurrence.getStart() == null) {
                continue;
            }
            LocalDate date = occurrence.getStart().toLocalDate();
            List<ScheduleOccurrence> list = grouped.get(date);
            if (list == null) {
                list = new ArrayList<ScheduleOccurrence>();
                grouped.put(date, list);
            }
            list.add(occurrence);
        }
        return grouped;
    }

    private void onClick(JComponent component, Runnable action) {
        component.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    action.run();
                    e.consume();
                }
            }
        });
        component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void onClickDeep(JComponent component, Runnable action) {
        onClick(component, action);
        for (Component child : component.getComponents()) {
            if (child instanceof JComponent) {
                setHandCursorRecursively((JComponent) child);
            }
        }
    }

    private void setHandCursorRecursively(JComponent component) {
        component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        for (Component child : component.getComponents()) {
            if (child instanceof JComponent) {
                setHandCursorRecursively((JComponent) child);
            }
        }
    }

    private JPanel transparent(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private JPanel vertical() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    private JScrollPane scroll(JComponent view) {
        JScrollPane pane = new JScrollPane(view);
        pane.setBorder(null);
        pane.getViewport().setOpaque(false);
        return pane;
    }

    private static Color listBackground() {
        return ThemeManager.sidebarItemBackground();
    }

    private static Color primaryText() {
        return ThemeManager.text();
    }

    private static Color blend(Color first, Color second, double secondWeight) {
        double weight = Math.max(0.0, Math.min(1.0, secondWeight));
        return new Color(
                channel(first.getRed(), second.getRed(), weight),
                channel(first.getGreen(), second.getGreen(), weight),
                channel(first.getBlue(), second.getBlue(), weight));
    }

    private static int channel(int first, int second, double weight) {
        int value = (int) Math.round(first * (1.0 - weight) + second * weight);
        return Math.max(0, Math.min(255, value));
    }

    private static Color foregroundFor(Color background) {
        double luminance = (0.299 * background.getRed()
                + 0.587 * background.getGreen()
                + 0.114 * background.getBlue()) / 255.0;
        return ThemeManager.textOn(background);
    }

    private static String shortStatus(ScheduleStatus status) {
        if (status == ScheduleStatus.COMPLETED) {
            return "Done";
        }
        if (status == ScheduleStatus.IN_PROGRESS) {
            return "Live";
        }
        if (status == ScheduleStatus.CANCELLED) {
            return "Canceled";
        }
        return "Upcoming";
    }

    private static String tooltip(ScheduleOccurrence occurrence) {
        String subject = text(occurrence.getSchedule() == null ? "" : occurrence.getSubjectName(),
                "No subject");
        return text(occurrence.getTitle(), "Untitled") + "  ·  " + subject + "  ·  "
                + DateUtils.friendlyDate(occurrence.getStart().toLocalDate()) + " "
                + DateUtils.timeRange(occurrence.getStart(), occurrence.getEnd()) + "  ·  "
                + shortStatus(occurrence.getStatus()) + "  ·  "
                + priorityOf(occurrence).displayName();
    }

    private static Color eventColor(ScheduleOccurrence occurrence) {
        return occurrence.getSchedule() == null ? ThemeManager.accent()
                : FormatUtils.color(occurrence.getColor(), ThemeManager.accent());
    }

    private static Priority priorityOf(ScheduleOccurrence occurrence) {
        return occurrence.getSchedule() == null ? Priority.MEDIUM : occurrence.getSchedule().getPriority();
    }

    private static String text(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private static <T> List<T> safe(List<T> values) {
        return values == null ? Collections.<T>emptyList() : values;
    }
}
