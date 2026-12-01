package com.studyworkspace.view.components;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JLabel;

public class Badge extends JLabel {
    private Color background;
    private Color foreground;

    public Badge(String text, Color background, Color foreground) {
        super(text);
        this.background = background;
        this.foreground = foreground;
        setForeground(foreground);
        setFont(getFont().deriveFont(Font.BOLD, 11f));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 10, 4, 10));
        setOpaque(false);
    }

    public Color getBadgeBackground() { return background; }
    public void setBadgeBackground(Color background) { this.background = background; repaint(); }
    public Color getBadgeForeground() { return foreground; }
    public void setBadgeForeground(Color foreground) { this.foreground = foreground; setForeground(foreground); }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        return new Dimension(size.width + 4, size.height + 2);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(background);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
        g.dispose();
        super.paintComponent(graphics);
    }
}
