package com.studyworkspace.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.command.Command;
import com.studyworkspace.command.CommandRegistry;
import com.studyworkspace.command.KeybindingDispatcher;
import com.studyworkspace.command.KeybindingManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.config.ConfigurationManager;
import com.studyworkspace.config.plugin.WorkspaceRegistry;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.controller.NavigationController;
import com.studyworkspace.i18n.Localization;
import com.studyworkspace.model.Reminder;
import com.studyworkspace.service.SecurityService;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Sidebar;
import com.studyworkspace.view.dialogs.CommandPaletteDialog;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.pages.CalendarPanel;
import com.studyworkspace.view.pages.FocusPanel;
import com.studyworkspace.view.pages.HabitsPanel;
import com.studyworkspace.view.pages.NotesPanel;
import com.studyworkspace.view.pages.HomePanel;
import com.studyworkspace.view.pages.InsightsPanel;
import com.studyworkspace.view.pages.MusicPanel;
import com.studyworkspace.view.dialogs.QuickFindDialog;
import com.studyworkspace.view.dialogs.SecurityDialog;
import com.studyworkspace.view.pages.SettingsPanel;
import com.studyworkspace.view.pages.StudyManagerPanel;
import com.studyworkspace.view.pages.StudySessionHistoryPanel;
import com.studyworkspace.view.pages.TimetablePanel;

public class MainFrame extends JFrame {
    private final AppContext context;
    private final ConfigurationManager configuration;
    private final CommandRegistry commands;
    private final KeybindingManager keybindings;
    private final ActionController actions;
    private final KeybindingDispatcher keyDispatcher;
    private final NavigationController navigation;
    private final Sidebar sidebar;
    private final JPanel content = new JPanel();
    private final RoundPanel toast = new RoundPanel(new BorderLayout(12, 8));
    private final RoundPanel toastIcon = new RoundPanel(new GridBagLayout());
    private final JLabel toastGlyph = new JLabel();
    private final JLabel toastLabel = new JLabel();
    private String appliedAppearance = "";
    private String appliedWorkspace = "";
    private String appliedBehavior = "";
    private String lastPage = AppConfig.PAGE_HOME;

    public MainFrame(AppContext context) {
        super(AppConfig.APP_NAME + " " + VersionInfo.display() + " — Personal Study Workspace");
        setIconImages(Icons.windowImages());
        this.context = context;
        this.configuration = context.getConfigurationManager();
        this.commands = context.getCommandRegistry();
        this.keybindings = context.getKeybindingManager();
        this.actions = new ActionController(context, this);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1440, 900);
        setMinimumSize(new java.awt.Dimension(1080, 680));
        setLocationRelativeTo(null);
        getContentPane().setBackground(ThemeManager.surface());

        JPanel root = new JPanel(new BorderLayout());
        setContentPane(root);
        sidebar = new Sidebar(context, this);
        root.add(sidebar, BorderLayout.WEST);

        JLayeredPane layer = new JLayeredPane();
        root.add(layer, BorderLayout.CENTER);
        content.setBackground(ThemeManager.surface());
        navigation = new NavigationController(content);

        navigation.register(AppConfig.PAGE_HOME, "Home", new HomePanel(context, this));
        navigation.register(AppConfig.PAGE_CALENDAR, "Calendar", new CalendarPanel(context, this));
        navigation.register(AppConfig.PAGE_TIMETABLE, "Timetable", new TimetablePanel(context, this));
        navigation.register(AppConfig.PAGE_STUDY, "Study Manager", new StudyManagerPanel(context, this));
        navigation.register(AppConfig.PAGE_FOCUS, "Focus", new FocusPanel(context, this));
        navigation.register(AppConfig.PAGE_SESSIONS, "Sessions", new StudySessionHistoryPanel(context, this));
        navigation.register(AppConfig.PAGE_NOTES, "Notes", new NotesPanel(context, this));
        navigation.register(AppConfig.PAGE_HABITS, "Habits", new HabitsPanel(context, this));
        navigation.register(AppConfig.PAGE_INSIGHTS, "Insights", new InsightsPanel(context, this));
        navigation.register(AppConfig.PAGE_MUSIC, "Music", new MusicPanel(context, this));
        navigation.register(AppConfig.PAGE_SETTINGS, "Settings", new SettingsPanel(context, this));
        layer.add(content, JLayeredPane.DEFAULT_LAYER);

        toast.setBackground(ThemeManager.elevated());
        toast.setBorderColor(ThemeManager.strongBorder());
        toast.setBorder(new javax.swing.border.EmptyBorder(12, 14, 12, 14));
        toast.setArc(16);
        toastIcon.setArc(10);
        toastIcon.setBackground(ThemeManager.successBackground());
        toastIcon.setBorderColor(ThemeManager.successForeground());
        toastIcon.setPreferredSize(new Dimension(32, 32));
        toastIcon.setMinimumSize(new Dimension(32, 32));
        toastIcon.add(toastGlyph);
        toast.add(toastIcon, BorderLayout.WEST);
        toast.add(toastLabel, BorderLayout.CENTER);
        toast.setVisible(false);
        layer.add(toast, JLayeredPane.PALETTE_LAYER);

        layer.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                content.setBounds(0, 0, layer.getWidth(), layer.getHeight());
                placeToast();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                requestExit();
            }
        });

        Timer reminderTimer = new Timer(30000, e -> checkDueReminders());
        reminderTimer.setInitialDelay(15000);
        reminderTimer.start();

        registerCommands();
        keyDispatcher = new KeybindingDispatcher(this, keybindings, commands);
        keyDispatcher.install();
        configuration.addListener(snapshot -> SwingUtilities.invokeLater(this::applyConfiguration));
        applyConfiguration();
        String startup = configuration.getBoolean("workspace.restoreLastPage", false)
                ? AppConfig.get("window.lastPage", configuration.getString("workspace.defaultPage",
                        AppConfig.PAGE_HOME))
                : configuration.getString("workspace.defaultPage", AppConfig.PAGE_HOME);
        navigate(startup);
        if ("true".equals(AppConfig.get("window.maximized", "false"))) {
            setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
        Localization.applyWindow(this);
    }

    public void openSubjectDetail(com.studyworkspace.model.Subject subject) {
        if (subject == null) return;
        navigate(AppConfig.PAGE_STUDY);
        JComponent view = navigation.view(AppConfig.PAGE_STUDY);
        if (view instanceof StudyManagerPanel) {
            ((StudyManagerPanel) view).openSubjectDetail(subject);
        }
    }

    public void openSubjectTopic(int subjectId, Integer topicId) {
        com.studyworkspace.model.Subject subject = context.getSubjectService().findById(subjectId);
        if (subject == null) return;
        openSubjectDetail(subject);
        JComponent view = navigation.view(AppConfig.PAGE_STUDY);
        if (view instanceof StudyManagerPanel) {
            ((StudyManagerPanel) view).openSubjectTopic(subjectId, topicId);
        }
    }

    public void navigate(String page) {
        navigation.show(page);
        lastPage = navigation.current();
        sidebar.setActive(lastPage);
        refreshCurrent();
    }

    public void showStudyTab(String tab) {
        navigate(AppConfig.PAGE_STUDY);
        JComponent view = navigation.view(AppConfig.PAGE_STUDY);
        if (view instanceof StudyManagerPanel) {
            ((StudyManagerPanel) view).showTab(tab);
        }
    }

    public void showSubject(String name) {
        navigate(AppConfig.PAGE_STUDY);
        JComponent view = navigation.view(AppConfig.PAGE_STUDY);
        if (view instanceof StudyManagerPanel) {
            ((StudyManagerPanel) view).showSubject(name);
        }
    }

    public void showStudyTabForTag(String tab, String tagName) {
        showStudyTab(tab);
        JComponent view = navigation.view(AppConfig.PAGE_STUDY);
        if (view instanceof StudyManagerPanel) {
            ((StudyManagerPanel) view).setTagFilter(tagName);
        }
    }

    public void startFocus(Integer subjectId, Integer taskId) {
        navigate(AppConfig.PAGE_FOCUS);
        JComponent view = navigation.view(AppConfig.PAGE_FOCUS);
        if (view instanceof FocusPanel) {
            ((FocusPanel) view).startFocusFor(subjectId, taskId);
        }
    }

    public void playFocusSound() {
        navigate(AppConfig.PAGE_MUSIC);
        if (!context.getMusicService().startAmbientByName(null)) {
            showNotification("Focus sound is unavailable", true);
        }
    }

    public void openSessionHistory(Integer subjectId, Integer topicId, String sourceType) {
        navigate(AppConfig.PAGE_SESSIONS);
        javax.swing.JComponent view = navigation.view(AppConfig.PAGE_SESSIONS);
        if (view instanceof com.studyworkspace.view.pages.StudySessionHistoryPanel) {
            ((com.studyworkspace.view.pages.StudySessionHistoryPanel) view).applyFilters(subjectId, topicId, sourceType);
        }
    }

    public void openNote(int noteId) {
        navigate(AppConfig.PAGE_NOTES);
        JComponent view = navigation.view(AppConfig.PAGE_NOTES);
        if (view instanceof com.studyworkspace.view.pages.NotesPanel) {
            ((com.studyworkspace.view.pages.NotesPanel) view).openNote(noteId);
        }
    }

    private void registerCommands() {
        commands.register(new Command("palette.open", "Command Palette", "General",
                "Search and run any StudySpace command", "commands actions run", "Ctrl+Shift+P",
                () -> CommandPaletteDialog.open(this, this)));
        commands.register(new Command("quickfind.open", "Quick Find", "General",
                "Search subjects, tasks, schedules, goals and documents", "search jump find", "Ctrl+K",
                () -> QuickFindDialog.open(this, this)));
        commands.register(new Command("app.lock", "Lock StudySpace", "Security",
                "Lock the window with your PIN", "pin lock security", "Ctrl+L", this::lock));
        commands.register(new Command("sidebar.toggle", "Toggle Sidebar", "Workspace",
                "Show or hide the navigation sidebar", "nav panel workspace", "Ctrl+B", this::toggleSidebar));
        commands.register(new Command("theme.toggle", "Toggle Theme", "Appearance",
                "Switch between light and dark appearance", "dark light appearance", "Ctrl+Shift+D",
                this::toggleTheme));
        commands.register(new Command("config.reload", "Reload Configuration", "Configuration",
                "Reload settings from disk", "settings refresh files", "Ctrl+Alt+R",
                this::reloadConfigurationAsync));
        commands.register(new Command("profile.next", "Next Profile", "Configuration",
                "Switch to the next configuration profile", "profiles workspace", "Ctrl+Alt+P",
                this::nextProfile));
        commands.register(new Command("config.open", "Open Configuration Center", "Configuration",
                "Manage settings, profiles, keybindings and files", "settings preferences advanced", "",
                this::showConfiguration));
        commands.register(new Command("nav.home", "Go to Home", "Navigation", "Open the Home page",
                "dashboard", "Ctrl+1", () -> navigate(AppConfig.PAGE_HOME)));
        commands.register(new Command("nav.calendar", "Go to Calendar", "Navigation",
                "Open the Calendar page", "schedule classes", "Ctrl+2", () -> navigate(AppConfig.PAGE_CALENDAR)));
        commands.register(new Command("nav.timetable", "Go to Timetable", "Navigation",
                "Open the weekly class timetable", "classes schedule grid", "Ctrl+8",
                () -> navigate(AppConfig.PAGE_TIMETABLE)));
        commands.register(new Command("nav.study", "Go to Study Manager", "Navigation",
                "Open the Study Manager page", "subjects tasks goals library", "Ctrl+3",
                () -> navigate(AppConfig.PAGE_STUDY)));
        commands.register(new Command("nav.focus", "Go to Focus", "Navigation", "Open the Focus page",
                "timer pomodoro", "Ctrl+4", () -> navigate(AppConfig.PAGE_FOCUS)));
        commands.register(new Command("nav.sessions", "Go to Sessions", "Navigation",
                "Open study session history", "history reflection sessions", "Ctrl+9",
                () -> navigate(AppConfig.PAGE_SESSIONS)));
        commands.register(new Command("nav.insights", "Go to Insights", "Navigation",
                "Open the Insights page", "statistics charts", "Ctrl+5", () -> navigate(AppConfig.PAGE_INSIGHTS)));
        commands.register(new Command("nav.notes", "Go to Notes", "Navigation", "Open the Notes page",
                "notes journal write", "Ctrl+0", () -> navigate(AppConfig.PAGE_NOTES)));
        commands.register(new Command("nav.habits", "Go to Habits", "Navigation", "Open the Habits page",
                "habits routine tracker", "Ctrl+H", () -> navigate(AppConfig.PAGE_HABITS)));
                commands.register(new Command("nav.music", "Go to Music", "Navigation", "Open the Music page",
                "audio ambient focus sounds", "Ctrl+6", () -> navigate(AppConfig.PAGE_MUSIC)));
        commands.register(new Command("nav.settings", "Go to Settings", "Navigation",
                "Open the Settings page", "preferences appearance backup", "Ctrl+7",
                () -> navigate(AppConfig.PAGE_SETTINGS)));
        commands.register(new Command("nav.calendar.week", "Calendar Week", "Navigation",
                "Jump to the calendar week view", "schedule week", "Ctrl+Shift+C",
                () -> navigate(AppConfig.PAGE_CALENDAR)));
        commands.register(new Command("nav.study.tasks", "Open Tasks", "Navigation",
                "Jump to the Study Manager task list", "todo tasks", "Ctrl+Shift+T",
                () -> showStudyTab("tasks")));
        commands.register(new Command("action.task.new", "New Task", "Tasks", "Create a task",
                "add todo", "", () -> actions.addTask(this)));
        commands.register(new Command("action.subject.new", "New Subject", "Study", "Create a subject",
                "add course", "", () -> actions.addSubject(this)));
        commands.register(new Command("action.goal.new", "New Goal", "Study", "Create a goal",
                "add target", "", () -> actions.addGoal(this)));
        commands.register(new Command("action.schedule.new", "New Schedule", "Calendar",
                "Create a schedule entry", "add class", "",
                () -> actions.addSchedule(this, java.time.LocalDate.now())));
        commands.register(new Command("action.timetable.class.new", "New Class", "Timetable",
                "Add a class to the active timetable", "add lesson schedule", "",
                () -> actions.addTimetableClass(this, java.time.LocalDate.now())));
        commands.register(new Command("action.timetable.manage", "Manage Timetable", "Timetable",
                "Create, edit or activate a timetable", "term semester settings", "",
                () -> actions.manageTimetable(this)));
        commands.register(new Command("action.focus.start", "Start Focus", "Focus",
                "Start a Pomodoro session", "timer pomodoro", "", () -> startFocus(null, null)));
        commands.register(new Command("action.focus.mode", "Toggle Focus Mode", "Home",
                "Simplify the Home dashboard", "minimal dashboard", "", () -> {
                    JComponent home = view(AppConfig.PAGE_HOME);
                    if (home instanceof HomePanel) {
                        ((HomePanel) home).toggleFocusMode();
                    }
                }));
        commands.register(new Command("action.export.workspace", "Export Workspace JSON", "Data",
                "Save a portable workspace snapshot", "backup export json", "", () -> {
                    try {
                        java.nio.file.Path path = context.getExportService().exportWorkspaceJson();
                        showNotification("Workspace exported: " + path.getFileName(), false);
                    } catch (Exception e) {
                        showNotification(e.getMessage() == null ? "Unable to export the workspace." : e.getMessage(),
                                true);
                    }
                }));
        commands.register(new Command("action.sound.start", "Start Focus Sound", "Music",
                "Play a generated ambient sound", "ambient rain ocean", "", this::playFocusSound));
        commands.register(new Command("action.audio.stop", "Stop Audio", "Music",
                "Stop music and focus sounds", "stop silence", "", () -> context.getMusicService().stop()));
    }

    public boolean runCommand(String commandId) {
        boolean executed = commands.execute(commandId);
        if (!executed) {
            showNotification("Command is not available", true);
        }
        return executed;
    }

    private void toggleSidebar() {
        configuration.set("workspace.sidebarVisible",
                !configuration.getBoolean("workspace.sidebarVisible", true));
    }

    private void toggleTheme() {
        String next = ThemeManager.isDark() ? "light" : "dark";
        configuration.set("appearance.theme", next);
    }

    private void nextProfile() {
        try {
            List<String> profiles = configuration.listProfiles();
            if (profiles.isEmpty()) {
                return;
            }
            int index = profiles.indexOf(configuration.activeProfile());
            String next = profiles.get((index + 1) % profiles.size());
            configuration.switchProfile(next);
            showNotification("Profile: " + next, false);
        } catch (RuntimeException e) {
            showNotification(e.getMessage() == null ? "Unable to switch profile" : e.getMessage(), true);
        }
    }

    private void reloadConfigurationAsync() {
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() {
                configuration.reload();
                return null;
            }

            @Override protected void done() {
                try {
                    get();
                    showNotification("Configuration reloaded", false);
                } catch (Exception e) {
                    showNotification("Unable to reload configuration", true);
                }
            }
        };
        worker.execute();
    }

    private void showConfiguration() {
        navigate(AppConfig.PAGE_SETTINGS);
        JComponent view = navigation.view(AppConfig.PAGE_SETTINGS);
        if (view instanceof SettingsPanel) {
            ((SettingsPanel) view).showConfigurationTab();
        }
    }

    public void applyConfiguration() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::applyConfiguration);
            return;
        }
        String appearance = configuration.getString("appearance.theme", "light") + "|"
                + configuration.getString("appearance.accent", "Indigo") + "|"
                + configuration.getString("appearance.accentColor", "") + "|"
                + configuration.getString("appearance.density", "Comfortable") + "|"
                + configuration.getInteger("appearance.fontScale", 100) + "|"
                + configuration.getString("appearance.fontFamily", "");
        if (!appearance.equals(appliedAppearance) || appliedAppearance.isEmpty()) {
            ThemeManager.apply(configuration.getString("appearance.theme", "light"),
                    configuration.getString("appearance.accent", "Indigo"),
                    configuration.getString("appearance.accentColor", ""),
                    configuration.getString("appearance.density", "Comfortable"),
                    configuration.getInteger("appearance.fontScale", 100),
                    configuration.getString("appearance.fontFamily", ""));
            appliedAppearance = appearance;
            getContentPane().setBackground(ThemeManager.surface());
            SwingUtilities.updateComponentTreeUI(this);
            revalidate();
            repaint();
        }
        String workspace = configuration.getBoolean("workspace.sidebarVisible", true) + "|"
                + configuration.getInteger("appearance.sidebarWidth", 232) + "|"
                + configuration.get("workspace.navOrder") + "|"
                + configuration.get("workspace.navHidden");
        if (!workspace.equals(appliedWorkspace) || appliedWorkspace.isEmpty()) {
            sidebar.applyConfiguration(configuration);
            sidebar.setVisible(configuration.getBoolean("workspace.sidebarVisible", true));
            appliedWorkspace = workspace;
            revalidate();
        }
        String behavior = configuration.getBoolean("behavior.hotReload", true) + "|"
                + configuration.getBoolean("behavior.autoSave", true);
        if (!behavior.equals(appliedBehavior)) {
            appliedBehavior = behavior;
            if (configuration.getBoolean("behavior.hotReload", true)) {
                configuration.startWatching();
            } else {
                configuration.stopWatching();
            }
        }
    }

    private void requestExit() {
        if (configuration.getBoolean("behavior.confirmBeforeExit", false)
                && !Dialogs.confirm(this, "Exit StudySpace", "Close StudySpace now?")) {
            return;
        }
        context.getMusicService().dispose();
        AppConfig.set("window.maximized", String.valueOf(getExtendedState() == JFrame.MAXIMIZED_BOTH));
        AppConfig.set("window.lastPage", lastPage);
        if (context.getSettingsService().autoBackupOnExit()) {
            try {
                context.getSettingsService().backup();
            } catch (IOException ex) {
                System.err.println("Auto backup failed: " + ex.getMessage());
            }
        }
        try {
            configuration.flush();
        } catch (RuntimeException ex) {
            System.err.println("Cannot flush configuration: " + ex.getMessage());
        }
        context.close();
        keyDispatcher.uninstall();
        dispose();
        System.exit(0);
    }

    public void refreshPlugins() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refreshPlugins);
            return;
        }
        for (WorkspaceRegistry.WorkspaceItem item : context.getPluginManager().workspaceItems()) {
            if (item.hasView() && !navigation.contains(item.id())) {
                JComponent view = item.view();
                if (view != null) {
                    navigation.register(item.id(), item.label(), view);
                }
            }
        }
        appliedAppearance = "";
        sidebar.applyConfiguration(configuration);
        applyConfiguration();
    }

    public String currentPage() { return navigation.current(); }

    public JComponent view(String page) { return navigation.view(page); }

    public void lock() {
        SecurityService security = context.getSecurityService();
        if (!security.isEnabled()) {
            showNotification("Enable PIN lock first", true);
            return;
        }
        setVisible(false);
        boolean unlocked = SecurityDialog.unlock(this, security);
        setVisible(true);
        toFront();
        if (unlocked) {
            showNotification("Welcome back", false);
        }
    }

    public void refreshCurrent() {
        for (Component view : content.getComponents()) {
            if (view instanceof Refreshable && view.isVisible()) {
                ((Refreshable) view).refresh();
            }
        }
    }

    public void refreshAll() {
        for (Component view : content.getComponents()) {
            if (view instanceof Refreshable) {
                ((Refreshable) view).refresh();
            }
        }
    }

    public void showNotification(String message, boolean error) {
        toastLabel.setText(message);
        toastGlyph.setIcon(Icons.get(error ? "info" : "check", 16,
                error ? ThemeManager.danger() : ThemeManager.success()));
        toastIcon.setBackground(error ? ThemeManager.dangerBackground() : ThemeManager.successBackground());
        toastIcon.setBorderColor(error ? ThemeManager.danger() : ThemeManager.success());
        toast.setBorderColor(error ? ThemeManager.danger() : ThemeManager.success());
        toast.setVisible(true);
        toast.revalidate();
        placeToast();
        Timer timer = new Timer(3600, e -> toast.setVisible(false));
        timer.setRepeats(false);
        timer.start();
    }

    private void checkDueReminders() {
        try {
            if (!context.getReminderService().isEnabled()) {
                return;
            }
            List<Reminder> due = context.getReminderService().due();
            if (due.isEmpty()) {
                return;
            }
            StringBuilder message = new StringBuilder();
            for (Reminder reminder : due) {
                if (message.length() > 0) {
                    message.append(", ");
                }
                message.append(reminder.getTaskTitle());
                context.getReminderService().markSent(reminder.getId());
            }
            showNotification("Due soon: " + message, false);
        } catch (RuntimeException e) {
            showNotification("Unable to check reminders", true);
        }
    }

    private void placeToast() {
        JLayeredPane layer = (JLayeredPane) toast.getParent();
        if (layer == null) {
            return;
        }
        int width = Math.min(420, Math.max(280, layer.getWidth() - 300));
        int height = Math.max(56, toast.getPreferredSize().height);
        toast.setBounds(layer.getWidth() - width - 24, layer.getHeight() - height - 24, width, height);
    }

    public AppContext getContext() { return context; }
}
