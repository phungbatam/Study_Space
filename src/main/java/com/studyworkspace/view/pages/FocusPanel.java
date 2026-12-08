package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.PomodoroMode;
import com.studyworkspace.model.PomodoroSession;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.Task;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.TimerDial;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.SessionReflectionDialog;
import com.studyworkspace.model.StudySession;

public class FocusPanel extends JPanel implements Refreshable {
    private static final String NO_TARGET = "No subject or task";
    private static final String[] PRESETS = { "Custom", "Classic 25/5", "Deep 50/10", "Extended 90/15" };

    private final AppContext context;
    private final MainFrame frame;
    private final JComboBox<Object> target = new JComboBox<Object>();
    private final JComboBox<PomodoroMode> mode = new JComboBox<PomodoroMode>(PomodoroMode.values());
    private final JComboBox<String> preset = new JComboBox<String>(PRESETS);
    private final TimerDial timerDial = new TimerDial();
    private final JLabel stopwatchClock = bigLabel("00:00:00");
    private final JLabel countdownClock = bigLabel("00:10:00");
    private final JLabel hint = Ui.subtitle("Focus session");
    private final JLabel dailyGoal = Ui.subtitle("Today's focus: 0m / 2h 0m");
    private final JProgressBar goalProgress = new JProgressBar(0, 100);
    private final JProgressBar countdownProgress = new JProgressBar(0, 100);
    private final JButton startButton = Ui.primary("Start", Icons.get("check", 16));
    private final JButton resetButton = Ui.ghost("Reset", Icons.get("x", 14));
    private final JButton completeButton = Ui.ghost("Complete now", Icons.get("flag", 14));
    private final JButton stopwatchStart = Ui.primary("Start", Icons.get("check", 16));
    private final JButton lapButton = Ui.ghost("Lap", Icons.get("flag", 14));
    private final JButton stopwatchReset = Ui.ghost("Reset", Icons.get("x", 14));
    private final JButton stopwatchSave = Ui.ghost("Save focus", Icons.get("study", 14));
    private final JButton countdownStart = Ui.primary("Start", Icons.get("check", 16));
    private final JButton countdownReset = Ui.ghost("Reset", Icons.get("x", 14));
    private final JSpinner countdownMinutes = new JSpinner(new SpinnerNumberModel(10, 1, 240, 1));
    private final JCheckBox saveCountdown = new JCheckBox("Save as focus", true);
    private final DefaultTableModel lapModel = new DefaultTableModel(
            new String[] { "Lap", "Split", "Total" }, 0);
    private final JTable laps = new JTable(lapModel);
    private final JTextArea notes = new JTextArea(5, 24);
    private final JComboBox<String> historyFilter = new JComboBox<String>(
            new String[] { "All modes", "Focus", "Short break", "Long break" });
    private final SearchField historySearch = new SearchField("Search sessions...");
    private final JButton exportHistoryButton = Ui.ghost("Export CSV", Icons.get("download", 14));
    private final JButton reflectButton = Ui.ghost("Reflection", Icons.get("edit", 14));
    private final JButton viewAllButton = Ui.ghost("View all", Icons.get("calendar", 14));
    private final JButton deleteHistoryButton = Ui.ghost("Delete selected", Icons.get("trash", 14));
    private final DefaultTableModel historyModel = new DefaultTableModel(
            new String[] { "ID", "Mode", "Started", "Minutes", "Notes" }, 0);
    private final JTable history = new JTable(historyModel);
    private final Timer ticker = new Timer(1000, e -> tick());
    private final Timer stopwatchTicker = new Timer(1000, e -> tickStopwatch());
    private final Timer countdownTicker = new Timer(1000, e -> tickCountdown());

    private int totalSeconds;
    private int remainingSeconds;
    private int completedFocus;
    private boolean running;
    private LocalDateTime startedAt;
    private int stopwatchSeconds;
    private int lastLapSeconds;
    private boolean stopwatchRunning;
    private int countdownRemainingSeconds;
    private boolean countdownRunning;
    private boolean applyingPreset;
    private LocalDateTime countdownStartedAt;
    private List<PomodoroSession> visibleSessions = new ArrayList<PomodoroSession>();

    public FocusPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setLayout(new BorderLayout(0, 18));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 28, 28));

        configureControls();

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout(0, 4));
        heading.setOpaque(false);
        heading.add(Ui.heading("Focus"), BorderLayout.NORTH);
        heading.add(Ui.subtitle("Pomodoro, stopwatch and countdown in one place."), BorderLayout.SOUTH);
        header.add(heading, BorderLayout.WEST);
        JPanel goalPanel = new JPanel(new BorderLayout(0, 4));
        goalPanel.setOpaque(false);
        goalPanel.add(dailyGoal, BorderLayout.NORTH);
        goalPanel.add(goalProgress, BorderLayout.SOUTH);
        header.add(goalPanel, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);
        JPanel tools = new JPanel(new GridLayout(1, 3, 18, 18));
        tools.setOpaque(false);
        tools.add(buildTimerCard());
        tools.add(buildStopwatchCard());
        tools.add(buildCountdownCard());
        center.add(tools, BorderLayout.NORTH);

        JPanel bottom = new JPanel(new GridLayout(1, 2, 18, 18));
        bottom.setOpaque(false);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        bottom.add(Ui.card("Session notes", Ui.scroll(notes)));
        bottom.add(historyCard());
        center.add(bottom, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        context.getEventBus().subscribe(entity -> {
            if (DataEvents.SETTINGS.equals(entity) || DataEvents.POMODORO.equals(entity)
                    || DataEvents.ACTIVITY.equals(entity)) {
                refresh();
            }
        });
        syncPresetSelection();
        resetTimer();
        resetStopwatch();
        resetCountdown();
        refresh();
    }

    @Override
    public void refresh() {
        syncPresetSelection();
        Object selected = target.getSelectedItem();
        Object restore = null;
        if (selected instanceof Subject) {
            for (int i = 0; i < target.getItemCount(); i++) {
                Object item = target.getItemAt(i);
                if (item instanceof Subject && equalId(item, selected)) {
                    restore = item;
                }
            }
        } else if (selected instanceof Task) {
            for (int i = 0; i < target.getItemCount(); i++) {
                Object item = target.getItemAt(i);
                if (item instanceof Task && equalId(item, selected)) {
                    restore = item;
                }
            }
        }
        target.removeAllItems();
        target.addItem(NO_TARGET);
        for (Subject subject : context.getSubjectService().findAll()) {
            target.addItem(subject);
        }
        for (Task task : context.getTaskService().findAll()) {
            target.addItem(task);
        }
        if (restore != null) {
            target.setSelectedItem(restore);
        }
        refreshHistory();
        refreshDailyGoal();
        if (!running) {
            resetTimer();
        }
        if (!countdownRunning && countdownStartedAt == null) {
            resetCountdown();
        }
        updateStopwatchClock();
    }

    public void startFocusFor(Integer subjectId, Integer taskId) {
        if (running) {
            ticker.stop();
            running = false;
        }
        mode.setSelectedItem(PomodoroMode.FOCUS);
        refresh();
        Object selected = NO_TARGET;
        for (int i = 0; i < target.getItemCount(); i++) {
            Object item = target.getItemAt(i);
            if (taskId != null && item instanceof Task
                    && taskId.intValue() == ((Task) item).getId()) {
                selected = item;
                break;
            }
            if (subjectId != null && item instanceof Subject
                    && subjectId.intValue() == ((Subject) item).getId()) {
                selected = item;
                break;
            }
        }
        target.setSelectedItem(selected);
        toggleTimer();
    }

    private void configureControls() {
        goalProgress.setStringPainted(true);
        goalProgress.setForeground(ThemeManager.success());
        goalProgress.setBackground(ThemeManager.sidebarItemBackground());
        goalProgress.setPreferredSize(new Dimension(240, 20));
        target.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Subject) {
                    setText(((Subject) value).getName());
                } else if (value instanceof Task) {
                    setText("Task: " + ((Task) value).getTitle());
                }
                return this;
            }
        });
        mode.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof PomodoroMode) {
                    setText(((PomodoroMode) value).displayName());
                }
                return this;
            }
        });
        mode.addActionListener(e -> resetTimer());
        preset.addActionListener(e -> {
            if (!applyingPreset) {
                applyPreset(String.valueOf(preset.getSelectedItem()));
            }
        });
        startButton.addActionListener(e -> toggleTimer());
        resetButton.addActionListener(e -> resetTimer());
        completeButton.addActionListener(e -> completeSession());

        stopwatchStart.addActionListener(e -> toggleStopwatch());
        lapButton.addActionListener(e -> addLap());
        stopwatchReset.addActionListener(e -> resetStopwatch());
        stopwatchSave.addActionListener(e -> saveStopwatch());

        countdownMinutes.addChangeListener(e -> {
            if (!countdownRunning) {
                resetCountdown();
            }
        });
        countdownStart.addActionListener(e -> toggleCountdown());
        countdownReset.addActionListener(e -> resetCountdown());

        historyFilter.addActionListener(e -> refreshHistory());
        historySearch.addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refreshHistory(); }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refreshHistory(); }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refreshHistory(); }
        });
        history.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateHistoryButtons();
            }
        });
        exportHistoryButton.addActionListener(e -> exportHistoryCsv());
        reflectButton.addActionListener(e -> openReflectionForSelected());
        viewAllButton.addActionListener(e -> frame.openSessionHistory(null, null, "POMODORO"));
        deleteHistoryButton.addActionListener(e -> deleteSelectedSession());
    }

    private RoundPanel buildCard(String title) {
        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        card.add(Ui.title(title), BorderLayout.NORTH);
        return card;
    }

    private JPanel buildTimerCard() {
        RoundPanel card = buildCard("Pomodoro");
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 8, 8);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        body.add(Ui.muted("Mode"), c);
        c.gridx = 1;
        body.add(mode, c);

        c.gridx = 0;
        c.gridy = 1;
        body.add(Ui.muted("Preset"), c);
        c.gridx = 1;
        body.add(preset, c);

        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        body.add(Ui.muted("Linked to"), c);
        c.gridy = 3;
        target.setPreferredSize(new Dimension(280, 32));
        body.add(target, c);

        c.gridy = 4;
        c.anchor = GridBagConstraints.CENTER;
        c.insets = new Insets(8, 0, 12, 8);
        body.add(timerDial, c);

        c.gridy = 5;
        c.insets = new Insets(0, 0, 8, 8);
        c.fill = GridBagConstraints.NONE;
        JPanel buttons = Ui.toolbar(startButton, resetButton, completeButton);
        body.add(buttons, c);

        c.gridy = 6;
        hint.setHorizontalAlignment(SwingConstants.CENTER);
        body.add(hint, c);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildStopwatchCard() {
        RoundPanel card = buildCard("Stopwatch");
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 8, 6);
        c.anchor = GridBagConstraints.CENTER;
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 4;
        body.add(stopwatchClock, c);

        c.gridy = 1;
        c.fill = GridBagConstraints.NONE;
        JPanel buttons = Ui.toolbar(stopwatchStart, lapButton, stopwatchReset, stopwatchSave);
        body.add(buttons, c);

        Ui.styleTable(laps);
        JScrollPane scroll = Ui.scroll(laps);
        scroll.setPreferredSize(new Dimension(320, 112));
        c.gridy = 2;
        c.fill = GridBagConstraints.BOTH;
        c.weightx = 1;
        c.weighty = 1;
        body.add(scroll, c);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildCountdownCard() {
        RoundPanel card = buildCard("Countdown");
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 8, 8);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        body.add(Ui.muted("Minutes"), c);
        c.gridx = 1;
        countdownMinutes.setPreferredSize(new Dimension(90, 32));
        body.add(countdownMinutes, c);

        c.gridx = 0;
        c.gridy = 1;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.CENTER;
        body.add(countdownClock, c);

        c.gridy = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        countdownProgress.setStringPainted(true);
        body.add(countdownProgress, c);

        c.gridy = 3;
        c.fill = GridBagConstraints.NONE;
        body.add(Ui.toolbar(countdownStart, countdownReset), c);

        c.gridy = 4;
        saveCountdown.setOpaque(false);
        body.add(saveCountdown, c);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private void resetTimer() {
        ticker.stop();
        running = false;
        startedAt = null;
        totalSeconds = durationSeconds(currentMode());
        remainingSeconds = totalSeconds;
        startButton.setText("Start");
        updateClock();
    }

    private void toggleTimer() {
        if (running) {
            ticker.stop();
            running = false;
            startButton.setText("Resume");
            hint.setText("Paused");
            return;
        }
        if (remainingSeconds <= 0) {
            resetTimer();
        }
        startedAt = LocalDateTime.now().minusSeconds(totalSeconds - remainingSeconds);
        running = true;
        ticker.start();
        startButton.setText("Pause");
        hint.setText(currentMode().displayName() + " in progress");
        maybeStartFocusSound();
    }

    private void maybeStartFocusSound() {
        if (currentMode() != PomodoroMode.FOCUS) {
            return;
        }
        if (!Boolean.parseBoolean(context.getSettingsService().get("music.autoStartOnFocus", "false"))) {
            return;
        }
        if (context.getMusicService().isIdle()) {
            context.getMusicService().startAmbientByName(null);
        }
    }

    private void tick() {
        remainingSeconds--;
        if (remainingSeconds <= 0) {
            remainingSeconds = 0;
            ticker.stop();
            running = false;
            updateClock();
            startButton.setText("Start");
            completeSession();
            return;
        }
        updateClock();
    }

    private void completeSession() {
        if (remainingSeconds >= totalSeconds && startedAt == null) {
            Dialogs.error(this, "Start the timer before completing a session.");
            return;
        }
        PomodoroMode selected = currentMode();
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = startedAt == null ? end.minusSeconds(totalSeconds) : startedAt;
        try {
            saveSession(selected, start, end, "");
            if (selected == PomodoroMode.FOCUS) {
                completedFocus++;
                if (completedFocus >= context.getPomodoroService().longBreakEvery()) {
                    completedFocus = 0;
                    mode.setSelectedItem(PomodoroMode.LONG_BREAK);
                }
            }
            resetTimer();
        } catch (RuntimeException e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to save the session." : e.getMessage());
        }
    }

    private void toggleStopwatch() {
        if (stopwatchRunning) {
            stopwatchTicker.stop();
            stopwatchRunning = false;
            stopwatchStart.setText("Resume");
            return;
        }
        stopwatchRunning = true;
        stopwatchTicker.start();
        stopwatchStart.setText("Pause");
    }

    private void tickStopwatch() {
        stopwatchSeconds++;
        updateStopwatchClock();
    }

    private void addLap() {
        if (stopwatchSeconds <= 0) {
            Dialogs.error(this, "Start the stopwatch before adding a lap.");
            return;
        }
        int split = stopwatchSeconds - lastLapSeconds;
        lastLapSeconds = stopwatchSeconds;
        lapModel.addRow(new Object[] {
                Integer.valueOf(lapModel.getRowCount() + 1),
                formatClock(split),
                formatClock(stopwatchSeconds)
        });
    }

    private void resetStopwatch() {
        stopwatchTicker.stop();
        stopwatchRunning = false;
        stopwatchSeconds = 0;
        lastLapSeconds = 0;
        stopwatchStart.setText("Start");
        lapModel.setRowCount(0);
        updateStopwatchClock();
    }

    private void saveStopwatch() {
        if (stopwatchSeconds < 60) {
            Dialogs.error(this, "Run the stopwatch for at least one minute before saving.");
            return;
        }
        stopwatchTicker.stop();
        stopwatchRunning = false;
        stopwatchStart.setText("Resume");
        LocalDateTime end = LocalDateTime.now();
        try {
            saveSession(PomodoroMode.FOCUS, end.minusSeconds(stopwatchSeconds), end, "Stopwatch");
            resetStopwatch();
        } catch (RuntimeException e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to save the stopwatch." : e.getMessage());
        }
    }

    private void resetCountdown() {
        countdownTicker.stop();
        countdownRunning = false;
        countdownStartedAt = null;
        int minutes = ((Number) countdownMinutes.getValue()).intValue();
        countdownRemainingSeconds = Math.max(1, minutes) * 60;
        countdownStart.setText("Start");
        updateCountdownClock();
    }

    private void toggleCountdown() {
        if (countdownRunning) {
            countdownTicker.stop();
            countdownRunning = false;
            countdownStart.setText("Resume");
            return;
        }
        if (countdownRemainingSeconds <= 0) {
            resetCountdown();
        }
        countdownStartedAt = LocalDateTime.now().minusSeconds(
                Math.max(0, minutesFromSpinner() * 60 - countdownRemainingSeconds));
        countdownRunning = true;
        countdownTicker.start();
        countdownStart.setText("Pause");
    }

    private void tickCountdown() {
        countdownRemainingSeconds--;
        if (countdownRemainingSeconds <= 0) {
            countdownRemainingSeconds = 0;
            countdownTicker.stop();
            countdownRunning = false;
            countdownStart.setText("Start");
            updateCountdownClock();
            LocalDateTime end = LocalDateTime.now();
            if (saveCountdown.isSelected() && countdownStartedAt != null) {
                try {
                    saveSession(PomodoroMode.FOCUS, countdownStartedAt, end, "Countdown");
                } catch (RuntimeException e) {
                    Dialogs.error(this, e.getMessage() == null ? "Unable to save the countdown." : e.getMessage());
                }
            } else {
                frame.showNotification("Countdown finished", false);
            }
            resetCountdown();
            return;
        }
        updateCountdownClock();
    }

    private void saveSession(PomodoroMode modeValue, LocalDateTime start, LocalDateTime end, String prefix) {
        if (Duration.between(start, end).toMinutes() < 1) {
            start = end.minusMinutes(1);
        }
        Object linked = target.getSelectedItem();
        Integer subjectId = null;
        Integer topicId = null;
        Integer taskId = null;
        if (linked instanceof Subject) {
            subjectId = ((Subject) linked).getId();
        } else if (linked instanceof Task) {
            Task task = (Task) linked;
            taskId = task.getId();
            subjectId = task.getSubjectId();
            topicId = task.getTopicId();
        }
        String text = notes.getText();
        String label = prefix == null || prefix.trim().isEmpty() ? text
                : text == null || text.trim().isEmpty() ? prefix : prefix + " - " + text.trim();
        Integer planned = null;
        if (modeValue == PomodoroMode.FOCUS) {
            int plannedMinutes = context.getPomodoroService().focusMinutes();
            if (totalSeconds > 0 && (prefix == null || prefix.trim().isEmpty())) {
                plannedMinutes = Math.max(1, totalSeconds / 60);
            } else if ("Stopwatch".equalsIgnoreCase(prefix)) {
                plannedMinutes = (int) Math.max(1, Duration.between(start, end).toMinutes());
            } else if ("Countdown".equalsIgnoreCase(prefix)) {
                plannedMinutes = Math.max(1, minutesFromSpinner());
            }
            planned = Integer.valueOf(Math.max(1, plannedMinutes));
        }
        com.studyworkspace.model.PomodoroSession completed = context.getPomodoroService().complete(start, end, subjectId, topicId, taskId, modeValue, label, planned);
        frame.showNotification("Completed " + modeValue.displayName() + " session", false);
        notes.setText("");
        refreshHistory();
        refreshDailyGoal();
        if (modeValue == PomodoroMode.FOCUS && completed != null && completed.getId() > 0) {
            offerReflection(completed.getId());
        }
    }

    private void offerReflection(int pomodoroId) {
        StudySession linked = null;
        try {
            linked = context.getPomodoroService().findLinkedStudySession(pomodoroId);
        } catch (RuntimeException e) {
            Dialogs.error(this, "Session saved, but reflection could not be opened: " + (e.getMessage() == null ? "" : e.getMessage()));
            return;
        }
        if (linked == null) {
            return; // no linked study session (non-focus) or unavailable
        }
        int choice = javax.swing.JOptionPane.showConfirmDialog(this,
                "Do you want to write a reflection for this study session?",
                "Session reflection", javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE);
        if (choice != javax.swing.JOptionPane.YES_OPTION) {
            return;
        }
        try {
            boolean saved = SessionReflectionDialog.open(this, context, linked);
            if (saved) {
                frame.showNotification("Reflection saved", false);
                refreshHistory();
            }
        } catch (RuntimeException e) {
            Dialogs.error(this, "Session was saved. Reflection could not be saved: " + (e.getMessage() == null ? "Unknown error" : e.getMessage()));
        }
    }

    private void updateClock() {
        timerDial.setTime(String.format("%02d:%02d", remainingSeconds / 60, remainingSeconds % 60));
        int done = totalSeconds == 0 ? 0 : (int) ((totalSeconds - remainingSeconds) * 100L / totalSeconds);
        timerDial.setProgress(done);
        timerDial.setCaption(currentMode().displayName());
        timerDial.setRunning(running);
        timerDial.setBreakMode(currentMode() != PomodoroMode.FOCUS);
        hint.setText(running ? currentMode().displayName() + " in progress"
                : remainingSeconds >= totalSeconds ? "Ready to focus" : "Paused");
    }

    private void updateStopwatchClock() {
        stopwatchClock.setText(formatClock(stopwatchSeconds));
    }

    private void updateCountdownClock() {
        countdownClock.setText(formatClock(countdownRemainingSeconds));
        int total = minutesFromSpinner() * 60;
        int done = total == 0 ? 0 : (int) ((total - countdownRemainingSeconds) * 100L / total);
        countdownProgress.setValue(done);
        countdownProgress.setString("Countdown · " + done + "%");
    }

    private int minutesFromSpinner() {
        Object value = countdownMinutes.getValue();
        return value instanceof Number ? Math.max(1, ((Number) value).intValue()) : 10;
    }

    private void refreshDailyGoal() {
        LocalDate today = LocalDate.now();
        long done = context.getPomodoroService().focusMinutes(
                DateUtils.startOfDay(today), DateUtils.endOfDay(today));
        int goal = context.getPomodoroService().dailyGoalMinutes();
        int percent = goal == 0 ? 0 : (int) Math.min(100, done * 100L / goal);
        dailyGoal.setText("Today's focus: " + DateUtils.duration(done) + " / " + DateUtils.duration(goal));
        goalProgress.setValue(percent);
        goalProgress.setString(percent + "%");
    }

    private boolean equalId(Object first, Object second) {
        if (first instanceof Subject && second instanceof Subject) {
            return Integer.valueOf(((Subject) first).getId()).equals(Integer.valueOf(((Subject) second).getId()));
        }
        if (first instanceof Task && second instanceof Task) {
            return Integer.valueOf(((Task) first).getId()).equals(Integer.valueOf(((Task) second).getId()));
        }
        return false;
    }

    private static JLabel bigLabel(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 42f));
        label.setForeground(ThemeManager.text());
        return label;
    }

    private static String formatClock(long seconds) {
        long value = Math.max(0, seconds);
        return String.format("%02d:%02d:%02d", value / 3600, (value % 3600) / 60, value % 60);
    }

    private PomodoroMode currentMode() {
        PomodoroMode selected = mode.getItemAt(mode.getSelectedIndex());
        return selected == null ? PomodoroMode.FOCUS : selected;
    }

    private int durationSeconds(PomodoroMode selected) {
        int minutes;
        if (selected == PomodoroMode.SHORT_BREAK) {
            minutes = context.getPomodoroService().shortBreakMinutes();
        } else if (selected == PomodoroMode.LONG_BREAK) {
            minutes = context.getPomodoroService().longBreakMinutes();
        } else {
            minutes = context.getPomodoroService().focusMinutes();
        }
        return Math.max(1, minutes) * 60;
    }

    private void applyPreset(String name) {
        int focus;
        int shortBreak;
        int longBreak;
        if (PRESETS[1].equals(name)) {
            focus = 25;
            shortBreak = 5;
            longBreak = 15;
        } else if (PRESETS[2].equals(name)) {
            focus = 50;
            shortBreak = 10;
            longBreak = 15;
        } else if (PRESETS[3].equals(name)) {
            focus = 90;
            shortBreak = 15;
            longBreak = 20;
        } else {
            return;
        }
        context.getSettingsService().set("focus.preset", name);
        context.getSettingsService().set("focus.minutes", String.valueOf(focus));
        context.getSettingsService().set("focus.shortBreakMinutes", String.valueOf(shortBreak));
        context.getSettingsService().set("focus.longBreakMinutes", String.valueOf(longBreak));
        resetTimer();
        frame.showNotification("Focus preset applied: " + name, false);
    }

    private void syncPresetSelection() {
        int focus = context.getPomodoroService().focusMinutes();
        int shortBreak = context.getPomodoroService().shortBreakMinutes();
        int longBreak = context.getPomodoroService().longBreakMinutes();
        String name = PRESETS[0];
        if (focus == 25 && shortBreak == 5 && longBreak == 15) {
            name = PRESETS[1];
        } else if (focus == 50 && shortBreak == 10 && longBreak == 15) {
            name = PRESETS[2];
        } else if (focus == 90 && shortBreak == 15 && longBreak == 20) {
            name = PRESETS[3];
        }
        if (!name.equals(preset.getSelectedItem())) {
            applyingPreset = true;
            preset.setSelectedItem(name);
            applyingPreset = false;
        }
    }

    private JPanel historyCard() {
        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        card.add(Ui.title("Recent sessions"), BorderLayout.NORTH);
        Ui.styleTable(history);
        history.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        history.setAutoCreateRowSorter(true);
        history.getColumnModel().getColumn(0).setMinWidth(0);
        history.getColumnModel().getColumn(0).setMaxWidth(0);
        history.getColumnModel().getColumn(0).setPreferredWidth(0);
        card.add(Ui.scroll(history), BorderLayout.CENTER);
        JPanel buttons = Ui.toolbar(historyFilter, historySearch, exportHistoryButton, reflectButton, viewAllButton, deleteHistoryButton);
        buttons.setBorder(new EmptyBorder(8, 0, 0, 0));
        card.add(buttons, BorderLayout.SOUTH);
        updateHistoryButtons();
        return card;
    }

    private void refreshHistory() {
        String filter = String.valueOf(historyFilter.getSelectedItem());
        String search = historySearch.getText();
        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<PomodoroSession> sessions = context.getPomodoroService().recent(200);
        historyModel.setRowCount(0);
        visibleSessions.clear();
        for (PomodoroSession session : sessions) {
            String mode = session.getMode() == null ? "" : session.getMode().displayName();
            if (!"All modes".equals(filter) && !filter.equals(mode)) {
                continue;
            }
            String subject = session.getSubjectName() == null ? "" : session.getSubjectName();
            String task = session.getTaskTitle() == null ? "" : session.getTaskTitle();
            String label = mode;
            if (!task.isEmpty()) {
                label += " · " + task;
            } else if (!subject.isEmpty()) {
                label += " · " + subject;
            }
            String sessionNotes = session.getNotes() == null ? "" : session.getNotes();
            if (!needle.isEmpty()) {
                String haystack = label + " " + sessionNotes + " " + subject + " " + task;
                if (!haystack.toLowerCase(Locale.ROOT).contains(needle)) {
                    continue;
                }
            }
            visibleSessions.add(session);
            historyModel.addRow(new Object[] {
                    Integer.valueOf(session.getId()),
                    label,
                    DateUtils.format(session.getStart(), "MMM d HH:mm"),
                    Integer.valueOf(session.getDurationMinutes()),
                    sessionNotes
            });
        }
        updateHistoryButtons();
    }

    private PomodoroSession selectedSession() {
        int row = history.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int modelRow = history.convertRowIndexToModel(row);
        return modelRow >= 0 && modelRow < visibleSessions.size() ? visibleSessions.get(modelRow) : null;
    }

    private void updateHistoryButtons() {
        PomodoroSession selected = selectedSession();
        deleteHistoryButton.setEnabled(selected != null);
        reflectButton.setEnabled(selected != null && selected.getMode() == PomodoroMode.FOCUS);
        exportHistoryButton.setEnabled(!visibleSessions.isEmpty());
    }

    private void openReflectionForSelected() {
        PomodoroSession selected = selectedSession();
        if (selected == null) return;
        if (selected.getMode() != PomodoroMode.FOCUS) {
            Dialogs.info(this, "Reflection is available for completed focus sessions.");
            return;
        }
        StudySession linked = null;
        try {
            linked = context.getPomodoroService().findLinkedStudySession(selected.getId());
        } catch (RuntimeException e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to load session." : e.getMessage());
            return;
        }
        if (linked == null) {
            Dialogs.info(this, "No linked study session found for this entry.");
            return;
        }
        try {
            SessionReflectionDialog.open(this, context, linked);
            refreshHistory();
        } catch (RuntimeException e) {
            Dialogs.error(this, "Unable to open reflection: " + (e.getMessage() == null ? "Unknown error" : e.getMessage()));
        }
    }

    private void deleteSelectedSession() {
        PomodoroSession session = selectedSession();
        if (session == null) {
            return;
        }
        if (!Dialogs.confirm(this, "Delete session",
                "Delete this focus session and its linked study time?")) {
            return;
        }
        try {
            context.getPomodoroService().deleteSession(session.getId());
            frame.showNotification("Focus session deleted", false);
            refreshHistory();
            refreshDailyGoal();
        } catch (RuntimeException e) {
            Dialogs.error(this, e.getMessage() == null
                    ? "Unable to delete the focus session." : e.getMessage());
        }
    }

    private void exportHistoryCsv() {
        try {
            Path directory = AppConfig.getUserDataDir().resolve("exports");
            Files.createDirectories(directory);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            Path file = directory.resolve("focus-sessions-" + stamp + ".csv");
            StringBuilder content = new StringBuilder("\uFEFF");
            content.append("Id,Mode,Started,Minutes,Subject,Task,Notes\n");
            for (PomodoroSession session : visibleSessions) {
                content.append(session.getId()).append(',')
                        .append(csvValue(session.getMode() == null ? "" : session.getMode().displayName())).append(',')
                        .append(csvValue(DateUtils.format(session.getStart(), "yyyy-MM-dd HH:mm"))).append(',')
                        .append(session.getDurationMinutes()).append(',')
                        .append(csvValue(session.getSubjectName())).append(',')
                        .append(csvValue(session.getTaskTitle())).append(',')
                        .append(csvValue(session.getNotes())).append('\n');
            }
            Files.write(file, content.toString().getBytes(StandardCharsets.UTF_8));
            frame.showNotification("Exported " + file.getFileName(), false);
        } catch (IOException e) {
            Dialogs.error(this, e.getMessage() == null
                    ? "Unable to export focus sessions." : e.getMessage());
        }
    }

    private static String csvValue(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return '"' + text.replace("\"", "\"\"") + '"';
    }
}
