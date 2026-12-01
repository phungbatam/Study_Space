package com.studyworkspace.view.components;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.Icon;
import javax.swing.JButton;

import com.studyworkspace.app.ThemeManager;

public class NavButton extends JButton {
    private boolean active;
    private boolean hover;
    private Color base;

    public NavButton(String text, Icon icon) {
        super(text, icon);
        setBase(ThemeManager.sidebarItemBackground());
        setHorizontalAlignment(JButton.LEFT);
        setIconTextGap(14);
        setFont(getFont().deriveFont(java.awt.Font.BOLD, 14f));
        setForeground(ThemeManager.muted());
        setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 16, 10, 12));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setPreferredSize(new Dimension(0, 46));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
        });
    }

    public void setActive(boolean active) {
        this.active = active;
        Color activeText = ThemeManager.isDark()
                ? ThemeManager.blend(ThemeManager.accent(), Color.WHITE, 0.32)
                : ThemeManager.accent();
        setForeground(active ? activeText : ThemeManager.muted());
        repaint();
    }

    public boolean isActive() { return active; }

    public void setBase(Color base) {
        this.base = base == null ? ThemeManager.sidebarItemBackground() : base;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color color;
        if (active) {
            color = ThemeManager.blend(ThemeManager.sidebarBackground(), ThemeManager.accent(),
                    ThemeManager.isDark() ? 0.30 : 0.16);
        } else {
            color = hover ? ThemeManager.hoverBackground() : base;
        }
        g.setColor(color);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
        if (active) {
            g.setColor(ThemeManager.accent());
            g.fillRoundRect(0, 8, 4, getHeight() - 16, 2, 2);
        }
        g.dispose();
        super.paintComponent(graphics);
    }
}
