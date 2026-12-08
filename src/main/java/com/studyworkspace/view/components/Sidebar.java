package com.studyworkspace.view.components;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.config.ConfigurationManager;
import com.studyworkspace.config.plugin.WorkspaceRegistry;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.view.MainFrame;

public class Sidebar extends JPanel {
    private final Map<String, NavButton> buttons = new LinkedHashMap<String, NavButton>();
    private final Map<String, NavItem> navItems = new LinkedHashMap<String, NavItem>();
    private final AppContext context;
    private final MainFrame frame;
    private final JLabel logo = new JLabel();
    private final JPanel menu = new JPanel(new GridBagLayout());
    private final JButton themeToggle = Ui.ghost("Dark mode", null);

    public Sidebar(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setPreferredSize(new Dimension(232, 0));
        setLayout(new BorderLayout());

        navItems.put(AppConfig.PAGE_HOME, new NavItem("Home", "home"));
        navItems.put(AppConfig.PAGE_CALENDAR, new NavItem("Calendar", "calendar"));
        navItems.put(AppConfig.PAGE_TIMETABLE, new NavItem("Timetable", "grid"));
        navItems.put(AppConfig.PAGE_STUDY, new NavItem("Study Manager", "study"));
        navItems.put(AppConfig.PAGE_FOCUS, new NavItem("Focus", "clock"));
        navItems.put(AppConfig.PAGE_SESSIONS, new NavItem("Sessions", "file"));
        navItems.put(AppConfig.PAGE_INSIGHTS, new NavItem("Insights", "grid"));
        navItems.put(AppConfig.PAGE_NOTES, new NavItem("Notes", "file"));
        navItems.put(AppConfig.PAGE_HABITS, new NavItem("Habits", "check"));
        navItems.put(AppConfig.PAGE_MUSIC, new NavItem("Music", "music"));
        navItems.put(AppConfig.PAGE_SETTINGS, new NavItem("Settings", "settings"));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 22));
        header.setOpaque(false);
        JLabel name = Ui.title(AppConfig.APP_NAME);
        header.add(logo);
        header.add(name);
        add(header, BorderLayout.NORTH);

        menu.setOpaque(false);
        menu.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 14, 12, 14));
        add(menu, BorderLayout.CENTER);

        JPanel footer = new JPanel(new GridBagLayout());
        footer.setOpaque(false);
        footer.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 18, 18, 18));
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        themeToggle.addActionListener(e -> {
            String next = ThemeManager.isDark() ? "light" : "dark";
            context.getConfigurationManager().set("appearance.theme", next);
        });
        footer.add(themeToggle, constraints);
        JLabel version = Ui.subtitle("Version " + VersionInfo.version());
        constraints.gridy = 1;
        constraints.insets = new Insets(10, 0, 0, 0);
        footer.add(version, constraints);
        add(footer, BorderLayout.SOUTH);

        applyConfiguration(context.getConfigurationManager());
        refreshTheme();
    }

    public void applyConfiguration(ConfigurationManager configuration) {
        if (configuration == null) {
            return;
        }
        int width = configuration.getInteger("appearance.sidebarWidth", 232);
        setPreferredSize(new Dimension(width, 0));
        menu.removeAll();
        buttons.clear();

        Map<String, NavItem> available = new LinkedHashMap<String, NavItem>(navItems);
        for (WorkspaceRegistry.WorkspaceItem item : context.getPluginManager().workspaceItems()) {
            if (!available.containsKey(item.id())) {
                available.put(item.id(), new NavItem(item.label(), item.icon(), item.action()));
            }
        }

        Set<String> hidden = new LinkedHashSet<String>(configuration.getList("workspace.navHidden"));
        List<String> order = configuration.getList("workspace.navOrder");
        List<String> effective = new ArrayList<String>();
        Set<String> added = new LinkedHashSet<String>();
        for (String id : order) {
            if (available.containsKey(id) && !hidden.contains(id) && added.add(id)) {
                effective.add(id);
            }
        }
        for (String id : available.keySet()) {
            if (!hidden.contains(id) && added.add(id)) {
                effective.add(id);
            }
        }
        int row = 0;
        for (String id : effective) {
            addNavButton(id, available.get(id), row++);
        }
        revalidate();
        repaint();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        refreshTheme();
    }

    private void refreshTheme() {
        setBackground(ThemeManager.sidebarBackground());
        if (logo == null || themeToggle == null || buttons == null) {
            return;
        }
        logo.setIcon(Icons.get("study", 26, ThemeManager.accent()));
        themeToggle.setText(ThemeManager.isDark() ? "Light mode" : "Dark mode");
        themeToggle.setIcon(Icons.get(ThemeManager.isDark() ? "sun" : "moon", 16, ThemeManager.muted()));
        Color base = ThemeManager.sidebarItemBackground();
        for (NavButton button : buttons.values()) {
            button.setBase(base);
        }
        revalidate();
        repaint();
    }

    private void addNavButton(String id, NavItem item, int row) {
        NavButton button = new NavButton(item.label, Icons.get(item.icon, 18));
        button.addActionListener(e -> {
            if (item.action != null) {
                item.action.run();
            } else {
                frame.navigate(id);
            }
        });
        buttons.put(id, button);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(0, 0, 8, 0);
        menu.add(button, constraints);
    }

    public void setActive(String id) {
        for (Map.Entry<String, NavButton> entry : buttons.entrySet()) {
            entry.getValue().setActive(entry.getKey().equals(id));
        }
    }

    private static final class NavItem {
        private final String label;
        private final String icon;
        private final Runnable action;

        NavItem(String label, String icon) {
            this(label, icon, null);
        }

        NavItem(String label, String icon, Runnable action) {
            this.label = label;
            this.icon = icon;
            this.action = action;
        }
    }
}
