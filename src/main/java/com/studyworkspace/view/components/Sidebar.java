package com.studyworkspace.view.components;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.view.MainFrame;

public class Sidebar extends JPanel {
    private final java.util.Map<String, NavButton> buttons = new java.util.HashMap<String, NavButton>();
    private final MainFrame frame;
    private final JLabel logo = new JLabel();
    private final JButton themeToggle = Ui.ghost("Dark mode", null);

    public Sidebar(AppContext context, MainFrame frame) {
        this.frame = frame;
        setPreferredSize(new Dimension(232, 0));
        setLayout(new BorderLayout());

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 22));
        header.setOpaque(false);
        JLabel name = Ui.title(AppConfig.APP_NAME);
        header.add(logo);
        header.add(name);
        add(header, BorderLayout.NORTH);

        JPanel menu = new JPanel(new GridBagLayout());
        menu.setOpaque(false);
        menu.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 14, 12, 14));
        addNavButton(menu, AppConfig.PAGE_HOME, "Home", "home", 0);
        addNavButton(menu, AppConfig.PAGE_CALENDAR, "Calendar", "calendar", 1);
        addNavButton(menu, AppConfig.PAGE_STUDY, "Study Manager", "study", 2);
        addNavButton(menu, AppConfig.PAGE_FOCUS, "Focus", "clock", 3);
        addNavButton(menu, AppConfig.PAGE_INSIGHTS, "Insights", "grid", 4);
        addNavButton(menu, AppConfig.PAGE_MUSIC, "Music", "music", 5);
        addNavButton(menu, AppConfig.PAGE_SETTINGS, "Settings", "settings", 6);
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
            context.getSettingsService().set("appearance.theme", next);
            ThemeManager.apply(next);
            javax.swing.SwingUtilities.updateComponentTreeUI(frame);
            frame.revalidate();
            frame.repaint();
        });
        footer.add(themeToggle, constraints);
        JLabel version = Ui.subtitle("Version " + VersionInfo.version());
        constraints.gridy = 1;
        constraints.insets = new Insets(10, 0, 0, 0);
        footer.add(version, constraints);
        add(footer, BorderLayout.SOUTH);

        refreshTheme();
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

    private void addNavButton(JPanel menu, String id, String label, String icon, int row) {
        NavButton button = new NavButton(label, Icons.get(icon, 18));
        button.addActionListener(e -> frame.navigate(id));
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
        for (java.util.Map.Entry<String, NavButton> entry : buttons.entrySet()) {
            entry.getValue().setActive(entry.getKey().equals(id));
        }
    }
}
