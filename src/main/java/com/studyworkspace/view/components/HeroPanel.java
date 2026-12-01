package com.studyworkspace.view.components;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.ThemeManager;

public class HeroPanel extends JPanel {
    private static final int ARC = 20;

    public HeroPanel() {
        setOpaque(false);
        setBorder(new EmptyBorder(24, 26, 24, 26));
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
            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(0, 0, w, h, ARC, ARC);
            Color base = ThemeManager.cardBackground();
            Color tinted = ThemeManager.blend(base, ThemeManager.accentBackground(), 0.72);
            g.setPaint(new GradientPaint(0, 0, tinted, w, h, base));
            g.fill(shape);

            java.awt.Shape oldClip = g.getClip();
            g.clip(shape);
            Color orb = ThemeManager.blend(ThemeManager.accent(), Color.WHITE, 0.32);
            g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.16f));
            g.setColor(orb);
            g.fillOval(w - 150, -56, 210, 210);
            g.setColor(ThemeManager.blend(ThemeManager.accent(), ThemeManager.surface(), 0.42));
            g.fillOval(w - 64, h - 118, 132, 132);
            g.setComposite(java.awt.AlphaComposite.SrcOver);
            g.setClip(oldClip);

            g.setColor(ThemeManager.strongBorder());
            g.setStroke(new java.awt.BasicStroke(1f));
            g.draw(shape);
        } finally {
            g.dispose();
        }
    }
}
