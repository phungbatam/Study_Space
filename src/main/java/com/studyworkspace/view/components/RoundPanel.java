package com.studyworkspace.view.components;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

import javax.swing.JPanel;

import com.studyworkspace.app.ThemeManager;

public class RoundPanel extends JPanel {
    private int arc = 16;
    private int strokeWidth = 1;
    private Color borderColor;

    public RoundPanel() {
        setOpaque(false);
    }

    public RoundPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    public int getArc() { return arc; }
    public void setArc(int arc) { this.arc = arc; repaint(); }
    public int getStrokeWidth() { return strokeWidth; }
    public void setStrokeWidth(int strokeWidth) { this.strokeWidth = strokeWidth; repaint(); }
    public Color getBorderColor() { return borderColor; }
    public void setBorderColor(Color borderColor) { this.borderColor = borderColor; repaint(); }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            g.dispose();
            return;
        }
        Color background = getBackground();
        if (background != null) {
            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(0, 0, w, h, arc, arc);
            Color top = ThemeManager.blend(background, Color.WHITE, ThemeManager.isDark() ? 0.05 : 0.42);
            Color bottom = ThemeManager.blend(background, ThemeManager.surface(),
                    ThemeManager.isDark() ? 0.06 : 0.16);
            g.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
            g.fill(shape);
            g.setColor(new Color(255, 255, 255, ThemeManager.isDark() ? 16 : 120));
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, arc, arc));
        }
        if (borderColor != null && strokeWidth > 0) {
            g.setColor(borderColor);
            g.setStroke(new BasicStroke(strokeWidth));
            g.draw(new RoundRectangle2D.Float(strokeWidth / 2f, strokeWidth / 2f,
                    w - strokeWidth, h - strokeWidth, arc, arc));
        }
        g.dispose();
    }
}
