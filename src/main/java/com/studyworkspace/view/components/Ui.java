package com.studyworkspace.view.components;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.ThemeManager;

public final class Ui {
    private Ui() {
    }

    public static RoundPanel card() {
        RoundPanel panel = new RoundPanel();
        panel.setArc(18);
        panel.setBackground(ThemeManager.cardBackground());
        panel.setBorderColor(ThemeManager.strongBorder());
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));
        return panel;
    }

    public static JPanel card(String title, JComponent content) {
        RoundPanel panel = card();
        panel.setLayout(new java.awt.BorderLayout(0, 12));
        panel.add(title(title), java.awt.BorderLayout.NORTH);
        panel.add(content, java.awt.BorderLayout.CENTER);
        return panel;
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 16f));
        return label;
    }

    public static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 26f));
        return label;
    }

    public static JLabel subtitle(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(ThemeManager.muted());
        label.setFont(label.getFont().deriveFont(13f));
        return label;
    }

    public static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(ThemeManager.muted());
        return label;
    }

    public static JButton primary(String text, Icon icon) {
        JButton button = new JButton(text, icon);
        Color base = ThemeManager.accent();
        button.setBackground(base);
        button.setForeground(Color.WHITE);
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setPreferredSize(new Dimension(Math.max(128, button.getPreferredSize().width + 28), 38));
        installHover(button, base, ThemeManager.blend(base, Color.WHITE, 0.18));
        return button;
    }

    public static JButton ghost(String text, Icon icon) {
        JButton button = new JButton(text, icon);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(8, 12, 8, 12));
        installHover(button, null, ThemeManager.hoverBackground());
        return button;
    }

    public static JButton iconButton(Icon icon, String tooltip) {
        JButton button = new JButton(icon);
        button.setToolTipText(tooltip);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(6, 6, 6, 6));
        button.setPreferredSize(new Dimension(36, 36));
        installHover(button, null, ThemeManager.hoverBackground());
        return button;
    }

    private static void installHover(JButton button, Color base, Color hover) {
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setOpaque(true);
                button.setContentAreaFilled(true);
                button.setBackground(hover);
                button.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(base);
                if (base == null) {
                    button.setOpaque(false);
                    button.setContentAreaFilled(false);
                }
                button.repaint();
            }
        });
    }

    public static JPanel emptyState(Icon icon, String title, String description) {
        JPanel panel = new JPanel(new java.awt.GridBagLayout());
        panel.setOpaque(false);
        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setOpaque(false);
        RoundPanel iconTile = new RoundPanel(new GridBagLayout());
        iconTile.setArc(18);
        iconTile.setBackground(ThemeManager.accentBackground());
        iconTile.setBorderColor(ThemeManager.strongBorder());
        iconTile.setPreferredSize(new Dimension(64, 64));
        iconTile.setMaximumSize(new Dimension(64, 64));
        JLabel iconLabel = new JLabel(icon);
        iconLabel.setForeground(ThemeManager.accent());
        iconTile.add(iconLabel);
        iconTile.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        JLabel titleLabel = title(title);
        titleLabel.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        JLabel descriptionLabel = subtitle(description);
        descriptionLabel.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        inner.add(iconTile);
        inner.add(Box.createVerticalStrut(14));
        inner.add(titleLabel);
        inner.add(Box.createVerticalStrut(6));
        inner.add(descriptionLabel);
        panel.add(inner);
        return panel;
    }

    public static JScrollPane scroll(JComponent component) {
        JScrollPane pane = new JScrollPane(component);
        pane.setBorder(null);
        pane.getViewport().setOpaque(false);
        pane.getVerticalScrollBar().setUnitIncrement(40);
        pane.getVerticalScrollBar().setBlockIncrement(360);
        pane.getHorizontalScrollBar().setUnitIncrement(40);
        pane.getHorizontalScrollBar().setBlockIncrement(360);
        return pane;
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(ThemeManager.rowHeight());
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(ThemeManager.accentBackground());
        table.setSelectionForeground(ThemeManager.accentForeground());
    }

    public static void styleTabs(JTabbedPane tabs) {
        tabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        tabs.setFocusable(false);
    }

    public static JPanel toolbar(JComponent... components) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        panel.setOpaque(false);
        for (JComponent component : components) {
            panel.add(component);
        }
        return panel;
    }

    public static JButton hoverable(JButton button, Color hover, Color base) {
        button.setOpaque(true);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setBackground(base);
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) { button.setBackground(hover); }
            @Override
            public void mouseExited(MouseEvent e) { button.setBackground(base); }
        });
        return button;
    }

    public static void installCardHover(RoundPanel card, Color base, Color hover) {
        final Color normal = base;
        final Color normalBorder = card.getBorderColor();
        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setBackground(hover);
                card.setBorderColor(ThemeManager.strongBorder());
                card.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                card.setBackground(normal);
                card.setBorderColor(normalBorder);
                card.repaint();
            }
        });
    }

    public static void paintRoundBackground(Graphics2D g, int width, int height, int arc, Color color) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        g.fillRoundRect(0, 0, width, height, arc, arc);
    }

    public static Insets noInsets() {
        return new Insets(0, 0, 0, 0);
    }
}
