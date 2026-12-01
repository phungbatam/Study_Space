package com.studyworkspace.utils;

import java.awt.Color;

public final class FormatUtils {
    private FormatUtils() {
    }

    public static Color color(String hex, Color fallback) {
        if (hex == null || hex.isEmpty()) {
            return fallback;
        }
        try {
            String value = hex.startsWith("#") ? hex.substring(1) : hex;
            if (value.length() == 3) {
                value = "" + value.charAt(0) + value.charAt(0) + value.charAt(1) + value.charAt(1) + value.charAt(2) + value.charAt(2);
            }
            if (value.length() != 6) {
                return fallback;
            }
            return new Color(Integer.parseInt(value, 16));
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public static String hex(Color color) {
        return String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
    }

    public static String initials(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "?";
        }
        String[] words = name.trim().split("\\s+");
        if (words.length == 1) {
            return words[0].substring(0, Math.min(2, words[0].length())).toUpperCase();
        }
        return ("" + words[0].charAt(0) + words[words.length - 1].charAt(0)).toUpperCase();
    }

    public static String percent(int value) {
        return Math.max(0, Math.min(100, value)) + "%";
    }

    public static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
