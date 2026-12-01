package com.studyworkspace.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;

import java.awt.GridBagLayout;
import java.awt.KeyboardFocusManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.Timer;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.controller.NavigationController;
import com.studyworkspace.i18n.Localization;
import com.studyworkspace.model.Reminder;
import com.studyworkspace.service.SecurityService;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Sidebar;
import com.studyworkspace.view.pages.CalendarPanel;
import com.studyworkspace.view.pages.FocusPanel;
import com.studyworkspace.view.pages.HomePanel;
import com.studyworkspace.view.pages.InsightsPanel;
import com.studyworkspace.view.pages.MusicPanel;
import com.studyworkspace.view.dialogs.QuickFindDialog;
import com.studyworkspace.view.dialogs.SecurityDialog;
import com.studyworkspace.view.pages.SettingsPanel;
import com.studyworkspace.view.pages.StudyManagerPanel;

public class MainFrame extends JFrame {
    private static final String[] SHORTCUT_PAGES = {
            AppConfig.PAGE_HOME, AppConfig.PAGE_CALENDAR, AppConfig.PAGE_STUDY,
            AppConfig.PAGE_FOCUS, AppConfig.PAGE_INSIGHTS, AppConfig.PAGE_MUSIC, AppConfig.PAGE_SETTINGS
    };

    private final AppContext context;
    private final NavigationController navigation;
    private final Sidebar sidebar;
    private final JPanel content = new JPanel();
    private final RoundPanel toast = new RoundPanel(new BorderLayout(12, 8));
    private final RoundPanel toastIcon = new RoundPanel(new GridBagLayout());
    private final JLabel toastGlyph = new JLabel();
    private final JLabel toastLabel = new JLabel();

    public MainFrame(AppContext context) {
        super(AppConfig.APP_NAME + " " + VersionInfo.display() + " — Personal Study Workspace");
        setIconImages(Icons.windowImages());
        this.context = context;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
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
        navigation.register(AppConfig.PAGE_STUDY, "Study Manager", new StudyManagerPanel(context, this));
        navigation.register(AppConfig.PAGE_FOCUS, "Focus", new FocusPanel(context, this));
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
                context.getMusicService().dispose();
                AppConfig.set("window.maximized", String.valueOf(getExtendedState() == JFrame.MAXIMIZED_BOTH));
                if (context.getSettingsService().autoBackupOnExit()) {
                    try {
                        context.getSettingsService().backup();
                    } catch (IOException ex) {
                        System.err.println("Auto backup failed: " + ex.getMessage());
                    }
                }
            }
        });

        Timer reminderTimer = new Timer(30000, e -> checkDueReminders());
        reminderTimer.setInitialDelay(15000);
        reminderTimer.start();

        installShortcuts();
        navigate(AppConfig.getStartupPage());
        if ("true".equals(AppConfig.get("window.maximized", "false"))) {
            setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
        Localization.applyWindow(this);
    }

    public void navigate(String page) {
        navigation.show(page);
        sidebar.setActive(navigation.current());
        refreshCurrent();
    }

    public void showStudyTab(String tab) {
        navigate(AppConfig.PAGE_STUDY);
        JComponent view = navigation.view(AppConfig.PAGE_STUDY);
        if (view instanceof StudyManagerPanel) {
            ((StudyManagerPanel) view).showTab(tab);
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

    private void installShortcuts() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() != KeyEvent.KEY_PRESSED || !e.isControlDown() || e.isAltDown() || e.isMetaDown()) {
                return false;
            }
            if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() != this) {
                return false;
            }
            int key = e.getKeyCode();
            if (key == KeyEvent.VK_K) {
                QuickFindDialog.open(this, this);
                e.consume();
                return true;
            }
            if (key == KeyEvent.VK_L) {
                lock();
                e.consume();
                return true;
            }
            if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_7) {
                navigate(SHORTCUT_PAGES[key - KeyEvent.VK_1]);
                e.consume();
                return true;
            }
            return false;
        });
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
