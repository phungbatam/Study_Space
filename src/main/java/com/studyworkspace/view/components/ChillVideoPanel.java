package com.studyworkspace.view.components;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.JPanel;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.i18n.Messages;

public class ChillVideoPanel extends JPanel {
    private volatile BufferedImage frame;
    private volatile String title = "";
    private volatile String channel = "";
    private volatile boolean playing;

    public ChillVideoPanel() {
        setOpaque(false);
        setPreferredSize(new java.awt.Dimension(480, 270));
    }

    public void setFrame(BufferedImage image) {
        frame = image;
        repaint();
    }

    public void clear() {
        frame = null;
        title = "";
        channel = "";
        playing = false;
        repaint();
    }

    public void setNowPlaying(String value, String source, boolean active) {
        title = value == null ? "" : value;
        channel = source == null ? "" : source;
        playing = active;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Color stageStart = ThemeManager.blend(ThemeManager.surface(), ThemeManager.accent(),
                    ThemeManager.isDark() ? 0.26 : 0.74);
            Color stageEnd = ThemeManager.blend(ThemeManager.accent(), ThemeManager.sidebarBackground(),
                    ThemeManager.isDark() ? 0.30 : 0.62);
            g2.setPaint(new GradientPaint(0, 0, stageStart, width, height, stageEnd));
            g2.fillRoundRect(0, 0, width, height, 20, 20);
            g2.setStroke(new BasicStroke(1.5f));
            g2.setColor(ThemeManager.strongBorder());
            g2.drawRoundRect(1, 1, width - 2, height - 2, 20, 20);

            int inset = 12;
            int innerWidth = width - inset * 2;
            int innerHeight = height - inset * 2;
            Shape inner = new RoundRectangle2D.Float(inset, inset, innerWidth, innerHeight, 14, 14);
            Graphics2D content = (Graphics2D) g2.create();
            try {
                content.clip(inner);
                BufferedImage current = frame;
                if (current != null) {
                    double scale = Math.max((double) innerWidth / current.getWidth(),
                            (double) innerHeight / current.getHeight());
                    int drawWidth = Math.max(1, (int) Math.round(current.getWidth() * scale));
                    int drawHeight = Math.max(1, (int) Math.round(current.getHeight() * scale));
                    int x = inset + (innerWidth - drawWidth) / 2;
                    int y = inset + (innerHeight - drawHeight) / 2;
                    content.drawImage(current, x, y, drawWidth, drawHeight, null);
                } else {
                    content.setColor(ThemeManager.blend(ThemeManager.accent(), Color.WHITE, 0.45));
                    content.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.22f));
                    content.fillOval(inset + innerWidth / 6, inset + innerHeight / 5, innerWidth / 3, innerWidth / 3);
                    content.setColor(ThemeManager.blend(ThemeManager.accent(), Color.WHITE, 0.15));
                    content.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.18f));
                    content.fillOval(inset + innerWidth / 2, inset + innerHeight / 3, innerWidth / 3, innerWidth / 3);
                    content.setComposite(AlphaComposite.SrcOver);
                }
            } finally {
                content.dispose();
            }

            String chip = playing ? Messages.tr("Chill mode") : Messages.tr("YouTube");
            Font chipFont = getFont().deriveFont(Font.BOLD, 11f);
            FontMetrics chipMetrics = g2.getFontMetrics(chipFont);
            int chipWidth = chipMetrics.stringWidth(chip) + 20;
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.94f));
            g2.setColor(ThemeManager.accent());
            g2.fillRoundRect(inset + 10, inset + 10, chipWidth, 24, 12, 12);
            g2.setComposite(AlphaComposite.SrcOver);
            g2.setFont(chipFont);
            g2.setColor(ThemeManager.textOn(ThemeManager.accent()));
            g2.drawString(chip, inset + 20, inset + 27);

            int overlayHeight = 68;
            Color overlay = ThemeManager.blend(ThemeManager.surface(), Color.BLACK, 0.82);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.84f));
            g2.setColor(overlay);
            g2.fillRoundRect(inset, height - inset - overlayHeight, innerWidth, overlayHeight, 14, 14);
            g2.setComposite(AlphaComposite.SrcOver);

            Font titleFont = getFont().deriveFont(Font.BOLD, 14f);
            Font subtitleFont = getFont().deriveFont(11f);
            String primary = title.isEmpty()
                    ? (playing ? Messages.tr("Now playing in app") : Messages.tr("Pick a result to chill with"))
                    : title;
            String secondary = playing && !channel.isEmpty() ? channel : "";
            g2.setFont(titleFont);
            g2.setColor(ThemeManager.textOn(overlay));
            g2.drawString(fitText(g2, primary, innerWidth - 28),
                    inset + 14, height - inset - overlayHeight + 24);
            if (!secondary.isEmpty()) {
                g2.setFont(subtitleFont);
                g2.setColor(ThemeManager.blend(ThemeManager.textOn(overlay), overlay, 0.28));
                g2.drawString(fitText(g2, secondary, innerWidth - 28),
                        inset + 14, height - inset - 15);
            }
        } finally {
            g2.dispose();
        }
    }

    private static String fitText(Graphics2D g2, String text, int maxWidth) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        FontMetrics metrics = g2.getFontMetrics();
        if (metrics.stringWidth(text) <= maxWidth) {
            return text;
        }
        String value = text;
        while (value.length() > 1 && metrics.stringWidth(value + "…") > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value + "…";
    }
}
