package com.studyworkspace.view.components;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JComponent;

public class SegmentedControl extends JComponent {
    private final String[] items;
    private int selected;
    private int hoverIndex = -1;
    private final java.util.List<java.awt.Rectangle> bounds = new java.util.ArrayList<java.awt.Rectangle>();
    private java.util.function.IntConsumer listener;

    public SegmentedControl(String[] items, int selected) {
        this.items = items;
        this.selected = selected;
        setPreferredSize(new Dimension(300, 38));
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                for (int i = 0; i < bounds.size(); i++) {
                    if (bounds.get(i).contains(e.getPoint()) && i != SegmentedControl.this.selected) {
                        SegmentedControl.this.selected = i;
                        repaint();
                        if (listener != null) {
                            listener.accept(i);
                        }
                    }
                }
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                hoverIndex = -1;
                repaint();
            }
        });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent e) {
                int next = -1;
                for (int i = 0; i < bounds.size(); i++) {
                    if (bounds.get(i).contains(e.getPoint())) {
                        next = i;
                        break;
                    }
                }
                if (next != hoverIndex) {
                    hoverIndex = next;
                    repaint();
                }
            }
        });
    }

    public void setSelected(int index) {
        selected = index;
        repaint();
    }

    public int getSelected() { return selected; }

    public void onSelectionChanged(java.util.function.IntConsumer listener) {
        this.listener = listener;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(com.studyworkspace.app.ThemeManager.cardBackground());
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
        g.setColor(com.studyworkspace.app.ThemeManager.strongBorder());
        g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        bounds.clear();
        int cellWidth = getWidth() / items.length;
        for (int i = 0; i < items.length; i++) {
            java.awt.Rectangle cell = new java.awt.Rectangle(i * cellWidth, 0, cellWidth, getHeight());
            bounds.add(cell);
            if (i == selected) {
                g.setColor(com.studyworkspace.app.ThemeManager.accent());
                g.fillRoundRect(cell.x + 3, 3, cell.width - 6, getHeight() - 6, 9, 9);
            } else if (i == hoverIndex) {
                g.setColor(com.studyworkspace.app.ThemeManager.hoverBackground());
                g.fillRoundRect(cell.x + 3, 3, cell.width - 6, getHeight() - 6, 9, 9);
            }
            g.setColor(i == selected
                    ? com.studyworkspace.app.ThemeManager.textOn(com.studyworkspace.app.ThemeManager.accent())
                    : com.studyworkspace.app.ThemeManager.muted());
            java.awt.FontMetrics metrics = g.getFontMetrics();
            int x = cell.x + (cell.width - metrics.stringWidth(items[i])) / 2;
            int y = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
            g.drawString(items[i], x, y);
        }
        g.dispose();
    }
}
