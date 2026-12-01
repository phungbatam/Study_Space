package com.studyworkspace.view.components;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Icon;

import com.formdev.flatlaf.extras.FlatSVGIcon;

public final class Icons {
    private static final Map<String, Icon> cache = new HashMap<String, Icon>();
    private static final Color FALLBACK_COLOR = new Color(148, 163, 184);

    private Icons() {
    }

    public static Icon get(String name, int size) {
        return get(name, size, null);
    }

    public static Icon get(String name, int size, Color color) {
        String key = name + "@" + size + "@" + (color == null ? "auto" : Integer.toHexString(color.getRGB()));
        Icon cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        Icon icon = load(name, size, color);
        cache.put(key, icon);
        return icon;
    }

    private static Icon load(String name, int size, Color color) {
        String path = "icons/" + name + ".svg";
        if (Icons.class.getClassLoader().getResource(path) == null) {
            return fallback(size, color);
        }
        try {
            FlatSVGIcon icon = new FlatSVGIcon(path, size, size);
            if (icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0) {
                return fallback(size, color);
            }
            if (color != null) {
                icon.setColorFilter(new FlatSVGIcon.ColorFilter(current -> color));
            }
            return icon;
        } catch (RuntimeException e) {
            return fallback(size, color);
        }
    }

    private static Icon fallback(int size, Color color) {
        Color fill = color == null ? FALLBACK_COLOR : color;
        return new Icon() {
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(fill);
                    int inset = Math.max(1, size / 6);
                    g2.fillRoundRect(x + inset, y + inset, size - inset * 2, size - inset * 2,
                            Math.max(2, size / 3), Math.max(2, size / 3));
                } finally {
                    g2.dispose();
                }
            }

            @Override public int getIconWidth() {
                return size;
            }

            @Override public int getIconHeight() {
                return size;
            }
        };
    }

    public static List<Image> windowImages() {
        int[] sizes = { 16, 24, 32, 48, 64, 96, 128, 256 };
        List<Image> images = new ArrayList<Image>(sizes.length);
        for (int size : sizes) {
            images.add(windowImage(size));
        }
        return images;
    }

    private static Image windowImage(int size) {
        if (Icons.class.getClassLoader().getResource("icons/app.svg") == null) {
            return fallbackImage(size);
        }
        try {
            return new FlatSVGIcon("icons/app.svg", size, size).getImage();
        } catch (RuntimeException e) {
            return fallbackImage(size);
        }
    }

    private static Image fallbackImage(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(FALLBACK_COLOR);
            int inset = Math.max(1, size / 6);
            g2.fillRoundRect(inset, inset, size - inset * 2, size - inset * 2,
                    Math.max(2, size / 3), Math.max(2, size / 3));
        } finally {
            g2.dispose();
        }
        return image;
    }
}
