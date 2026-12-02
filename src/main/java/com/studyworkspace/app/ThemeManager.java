package com.studyworkspace.app;

import java.awt.Color;
import java.awt.Font;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.swing.UIManager;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.FlatLaf;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.config.ConfigurationManager;

public final class ThemeManager {
    private static final Map<String, Color> ACCENTS = new LinkedHashMap<String, Color>();

    static {
        ACCENTS.put("Indigo", new Color(0x4F5BD5));
        ACCENTS.put("Ocean", new Color(0x2563A6));
        ACCENTS.put("Emerald", new Color(0x147D63));
        ACCENTS.put("Violet", new Color(0x7C3AED));
        ACCENTS.put("Rose", new Color(0xBE185D));
        ACCENTS.put("Amber", new Color(0xA85B08));
    }

    private static Color accent = ACCENTS.get("Indigo");
    private static String accentName = "Indigo";
    private static String density = "comfortable";
    private static int fontScale = 100;
    private static String fontFamily = "";
    private static boolean systemDark;
    private static boolean systemThemeDetected;

    private ThemeManager() {
    }

    public static void apply(String theme) {
        apply(theme, AppConfig.getAccent(), "", AppConfig.getDensity(), AppConfig.getFontScale(), "");
    }

    public static void apply(ConfigurationManager configuration) {
        apply(configuration.getString("appearance.theme", "light"),
                configuration.getString("appearance.accent", "Indigo"),
                configuration.getString("appearance.accentColor", ""),
                configuration.getString("appearance.density", "Comfortable"),
                configuration.getInteger("appearance.fontScale", 100),
                configuration.getString("appearance.fontFamily", ""));
    }

    public static void apply(String theme, String requestedAccent, String customAccent, String requestedDensity,
            int requestedFontScale, String requestedFontFamily) {
        accentName = normalizeName(requestedAccent, "Indigo", ACCENTS);
        Color custom = parseColor(customAccent);
        accent = custom == null ? ACCENTS.get(accentName) : custom;
        density = normalizeName(requestedDensity, "Comfortable", densities());
        fontScale = Math.max(60, Math.min(200, requestedFontScale));
        fontFamily = requestedFontFamily == null ? "" : requestedFontFamily.trim();
        String resolvedTheme = "system".equalsIgnoreCase(theme)
                ? (systemDark ? "dark" : "light") : theme;
        try {
            if ("dark".equalsIgnoreCase(resolvedTheme)) {
                FlatLaf.setup(new FlatDarkLaf());
            } else {
                FlatLaf.setup(new FlatLightLaf());
            }
        } catch (Exception e) {
            System.err.println("Cannot apply theme: " + e.getMessage());
        }
        UIManager.put("Button.arc", 12);
        UIManager.put("Component.arc", 12);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("CheckBox.arc", 6);
        UIManager.put("RadioButton.arc", 8);
        UIManager.put("ToggleButton.arc", 10);
        UIManager.put("ScrollBar.width", Integer.valueOf(10));
        UIManager.put("ScrollBar.trackArc", Integer.valueOf(10));
        UIManager.put("ScrollBar.thumbArc", Integer.valueOf(10));
        UIManager.put("ProgressBar.arc", Integer.valueOf(8));
        UIManager.put("SplitPane.dividerSize", Integer.valueOf(10));
        UIManager.put("MenuItem.arrowWidth", Integer.valueOf(12));
        UIManager.put("Accent.color", accent);
        UIManager.put("Accent.backgroundColor", accentBackground());
        UIManager.put("Accent.foregroundColor", accentForeground());
        UIManager.put("Table.selectionBackground", accentBackground());
        UIManager.put("Table.selectionForeground", accentForeground());
        UIManager.put("List.selectionBackground", accentBackground());
        UIManager.put("List.selectionForeground", accentForeground());
        UIManager.put("Table.rowHeight", Integer.valueOf(rowHeight()));
        UIManager.put("Tree.rowHeight", Integer.valueOf(rowHeight()));
        UIManager.put("List.rowHeight", Integer.valueOf(rowHeight()));
        UIManager.put("Button.minimumHeight", Integer.valueOf(rowHeight() + 4));
        UIManager.put("ComboBox.minimumHeight", Integer.valueOf(rowHeight() + 4));
        applyFontScale();
    }

    public static boolean isDark() {
        return UIManager.getLookAndFeel() instanceof FlatDarkLaf;
    }

    public static Color sidebarBackground() {
        return isDark() ? new Color(0x20242D) : new Color(0xF6F7FB);
    }

    public static Color sidebarItemBackground() {
        return isDark() ? new Color(0x2A303B) : new Color(0xEDF0F6);
    }

    public static Color hoverBackground() {
        return isDark() ? new Color(0x353D4B) : new Color(0xE4E8F1);
    }

    public static Color surface() {
        Color color = UIManager.getColor("Panel.background");
        return color == null ? Color.WHITE : color;
    }

    public static Color elevated() {
        Color color = UIManager.getColor("ComboBox.background");
        return color == null ? surface() : color;
    }

    public static Color text() {
        Color color = UIManager.getColor("Label.foreground");
        if (color != null) {
            return color;
        }
        return isDark() ? new Color(0xE5E9F0) : new Color(0x1F2937);
    }

    public static Color textOn(Color background) {
        if (background == null) {
            return text();
        }
        double luminance = (0.299 * background.getRed()
                + 0.587 * background.getGreen()
                + 0.114 * background.getBlue()) / 255.0;
        return luminance > 0.58 ? new Color(0x1F2937) : new Color(0xF8FAFC);
    }

    public static Color muted() {
        return isDark() ? new Color(0xC3CCD9) : new Color(0x64748B);
    }

    public static Color border() {
        return isDark() ? new Color(0x343B48) : new Color(0xE2E6EE);
    }

    public static Color accent() {
        return accent == null ? ACCENTS.get("Indigo") : accent;
    }

    public static Color accentBackground() {
        return mix(accent(), isDark() ? sidebarBackground() : Color.WHITE, isDark() ? 0.78 : 0.90);
    }

    public static Color accentForeground() {
        return textOn(accentBackground());
    }

    public static Color success() {
        return isDark() ? new Color(0x74D3AA) : new Color(0x187A55);
    }

    public static Color danger() {
        return isDark() ? new Color(0xF09A92) : new Color(0xB4231B);
    }

    public static Color successBackground() {
        return isDark() ? new Color(0x234437) : new Color(0xE3F4EA);
    }

    public static Color successForeground() {
        return isDark() ? new Color(0xA7E8C4) : new Color(0x256B4B);
    }

    public static Color dangerBackground() {
        return isDark() ? new Color(0x4A2B2B) : new Color(0xFBE7E5);
    }

    public static Color dangerForeground() {
        return isDark() ? new Color(0xF3B3AD) : new Color(0x9B2C24);
    }

    public static Color warningBackground() {
        return isDark() ? new Color(0x4A3A22) : new Color(0xFBEED2);
    }

    public static Color warningForeground() {
        return isDark() ? new Color(0xF4D69A) : new Color(0x8A5A16);
    }

    public static Color infoBackground() {
        return isDark() ? new Color(0x2A3A5E) : new Color(0xE6EDFB);
    }

    public static Color infoForeground() {
        return isDark() ? new Color(0xBBD0FF) : new Color(0x2F4C9B);
    }

    public static Color neutralBackground() {
        return isDark() ? new Color(0x333A46) : new Color(0xECEFF4);
    }

    public static Color neutralForeground() {
        return isDark() ? new Color(0xD5DCE6) : new Color(0x5B6675);
    }

    public static String[] accentNames() {
        return ACCENTS.keySet().toArray(new String[0]);
    }

    public static String[] densities() {
        return new String[] { "Compact", "Comfortable", "Spacious" };
    }

    public static String accentName() {
        return accentName;
    }

    public static String densityName() {
        return capitalize(density);
    }

    public static int fontSizePercent() {
        return fontScale;
    }

    public static Color accentColor(String name) {
        Color color = ACCENTS.get(name);
        return color == null ? accent() : color;
    }

    public static int rowHeight() {
        if ("compact".equals(density)) {
            return 30;
        }
        if ("spacious".equals(density)) {
            return 42;
        }
        return 36;
    }

    public static Color cardBackground() {
        return mix(elevated(), surface(), isDark() ? 0.02 : 0.12);
    }

    public static Color listBackground() {
        return sidebarItemBackground();
    }

    public static Color strongBorder() {
        return mix(border(), accent(), 0.18);
    }

    public static Color blend(Color first, Color second, double secondWeight) {
        return mix(first, second, secondWeight);
    }

    private static void applyFontScale() {
        String[] keys = { "Button.font", "Label.font", "Table.font", "TableHeader.font", "TextField.font",
                "PasswordField.font", "TextArea.font", "Spinner.font", "List.font", "Tree.font",
                "ComboBox.font", "TabbedPane.font", "ProgressBar.font", "ToolTip.font",
                "Menu.font", "MenuItem.font", "TitledBorder.font" };
        for (String key : keys) {
            Font font = UIManager.getFont(key);
            if (font == null) {
                font = new Font(Font.DIALOG, Font.PLAIN, 13);
            }
            if (!fontFamily.isEmpty()) {
                font = new Font(fontFamily, font.getStyle(), font.getSize());
            }
            UIManager.put(key, font.deriveFont(font.getSize2D() * fontScale / 100f));
        }
    }

    public static void registerAccent(String name, Color color) {
        if (name == null || name.trim().isEmpty() || color == null) {
            return;
        }
        ACCENTS.put(name.trim(), color);
    }

    public static void detectSystemTheme() {
        if (systemThemeDetected) {
            return;
        }
        systemThemeDetected = true;
        String property = System.getProperty("studyspace.systemDark");
        if (property != null && !property.trim().isEmpty()) {
            systemDark = Boolean.parseBoolean(property.trim());
            return;
        }
        String environment = System.getenv("STUDYSPACE_SYSTEM_DARK");
        if (environment != null && !environment.trim().isEmpty()) {
            systemDark = Boolean.parseBoolean(environment.trim());
            return;
        }
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            systemDark = windowsDarkMode();
        } else if (os.contains("mac")) {
            systemDark = macDarkMode();
        }
    }

    public static boolean systemDarkMode() {
        return systemDark;
    }

    private static boolean windowsDarkMode() {
        Process process = null;
        try {
            process = new ProcessBuilder("reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme").redirectErrorStream(true).start();
            boolean dark = false;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.contains("AppsUseLightTheme")) {
                        dark = trimmed.endsWith("0x0") || trimmed.endsWith(" 0");
                    }
                }
            }
            process.waitFor(2, TimeUnit.SECONDS);
            return dark;
        } catch (Exception e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static boolean macDarkMode() {
        Process process = null;
        try {
            process = new ProcessBuilder("defaults", "read", "-g", "AppleInterfaceStyle")
                    .redirectErrorStream(true).start();
            boolean dark = false;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                dark = line != null && line.trim().equalsIgnoreCase("Dark");
            }
            process.waitFor(2, TimeUnit.SECONDS);
            return dark;
        } catch (Exception e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static Color parseColor(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (!text.matches("#[0-9A-Fa-f]{6}")) {
            return null;
        }
        try {
            return new Color(Integer.parseInt(text.substring(1), 16));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String normalizeName(String value, String fallback, Map<String, Color> options) {
        if (value == null) {
            return fallback;
        }
        for (String option : options.keySet()) {
            if (option.equalsIgnoreCase(value.trim())) {
                return option;
            }
        }
        return fallback;
    }

    private static String normalizeName(String value, String fallback, String[] options) {
        if (value == null) {
            return fallback;
        }
        for (String option : options) {
            if (option.equalsIgnoreCase(value.trim())) {
                return option.toLowerCase();
            }
        }
        return fallback.toLowerCase();
    }

    private static String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "Comfortable";
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static Color mix(Color first, Color second, double secondWeight) {
        if (first == null) {
            first = accent();
        }
        if (second == null) {
            second = Color.WHITE;
        }
        double weight = Math.max(0.0, Math.min(1.0, secondWeight));
        int red = (int) Math.round(first.getRed() * (1 - weight) + second.getRed() * weight);
        int green = (int) Math.round(first.getGreen() * (1 - weight) + second.getGreen() * weight);
        int blue = (int) Math.round(first.getBlue() * (1 - weight) + second.getBlue() * weight);
        return new Color(red, green, blue);
    }
}
