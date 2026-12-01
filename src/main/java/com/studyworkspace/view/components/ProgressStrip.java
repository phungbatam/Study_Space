package com.studyworkspace.view.components;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JComponent;

import com.studyworkspace.app.ThemeManager;

public class ProgressStrip extends JComponent {
    private int value;
    private boolean success;

    public ProgressStrip() {
        setOpaque(false);
        setPreferredSize(new Dimension(160, 8));
        setMinimumSize(new Dimension(60, 8));
        setMaximumSize(new Dimension(320, 8));
    }

    public void setValue(int value) {
        this.value = Math.max(0, Math.min(100, value));
        setToolTipText(this.value + "%");
        repaint();
    }

    public void setSuccess(boolean success) {
        this.success = success;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            int arc = h;
            g.setColor(ThemeManager.listBackground());
            g.fillRoundRect(0, 0, w, h, arc, arc);
            if (value <= 0) {
                return;
            }
            int filled = Math.max(h, w * value / 100);
            Color from = success ? ThemeManager.success() : ThemeManager.accent();
            Color to = ThemeManager.blend(from, Color.WHITE, ThemeManager.isDark() ? 0.24 : 0.38);
            g.setPaint(new GradientPaint(0, 0, from, filled, 0, to));
            g.fillRoundRect(0, 0, filled, h, arc, arc);
        } finally {
            g.dispose();
        }
    }
}
