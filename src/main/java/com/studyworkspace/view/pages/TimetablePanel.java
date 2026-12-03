package com.studyworkspace.view.pages;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.LayoutManager;
import java.awt.Point;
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
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.Timetable;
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

public class TimetablePanel extends JPanel implements Refreshable {
    static final int WEEK_MODE = 0;
    static final int DAY_MODE = 1;
    static final int MONTH_MODE = 2;
    private static final int HOUR_START = 7;
    private static final int HOUR_END = 22;
    private static final int HOUR_HEIGHT = 60;
    private static final int GUTTER_WIDTH = 60;
    private static final int DAY_HEIGHT = (HOUR_END - HOUR_START) * HOUR_HEIGHT + 20;

    private final AppContext context;
    private final ActionController actions;
    private final MainFrame frame;
    private final JPanel body = new JPanel(new BorderLayout());
    private final JLabel modeLabel = Ui.subtitle("Week view");
    private final JLabel periodLabel = Ui.subtitle("");
    private final JLabel timetableLabel = Ui.subtitle("");
    private final SegmentedControl modeControl = new SegmentedControl(
            new String[] { "Week", "Day", "Month" }, indexForMode(WEEK_MODE));

    private LocalDate selectedDate = LocalDate.now();
    private int mode = WEEK_MODE;
    private SwingWorker<List<ScheduleOccurrence>, Void> loader;
    private LoadRequest pending;
    private JButton timetableButton;
    private boolean scrollPending = true;
    private boolean statusCountsKnown;
    private int lastClassCount;
    private int lastEventCount;
    private volatile boolean loadedForTesting;
    private LocalDate[] renderedRange;
    private final Timer clockTimer = new Timer(60000, e -> {
        if (isVisible()) {
            repaint();
        }
    });

    public TimetablePanel(AppContext context, MainFrame frame) {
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
            mode = modeForIndex(index);
            scrollPending = true;
            updateHeader();
            refresh();
        });
        context.getEventBus().subscribe(entity -> {
            if (DataEvents.SCHEDULES.equals(entity) || DataEvents.SUBJECTS.equals(entity)
                    || DataEvents.TIMETABLES.equals(entity)) {
                refresh();
            }
        });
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
        identity.add(Ui.heading("Timetable"));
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
        JButton calendar = Ui.ghost("Calendar", Icons.get("calendar", 16));
        calendar.setToolTipText("Open the general calendar");
        calendar.addActionListener(e -> frame.navigate(AppConfig.PAGE_CALENDAR));
        timetableButton = Ui.ghost("Add timetable", Icons.get("plus", 16));
        timetableButton.addActionListener(e -> actions.manageTimetable(this));
        JButton add = Ui.primary("Add class", Icons.get("plus", 16, Color.WHITE));
        add.setToolTipText("Add a class to the timetable");
        add.addActionListener(e -> actions.addTimetableClass(this, selectedDate));
        controls.add(previous);
        controls.add(today);
        controls.add(next);
        controls.add(calendar);
        controls.add(timetableButton);
        controls.add(add);
        top.add(controls, BorderLayout.EAST);

        JPanel bottom = transparent(new BorderLayout(16, 0));
        bottom.add(modeControl, BorderLayout.WEST);
        JPanel labels = transparent(new BorderLayout(16, 0));
        labels.add(periodLabel, BorderLayout.WEST);
        timetableLabel.setHorizontalAlignment(JLabel.RIGHT);
        labels.add(timetableLabel, BorderLayout.EAST);
        bottom.add(labels, BorderLayout.CENTER);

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
        try {
            Timetable active = context.getTimetableService().findActive().orElse(null);
            if (statusCountsKnown) {
                timetableLabel.setText(statusText(active, lastClassCount, lastEventCount));
            } else if (active == null) {
                timetableLabel.setText("No active timetable · showing all schedules");
            } else {
                timetableLabel.setText("Active: " + active.getName() + " · "
                        + DateUtils.format(active.getStartDate(), "dd MMM") + " – "
                        + DateUtils.format(active.getEndDate(), "dd MMM yyyy"));
            }
            updateTimetableButton(active);
        } catch (RuntimeException e) {
            timetableLabel.setText("Timetable unavailable");
        }
    }

    private void updateTimetableButton(Timetable active) {
        if (timetableButton == null) {
            return;
        }
        if (active == null) {
            timetableButton.setText("Add timetable");
            timetableButton.setIcon(Icons.get("plus", 16, ThemeManager.accent()));
            timetableButton.setToolTipText("Create a timetable for your classes");
        } else {
            timetableButton.setText("Manage timetable");
            timetableButton.setIcon(Icons.get("edit", 16, ThemeManager.muted()));
            timetableButton.setToolTipText("Edit the active timetable: " + active.getName());
        }
    }

    private void navigate(int delta) {
        selectedDate = shiftDate(selectedDate, mode, delta);
        scrollPending = true;
        updateHeader();
        refresh();
    }

    private void goToToday() {
        selectedDate = LocalDate.now();
        scrollPending = true;
        updateHeader();
        refresh();
    }

    private void goToDate(LocalDate date) {
        selectedDate = date;
        mode = DAY_MODE;
        modeControl.setSelected(indexForMode(DAY_MODE));
        scrollPending = true;
        updateHeader();
        refresh();
    }

    private void startLoad(LoadRequest request) {
        loadedForTesting = false;
        statusCountsKnown = false;
        showLoading();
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
                    showError(message == null || message.trim().isEmpty()
                            ? "Unable to load the timetable." : message);
                    return;
                }
                apply(request, safe(result));
            }
        };
        loader.execute();
    }

    private void apply(LoadRequest request, List<ScheduleOccurrence> occurrences) {
        int classes = 0;
        int events = 0;
        for (ScheduleOccurrence occurrence : occurrences) {
            if (isClass(occurrence)) {
                classes++;
            } else {
                events++;
            }
        }
        lastClassCount = classes;
        lastEventCount = events;
        statusCountsKnown = true;
        renderedRange = visibleRange(request.date, request.mode);

        Map<LocalDate, List<ScheduleOccurrence>> grouped = groupByDate(occurrences);
        JComponent view;
        if (request.mode == MONTH_MODE) {
            view = buildMonthView(request.date, grouped);
        } else if (request.mode == WEEK_MODE) {
            view = buildWeekView(request.date, grouped, occurrences);
        } else {
            view = buildDayView(request.date, grouped.get(request.date));
        }
        body.removeAll();
        body.add(view, BorderLayout.CENTER);
        body.revalidate();
        body.repaint();
        updateHeader();
        loadedForTesting = true;
    }

    private void showLoading() {
        JPanel panel = transparent(new BorderLayout());
        JLabel label = Ui.subtitle("Loading timetable…");
        label.setHorizontalAlignment(JLabel.CENTER);
        panel.add(label, BorderLayout.CENTER);
        body.removeAll();
        body.add(panel, BorderLayout.CENTER);
        body.revalidate();
        body.repaint();
    }

    private void showError(String message) {
        RoundPanel card = Ui.card();
        card.setArc(18);
        card.setLayout(new java.awt.GridBagLayout());
        JPanel inner = vertical();
        JLabel icon = new JLabel(Icons.get("alert", 30, ThemeManager.danger()));
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel title = Ui.title("Could not load the timetable");
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel detail = Ui.subtitle(message);
        detail.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton retry = Ui.primary("Retry", Icons.get("refresh", 14, Color.WHITE));
        retry.setAlignmentX(Component.CENTER_ALIGNMENT);
        retry.addActionListener(e -> refresh());
        inner.add(icon);
        inner.add(Box.createVerticalStrut(10));
        inner.add(title);
        inner.add(Box.createVerticalStrut(4));
        inner.add(detail);
        inner.add(Box.createVerticalStrut(12));
        inner.add(retry);
        card.add(inner);
        body.removeAll();
        body.add(card, BorderLayout.CENTER);
        body.revalidate();
        body.repaint();
    }

    private JComponent buildWeekView(LocalDate anchor, Map<LocalDate, List<ScheduleOccurrence>> grouped,
                                     List<ScheduleOccurrence> occurrences) {
        LocalDate start = DateUtils.weekStart(anchor);
        RoundPanel card = Ui.card();
        card.setArc(18);
        card.setLayout(new BorderLayout(0, 8));

        JPanel header = transparent(new BorderLayout());
        JPanel gutter = transparent(new BorderLayout());
        gutter.setPreferredSize(new Dimension(GUTTER_WIDTH, 54));
        header.add(gutter, BorderLayout.WEST);
        JPanel days = transparent(new GridLayout(1, 7, 0, 0));
        for (int i = 0; i < 7; i++) {
            LocalDate date = start.plusDays(i);
            days.add(dayHeader(date, grouped.get(date)));
        }
        header.add(days, BorderLayout.CENTER);
        card.add(header, BorderLayout.NORTH);

        WeekCanvas canvas = new WeekCanvas(start, occurrences);
        JScrollPane scroll = scroll(canvas);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        card.add(scroll, BorderLayout.CENTER);
        if (scrollPending) {
            scrollPending = false;
            SwingUtilities.invokeLater(() -> scrollToRelevantTime(scroll, canvas, start));
        }
        return card;
    }

    private JComponent dayHeader(LocalDate date, List<ScheduleOccurrence> events) {
        boolean today = date.equals(LocalDate.now());
        boolean selected = date.equals(selectedDate);
        RoundPanel header = new RoundPanel();
        header.setArc(8);
        Color background = selected ? blend(ThemeManager.accent(), listBackground(), 0.9)
                : today ? blend(ThemeManager.accent(), listBackground(), 0.95) : listBackground();
        header.setBackground(background);
        header.setBorderColor(selected ? ThemeManager.accent()
                : today ? blend(ThemeManager.accent(), ThemeManager.border(), 0.5) : ThemeManager.border());
        header.setBorder(new EmptyBorder(6, 6, 6, 6));
        header.setLayout(new BorderLayout(4, 0));
        JPanel text = vertical();
        JLabel weekday = Ui.muted(date.getDayOfWeek()
                .getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toUpperCase(Locale.ENGLISH));
        weekday.setFont(weekday.getFont().deriveFont(Font.BOLD, 10f));
        weekday.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel number = new JLabel(String.valueOf(date.getDayOfMonth()));
        number.setFont(number.getFont().deriveFont(Font.BOLD, 16f));
        number.setForeground(selected || today ? ThemeManager.accent() : primaryText());
        number.setAlignmentX(Component.LEFT_ALIGNMENT);
        int classes = 0;
        for (ScheduleOccurrence occurrence : safe(events)) {
            if (isClass(occurrence)) {
                classes++;
            }
        }
        int total = events == null ? 0 : events.size();
        JLabel count = Ui.muted(total == 0 ? "No classes"
                : classes == total ? total + (total == 1 ? " class" : " classes")
                : classes + " class · " + (total - classes) + " event");
        count.setFont(count.getFont().deriveFont(Font.PLAIN, 9.5f));
        count.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(weekday);
        text.add(number);
        text.add(count);
        header.add(text, BorderLayout.WEST);
        header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        header.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    goToDate(date);
                }
            }
        });
        return header;
    }

    private void scrollToRelevantTime(JScrollPane scroll, WeekCanvas canvas, LocalDate start) {
        LocalDate now = LocalDate.now();
        boolean todayInRange = !now.isBefore(start) && !now.isAfter(start.plusDays(6));
        int minute = initialScrollMinute(todayInRange, LocalTime.now());
        int target = Math.max(0, canvas.yForMinute(minute) - (todayInRange ? 120 : 20));
        scroll.getViewport().setViewPosition(new Point(0, target));
    }

    private JComponent buildDayView(LocalDate date, List<ScheduleOccurrence> occurrences) {
        List<ScheduleOccurrence> sorted = new ArrayList<ScheduleOccurrence>(safe(occurrences));
        Collections.sort(sorted, Comparator.comparing(ScheduleOccurrence::getStart));
        if (sorted.isEmpty()) {
            return empty("No classes on this day", "Add a class or choose another day.",
                    "Add class", () -> actions.addTimetableClass(this, date));
        }
        JPanel list = vertical();
        list.setBorder(new EmptyBorder(0, 0, 8, 0));
        for (ScheduleOccurrence occurrence : sorted) {
            list.add(dayRow(occurrence));
            list.add(Box.createVerticalStrut(10));
        }
        JPanel wrapper = transparent(new BorderLayout());
        wrapper.add(list, BorderLayout.NORTH);
        JScrollPane scroll = scroll(wrapper);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return scroll;
    }

    private JComponent dayRow(ScheduleOccurrence occurrence) {
        Color base = eventColor(occurrence);
        RoundPanel row = Ui.card();
        row.setArc(12);
        row.setBackground(listBackground());
        row.setBorder(new EmptyBorder(12, 12, 12, 12));
        Ui.installCardHover(row, listBackground(), ThemeManager.hoverBackground());
        row.setLayout(new BorderLayout(12, 0));

        RoundPanel stripe = new RoundPanel();
        stripe.setArc(3);
        stripe.setBorderColor(null);
        stripe.setBackground(base);
        stripe.setPreferredSize(new Dimension(5, 60));
        row.add(stripe, BorderLayout.WEST);

        JPanel info = vertical();
        JTextArea title = wrapped(text(occurrence.getTitle(), "Untitled class"),
                getFont().deriveFont(Font.BOLD, 14f), primaryText());
        info.add(title);
        info.add(Box.createVerticalStrut(4));
        String subjectName = occurrence.getSubjectName();
        if (subjectName != null && !subjectName.trim().isEmpty()) {
            JButton subjectLink = Ui.ghost(subjectName.trim(), Icons.get("book", 12));
            subjectLink.setBorder(new EmptyBorder(2, 0, 2, 0));
            subjectLink.setAlignmentX(Component.LEFT_ALIGNMENT);
            subjectLink.setToolTipText("Open subject");
            subjectLink.addActionListener(e -> frame.showSubject(subjectName));
            info.add(subjectLink);
            info.add(Box.createVerticalStrut(3));
        }
        JLabel time = Ui.subtitle(DateUtils.timeRange(occurrence.getStart(), occurrence.getEnd()));
        time.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(time);
        String place = place(occurrence);
        if (!place.isEmpty()) {
            JLabel location = Ui.muted(place);
            location.setAlignmentX(Component.LEFT_ALIGNMENT);
            info.add(Box.createVerticalStrut(2));
            info.add(location);
        }
        row.add(info, BorderLayout.CENTER);

        JPanel side = vertical();
        Badge badge = statusBadge(occurrence);
        badge.setAlignmentX(Component.RIGHT_ALIGNMENT);
        JLabel kind = Ui.muted(isClass(occurrence) ? "Class" : "Event");
        kind.setAlignmentX(Component.RIGHT_ALIGNMENT);
        side.add(badge);
        side.add(Box.createVerticalStrut(6));
        side.add(kind);
        row.add(side, BorderLayout.EAST);

        row.setToolTipText(tooltip(occurrence));
        onClickDeep(row, () -> actions.showScheduleDetail(this, occurrence));
        return row;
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
            grid.add(monthCell(date, anchor, grouped.get(date)));
        }
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JComponent monthCell(LocalDate date, LocalDate anchor, List<ScheduleOccurrence> events) {
        boolean today = date.equals(LocalDate.now());
        boolean selected = date.equals(selectedDate);
        boolean outside = date.getYear() != anchor.getYear() || date.getMonthValue() != anchor.getMonthValue();
        Color background = outside ? blend(ThemeManager.elevated(), ThemeManager.surface(), 0.6) : listBackground();
        if (selected) {
            background = blend(ThemeManager.accent(), background, ThemeManager.isDark() ? 0.9 : 0.955);
        } else if (today) {
            background = blend(ThemeManager.accent(), background, 0.97);
        }
        RoundPanel cell = new RoundPanel();
        cell.setArc(10);
        cell.setBackground(background);
        cell.setBorderColor(selected ? ThemeManager.accent()
                : today ? blend(ThemeManager.accent(), ThemeManager.border(), 0.45) : ThemeManager.border());
        cell.setBorder(new EmptyBorder(selected ? 6 : 7, 7, 7, 7));
        cell.setLayout(new BorderLayout(0, 4));

        JLabel number = new JLabel(String.valueOf(date.getDayOfMonth()));
        number.setFont(number.getFont().deriveFont(Font.BOLD, 13f));
        number.setForeground(outside && !selected ? ThemeManager.muted()
                : selected || today ? ThemeManager.accent() : primaryText());
        cell.add(number, BorderLayout.NORTH);

        List<ScheduleOccurrence> dayEvents = safe(events);
        int classes = 0;
        List<Color> colors = new ArrayList<Color>();
        for (ScheduleOccurrence occurrence : dayEvents) {
            if (isClass(occurrence)) {
                classes++;
            }
            if (colors.size() < 4) {
                colors.add(eventColor(occurrence));
            }
        }
        JPanel content = vertical();
        content.add(dots(colors));
        String summary = dayEvents.isEmpty() ? "No classes"
                : classes + (classes == 1 ? " class" : " classes")
                + (dayEvents.size() > classes ? " · " + (dayEvents.size() - classes) + " events" : "");
        JLabel count = Ui.muted(summary);
        count.setFont(count.getFont().deriveFont(Font.PLAIN, 10f));
        count.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(Box.createVerticalStrut(2));
        content.add(count);
        cell.add(content, BorderLayout.CENTER);

        Runnable action = () -> goToDate(date);
        onClick(cell, action);
        onClick(number, action);
        onClick(content, action);
        return cell;
    }

    private JComponent dots(List<Color> colors) {
        JPanel dots = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        dots.setOpaque(false);
        for (Color color : colors) {
            JLabel dot = new JLabel();
            dot.setOpaque(true);
            dot.setBackground(color);
            dot.setPreferredSize(new Dimension(7, 7));
            dots.add(dot);
        }
        dots.setAlignmentX(Component.LEFT_ALIGNMENT);
        return dots;
    }

    private JComponent empty(String title, String description, String actionLabel, Runnable action) {
        RoundPanel card = Ui.card();
        card.setArc(18);
        card.setLayout(new java.awt.GridBagLayout());
        JPanel inner = vertical();
        JLabel icon = new JLabel(Icons.get("calendar", 30, ThemeManager.muted()));
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel heading = Ui.title(title);
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel detail = Ui.subtitle(description);
        detail.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton button = Ui.primary(actionLabel, Icons.get("plus", 14, Color.WHITE));
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.addActionListener(e -> action.run());
        inner.add(icon);
        inner.add(Box.createVerticalStrut(10));
        inner.add(heading);
        inner.add(Box.createVerticalStrut(4));
        inner.add(detail);
        inner.add(Box.createVerticalStrut(12));
        inner.add(button);
        card.add(inner);
        return card;
    }

    private final class WeekCanvas extends JPanel implements Scrollable {
        private final LocalDate start;
        private final List<Placement> placements = new ArrayList<Placement>();

        private WeekCanvas(LocalDate start, List<ScheduleOccurrence> occurrences) {
            this.start = start;
            setLayout(null);
            setBackground(listBackground());
            setPreferredSize(new Dimension(980, DAY_HEIGHT));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getButton() != MouseEvent.BUTTON1 || e.getClickCount() < 2) {
                        return;
                    }
                    int dayWidth = Math.max(1, (getWidth() - GUTTER_WIDTH) / 7);
                    int index = (e.getX() - GUTTER_WIDTH) / dayWidth;
                    if (e.getX() >= GUTTER_WIDTH && index >= 0 && index < 7) {
                        actions.addTimetableClass(TimetablePanel.this, start.plusDays(index));
                    }
                }
            });

            for (int dayIndex = 0; dayIndex < 7; dayIndex++) {
                LocalDate date = start.plusDays(dayIndex);
                buildDay(dayIndex, date, occurrences);
            }
            for (Placement placement : placements) {
                add(placement.block);
            }
        }

        private void buildDay(int dayIndex, LocalDate date, List<ScheduleOccurrence> occurrences) {
            List<ScheduleOccurrence> sorted = new ArrayList<ScheduleOccurrence>();
            List<long[]> ranges = new ArrayList<long[]>();
            for (ScheduleOccurrence occurrence : occurrences) {
                if (occurrence == null || occurrence.getStart() == null || occurrence.getEnd() == null) {
                    continue;
                }
                if (!occurrence.getStart().toLocalDate().equals(date)) {
                    continue;
                }
                long minuteStart = minutesFrom(date, occurrence.getStart());
                long minuteEnd = minutesFrom(date, occurrence.getEnd());
                if (minuteEnd <= HOUR_START * 60L || minuteStart >= HOUR_END * 60L) {
                    continue;
                }
                sorted.add(occurrence);
            }
            Collections.sort(sorted, Comparator.comparing(ScheduleOccurrence::getStart));
            for (ScheduleOccurrence occurrence : sorted) {
                ranges.add(new long[] { minutesFrom(date, occurrence.getStart()),
                        minutesFrom(date, occurrence.getEnd()) });
            }
            List<ColumnSpan> spans = assignColumns(ranges);
            for (int i = 0; i < sorted.size(); i++) {
                long[] range = ranges.get(i);
                ColumnSpan span = spans.get(i);
                long visibleStart = Math.max(range[0], HOUR_START * 60L);
                long visibleEnd = Math.min(range[1], HOUR_END * 60L);
                int top = yForMinute(visibleStart);
                int height = Math.max(44, yForMinute(visibleEnd) - top);
                TimetableEventBlock block = new TimetableEventBlock(sorted.get(i), height < 68);
                placements.add(new Placement(block, dayIndex, top, height, span.column, span.columns));
            }
        }

        private int yForMinute(long minute) {
            return (int) Math.round((minute - HOUR_START * 60L) * HOUR_HEIGHT / 60.0);
        }

        @Override public void doLayout() {
            double dayWidth = Math.max(1, getWidth() - GUTTER_WIDTH) / 7.0;
            for (Placement placement : placements) {
                double columnWidth = Math.max(30, (dayWidth - 8) / placement.columns);
                int x = GUTTER_WIDTH + (int) Math.round(placement.dayIndex * dayWidth)
                        + 4 + (int) Math.round(placement.column * columnWidth);
                int width = Math.max(30, (int) Math.round(columnWidth) - 4);
                placement.block.setBounds(x, placement.top, width, placement.height);
            }
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            Color canvas = listBackground();
            g.setColor(canvas);
            g.fillRect(0, 0, width, DAY_HEIGHT);

            double dayWidth = Math.max(1, width - GUTTER_WIDTH) / 7.0;
            LocalDate today = LocalDate.now();
            for (int i = 0; i < 7; i++) {
                LocalDate date = start.plusDays(i);
                int left = GUTTER_WIDTH + (int) Math.round(i * dayWidth);
                int columnWidth = (int) Math.round((i + 1) * dayWidth)
                        - (int) Math.round(i * dayWidth);
                if (date.equals(selectedDate)) {
                    g.setColor(blend(canvas, ThemeManager.accent(), ThemeManager.isDark() ? 0.9 : 0.955));
                    g.fillRect(left, 0, columnWidth, DAY_HEIGHT);
                } else if (date.equals(today)) {
                    g.setColor(blend(canvas, ThemeManager.accent(), 0.975));
                    g.fillRect(left, 0, columnWidth, DAY_HEIGHT);
                } else if (i >= 5) {
                    g.setColor(blend(canvas, ThemeManager.elevated(), 0.55));
                    g.fillRect(left, 0, columnWidth, DAY_HEIGHT);
                }
            }

            g.setColor(blend(canvas, ThemeManager.elevated(), 0.65));
            g.fillRect(0, 0, GUTTER_WIDTH, DAY_HEIGHT);
            g.setColor(ThemeManager.strongBorder());
            g.drawLine(GUTTER_WIDTH, 0, GUTTER_WIDTH, DAY_HEIGHT);

            FontMetrics metrics = g.getFontMetrics();
            for (int hour = HOUR_START; hour <= HOUR_END; hour++) {
                int y = (hour - HOUR_START) * HOUR_HEIGHT;
                g.setColor(ThemeManager.border());
                g.drawLine(GUTTER_WIDTH, y, width, y);
                int half = y + HOUR_HEIGHT / 2;
                if (hour < HOUR_END) {
                    g.setColor(blend(canvas, ThemeManager.border(), 0.55));
                    for (int x = GUTTER_WIDTH; x < width; x += 18) {
                        g.drawLine(x, half, Math.min(width, x + 5), half);
                    }
                }
                g.setColor(ThemeManager.muted());
                g.drawString(String.format(Locale.ENGLISH, "%02d:00", Integer.valueOf(hour)),
                        10, y + metrics.getAscent() / 2 + 2);
            }
            g.setColor(ThemeManager.border());
            for (int i = 1; i < 7; i++) {
                int x = GUTTER_WIDTH + (int) Math.round(i * dayWidth);
                g.drawLine(x, 0, x, DAY_HEIGHT);
            }

            if (!today.isBefore(start) && !today.isAfter(start.plusDays(6))) {
                LocalTime now = LocalTime.now();
                long minutes = now.getHour() * 60L + now.getMinute();
                if (minutes >= HOUR_START * 60L && minutes <= HOUR_END * 60L) {
                    int y = yForMinute(minutes);
                    int index = (int) (today.toEpochDay() - start.toEpochDay());
                    int x = GUTTER_WIDTH + (int) Math.round(index * dayWidth);
                    int xEnd = GUTTER_WIDTH + (int) Math.round((index + 1) * dayWidth);
                    g.setColor(ThemeManager.danger());
                    g.setStroke(new BasicStroke(1.6f));
                    g.drawLine(x, y, xEnd, y);
                    g.fillOval(x - 3, y - 3, 6, 6);
                    g.setStroke(new BasicStroke());
                }
            }
            g.dispose();
        }

        @Override public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return HOUR_HEIGHT / 2;
        }

        @Override public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return HOUR_HEIGHT;
        }

        @Override public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private final class TimetableEventBlock extends RoundPanel {
        private TimetableEventBlock(final ScheduleOccurrence occurrence, boolean compact) {
            Color base = eventColor(occurrence);
            boolean cancelled = occurrence.getStatus() == ScheduleStatus.CANCELLED;
            Color background = blend(base, ThemeManager.elevated(), cancelled ? 0.94 : 0.9);
            setArc(8);
            setBackground(background);
            setBorderColor(blend(base, ThemeManager.border(), cancelled ? 0.82 : 0.72));
            setBorder(compact ? new EmptyBorder(4, 6, 4, 6) : new EmptyBorder(6, 7, 6, 7));
            setLayout(new BorderLayout(5, 2));
            Color foreground = foregroundFor(background);

            JPanel stripe = new JPanel();
            stripe.setOpaque(true);
            stripe.setBackground(cancelled ? blend(base, ThemeManager.muted(), 0.6) : base);
            stripe.setPreferredSize(new Dimension(3, 12));
            add(stripe, BorderLayout.WEST);

            JPanel info = vertical();
            JLabel title = new JLabel(FormatUtils.truncate(text(occurrence.getTitle(), "Untitled"),
                    compact ? 16 : 24));
            title.setFont(title.getFont().deriveFont(Font.BOLD, compact ? 10.5f : 11.5f));
            title.setForeground(foreground);
            title.setAlignmentX(Component.LEFT_ALIGNMENT);
            info.add(title);

            JLabel time = new JLabel(DateUtils.timeRange(occurrence.getStart(), occurrence.getEnd()));
            time.setFont(time.getFont().deriveFont(Font.PLAIN, 9.5f));
            time.setForeground(foreground);
            time.setAlignmentX(Component.LEFT_ALIGNMENT);
            info.add(time);
            if (!compact) {
                String place = place(occurrence);
                if (!place.isEmpty()) {
                    JLabel location = new JLabel(FormatUtils.truncate(place, 24));
                    location.setFont(location.getFont().deriveFont(Font.PLAIN, 9.5f));
                    location.setForeground(foreground);
                    location.setAlignmentX(Component.LEFT_ALIGNMENT);
                    info.add(location);
                }
            }
            add(info, BorderLayout.CENTER);
            if (!compact) {
                Badge badge = statusBadge(occurrence);
                JPanel row = transparent(new BorderLayout());
                row.add(badge, BorderLayout.WEST);
                add(row, BorderLayout.SOUTH);
            }
            setToolTipText(tooltip(occurrence));
            onClickDeep(this, () -> actions.showScheduleDetail(TimetablePanel.this, occurrence));
        }
    }

    static final class ColumnSpan {
        final int column;
        final int columns;

        ColumnSpan(int column, int columns) {
            this.column = column;
            this.columns = columns;
        }
    }

    private final class Placement {
        private final TimetableEventBlock block;
        private final int dayIndex;
        private final int top;
        private final int height;
        private final int column;
        private final int columns;

        private Placement(TimetableEventBlock block, int dayIndex, int top, int height,
                          int column, int columns) {
            this.block = block;
            this.dayIndex = dayIndex;
            this.top = top;
            this.height = height;
            this.column = column;
            this.columns = columns;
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

    static int modeForIndex(int index) {
        if (index == 1) {
            return DAY_MODE;
        }
        if (index == 2) {
            return MONTH_MODE;
        }
        return WEEK_MODE;
    }

    static int indexForMode(int mode) {
        if (mode == DAY_MODE) {
            return 1;
        }
        if (mode == MONTH_MODE) {
            return 2;
        }
        return 0;
    }

    static LocalDate shiftDate(LocalDate date, int mode, int delta) {
        if (mode == WEEK_MODE) {
            return date.plusWeeks(delta);
        }
        if (mode == MONTH_MODE) {
            LocalDate target = date.plusMonths(delta);
            return target.withDayOfMonth(Math.min(date.getDayOfMonth(), target.lengthOfMonth()));
        }
        return date.plusDays(delta);
    }

    static int initialScrollMinute(boolean todayInRange, LocalTime now) {
        if (todayInRange) {
            return now.getHour() * 60 + now.getMinute();
        }
        return 8 * 60;
    }

    static String statusText(Timetable active, int classes, int events) {
        boolean empty = classes + events == 0;
        String counts = classes + (classes == 1 ? " class" : " classes")
                + (events > 0 ? " · " + events + (events == 1 ? " event" : " events") : "");
        if (active == null) {
            return empty ? "No active timetable · no schedules in this range"
                    : "No active timetable · showing all schedules · " + counts;
        }
        return "Active: " + active.getName() + (empty ? " · no schedules in this range" : " · " + counts);
    }

    static List<ColumnSpan> assignColumns(List<long[]> ranges) {
        List<ColumnSpan> spans = new ArrayList<ColumnSpan>();
        int size = ranges == null ? 0 : ranges.size();
        int[] assigned = new int[size];
        int[] groupColumnCount = new int[size];
        int groupStart = 0;
        long groupEnd = Long.MIN_VALUE;
        List<Long> columnEnds = new ArrayList<Long>();
        for (int i = 0; i < size; i++) {
            long start = ranges.get(i)[0];
            long end = ranges.get(i)[1];
            if (i > 0 && start >= groupEnd) {
                for (int j = groupStart; j < i; j++) {
                    groupColumnCount[j] = columnEnds.size();
                }
                groupStart = i;
                groupEnd = Long.MIN_VALUE;
                columnEnds.clear();
            }
            int column = -1;
            for (int c = 0; c < columnEnds.size(); c++) {
                if (columnEnds.get(c).longValue() <= start) {
                    column = c;
                    break;
                }
            }
            if (column < 0) {
                column = columnEnds.size();
                columnEnds.add(Long.valueOf(end));
            } else {
                columnEnds.set(column, Long.valueOf(end));
            }
            assigned[i] = column;
            groupEnd = Math.max(groupEnd, end);
        }
        for (int j = groupStart; j < size; j++) {
            groupColumnCount[j] = columnEnds.size();
        }
        for (int i = 0; i < size; i++) {
            spans.add(new ColumnSpan(assigned[i], Math.max(1, groupColumnCount[i])));
        }
        return spans;
    }

    static LocalDate[] visibleRange(LocalDate date, int mode) {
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

    static String modeName(int mode) {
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

    private static Map<LocalDate, List<ScheduleOccurrence>> groupByDate(List<ScheduleOccurrence> occurrences) {
        Map<LocalDate, List<ScheduleOccurrence>> grouped = new HashMap<LocalDate, List<ScheduleOccurrence>>();
        for (ScheduleOccurrence occurrence : safe(occurrences)) {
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

    private static boolean isClass(ScheduleOccurrence occurrence) {
        return occurrence.getSchedule() != null && occurrence.getSchedule().getTimetableId() != null;
    }

    private static String place(ScheduleOccurrence occurrence) {
        StringBuilder place = new StringBuilder();
        if (occurrence.getRoom() != null && !occurrence.getRoom().trim().isEmpty()) {
            place.append("Room ").append(occurrence.getRoom().trim());
        }
        if (occurrence.getTeacher() != null && !occurrence.getTeacher().trim().isEmpty()) {
            if (place.length() > 0) {
                place.append("  ·  ");
            }
            place.append(occurrence.getTeacher().trim());
        }
        return place.toString();
    }

    private static Badge statusBadge(ScheduleOccurrence occurrence) {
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
        if (isClass(occurrence)) {
            label = "Class · " + label;
        }
        Badge badge = new Badge(label, background, foreground);
        badge.setFont(badge.getFont().deriveFont(Font.BOLD, 9f));
        badge.setBorder(new EmptyBorder(2, 6, 2, 6));
        return badge;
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
        return text(occurrence.getTitle(), "Untitled") + "  ·  "
                + text(occurrence.getSubjectName(), "No subject") + "  ·  "
                + DateUtils.friendlyDate(occurrence.getStart().toLocalDate()) + " "
                + DateUtils.timeRange(occurrence.getStart(), occurrence.getEnd())
                + (place(occurrence).isEmpty() ? "" : "  ·  " + place(occurrence))
                + "  ·  " + shortStatus(occurrence.getStatus());
    }

    private static Color eventColor(ScheduleOccurrence occurrence) {
        return occurrence.getSchedule() == null ? ThemeManager.accent()
                : FormatUtils.color(occurrence.getColor(), ThemeManager.accent());
    }

    private void onClick(JComponent component, Runnable action) {
        component.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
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
        setHandCursorRecursively(component);
    }

    private void setHandCursorRecursively(JComponent component) {
        component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        for (Component child : component.getComponents()) {
            if (child instanceof JComponent) {
                setHandCursorRecursively((JComponent) child);
            }
        }
    }

    private JTextArea wrapped(String value, Font font, Color foreground) {
        JTextArea area = new JTextArea(value);
        area.setFont(font);
        area.setForeground(foreground);
        area.setOpaque(false);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(null);
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        return area;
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
        return ThemeManager.textOn(background);
    }

    private static String text(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private static <T> List<T> safe(List<T> values) {
        return values == null ? Collections.<T>emptyList() : values;
    }
}
