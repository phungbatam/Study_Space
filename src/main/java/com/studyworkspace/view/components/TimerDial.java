package com.studyworkspace.view.components;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;

import javax.swing.JComponent;

import com.studyworkspace.app.ThemeManager;

public class TimerDial extends JComponent {
    private String time = "25:00";
    private String caption = "FOCUS";
    private int progress;
    private boolean running;
    private boolean breakMode;

    public TimerDial() {
        setOpaque(false);
        setPreferredSize(new Dimension(226, 226));
        setMinimumSize(new Dimension(180, 180));
    }

    public void setTime(String value) {
        time = value == null ? "" : value;
        repaint();
    }

    public void setCaption(String value) {
        caption = value == null ? "" : value.toUpperCase();
        repaint();
    }

    public void setProgress(int value) {
        progress = Math.max(0, Math.min(100, value));
        repaint();
    }

    public void setRunning(boolean value) {
        running = value;
        repaint();
    }

    public void setBreakMode(boolean value) {
        breakMode = value;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int size = Math.min(getWidth(), getHeight()) - 16;
            if (size <= 0) {
                return;
            }
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;
            float stroke = Math.max(8f, size / 22f);

            if (running) {
                g.setColor(new Color(255, 255, 255, ThemeManager.isDark() ? 12 : 42));
                g.setStroke(new BasicStroke(stroke + 8f));
                g.draw(new Ellipse2D.Double(x + 1, y + 1, size - 2, size - 2));
            }

            g.setColor(ThemeManager.listBackground());
            g.setStroke(new BasicStroke(stroke));
            g.draw(new Arc2D.Double(x, y, size, size, -90, -360, Arc2D.OPEN));

            Color from = breakMode ? ThemeManager.success() : ThemeManager.accent();
            Color to = ThemeManager.blend(from, Color.WHITE, ThemeManager.isDark() ? 0.22 : 0.38);
            g.setPaint(new GradientPaint(x, y, from, x + size, y + size, to));
            g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Arc2D.Double(x, y, size, size, -90,
                    -360f * progress / 100f, Arc2D.OPEN));

            int inset = (int) stroke + 6;
            g.setColor(ThemeManager.cardBackground());
            g.fill(new Ellipse2D.Double(x + inset, y + inset,
                    size - inset * 2, size - inset * 2));
            g.setColor(ThemeManager.strongBorder());
            g.setStroke(new BasicStroke(1f));
            g.draw(new Ellipse2D.Double(x + inset, y + inset,
                    size - inset * 2, size - inset * 2));

            Font timeFont = getFont().deriveFont(Font.BOLD, Math.max(28f, size / 5.6f));
            g.setFont(timeFont);
            FontMetrics metrics = g.getFontMetrics();
            g.setColor(ThemeManager.text());
            g.drawString(time, (getWidth() - metrics.stringWidth(time)) / 2,
                    getHeight() / 2 + metrics.getAscent() / 2 - 4);

            Font captionFont = getFont().deriveFont(Font.BOLD, 10f);
            g.setFont(captionFont);
            metrics = g.getFontMetrics();
            g.setColor(ThemeManager.muted());
            g.drawString(caption, (getWidth() - metrics.stringWidth(caption)) / 2,
                    getHeight() / 2 + metrics.getAscent() + 18);
        } finally {
            g.dispose();
        }
    }
}
