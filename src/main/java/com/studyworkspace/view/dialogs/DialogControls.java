package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerDateModel;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.Folder;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.model.Priority;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.StorageMode;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;

final class DialogControls {
    private DialogControls() {
    }

    static final class Item {
        final Integer id;
        final String label;

        Item(Integer id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override public String toString() { return label; }
    }

    static final class ColorOption {
        final String hex;
        final String name;

        ColorOption(String hex, String name) {
            this.hex = hex;
            this.name = name;
        }

        @Override public String toString() { return name; }
    }

    private static final String[][] PRESETS = {
            {"#6366F1", "Indigo"}, {"#3B82F6", "Blue"}, {"#06B6D4", "Cyan"},
            {"#10B981", "Green"}, {"#F59E0B", "Amber"}, {"#EF4444", "Red"},
            {"#EC4899", "Pink"}, {"#8B5CF6", "Violet"}
    };

    static JSpinner dateSpinner(LocalDate value) {
        // SpinnerDateModel stores java.util.Date; convert at the ZoneId boundary.
        JSpinner spinner = new JSpinner(new SpinnerDateModel(toDate(value), null, null, Calendar.DAY_OF_MONTH));
        spinner.setEditor(new JSpinner.DateEditor(spinner, AppConfig.getDateFormat()));
        return spinner;
    }

    static LocalDate dateValue(JSpinner spinner) {
        return fromDate((Date) spinner.getValue());
    }

    static void setDate(JSpinner spinner, LocalDate value) {
        spinner.setValue(toDate(value));
    }

    static JSpinner timeSpinner(LocalTime value) {
        LocalTime time = value == null ? LocalTime.of(8, 0) : value;
        Date initial = Date.from(LocalDate.now().atTime(time).atZone(ZoneId.systemDefault()).toInstant());
        JSpinner spinner = new JSpinner(new SpinnerDateModel(initial, null, null, Calendar.MINUTE));
        spinner.setEditor(new JSpinner.DateEditor(spinner, "HH:mm"));
        return spinner;
    }

    static LocalTime timeValue(JSpinner spinner) {
        return LocalDateTime.ofInstant(((Date) spinner.getValue()).toInstant(), ZoneId.systemDefault()).toLocalTime();
    }

    static void setTime(JSpinner spinner, LocalTime value) {
        LocalTime time = value == null ? LocalTime.of(8, 0) : value;
        spinner.setValue(Date.from(LocalDate.now().atTime(time).atZone(ZoneId.systemDefault()).toInstant()));
    }

    static LocalDateTime dateTimeValue(JSpinner date, JSpinner time) {
        return dateValue(date).atTime(timeValue(time));
    }

    static void setDateTime(JSpinner date, JSpinner time, LocalDateTime value) {
        LocalDateTime dateTime = value == null ? LocalDate.now().atTime(8, 0) : value;
        setDate(date, dateTime.toLocalDate());
        setTime(time, dateTime.toLocalTime());
    }

    private static Date toDate(LocalDate value) {
        LocalDate safe = value == null ? LocalDate.now() : value;
        return Date.from(safe.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static LocalDate fromDate(Date value) {
        return value.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    static JPanel row(JComponent... components) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        panel.setOpaque(false);
        for (JComponent component : components) {
            panel.add(component);
        }
        return panel;
    }

    static JTextArea area(String text, int rows) {
        JTextArea component = new JTextArea(text == null ? "" : text, rows, 0);
        component.setLineWrap(true);
        component.setWrapStyleWord(true);
        component.setBorder(new EmptyBorder(4, 6, 4, 6));
        return component;
    }

    static JComboBox<Item> subjectCombo(List<Subject> subjects, Integer selectedId) {
        JComboBox<Item> combo = new JComboBox<Item>();
        combo.addItem(new Item(null, "None"));
        if (subjects != null) {
            for (Subject subject : subjects) {
                combo.addItem(new Item(subject.getId(), subject.getName()));
            }
        }
        selectId(combo, selectedId);
        return combo;
    }

    static JComboBox<Item> folderCombo(List<Folder> folders, Integer selectedId, String rootLabel) {
        JComboBox<Item> combo = new JComboBox<Item>();
        combo.addItem(new Item(null, rootLabel == null ? "Unfiled (root)" : rootLabel));
        if (folders != null) {
            for (Folder folder : folders) {
                combo.addItem(new Item(folder.getId(), folder.getName()));
            }
        }
        selectId(combo, selectedId);
        return combo;
    }

    static Integer selectedId(JComboBox<Item> combo) {
        Item item = combo.getItemAt(combo.getSelectedIndex());
        return item == null ? null : item.id;
    }

    static void selectId(JComboBox<Item> combo, Integer id) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (id == null ? combo.getItemAt(i).id == null : id.equals(combo.getItemAt(i).id)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
        if (combo.getItemCount() > 0) {
            combo.setSelectedIndex(0);
        }
    }

    static JComboBox<ColorOption> colorCombo(String hex) {
        JComboBox<ColorOption> combo = new JComboBox<ColorOption>();
        for (String[] preset : PRESETS) {
            combo.addItem(new ColorOption(preset[0], preset[1]));
        }
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean isSelected, boolean cellHasFocus) {
                Component component = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (component instanceof JLabel) {
                    JLabel label = (JLabel) component;
                    label.setText(value == null ? "" : value.toString());
                    label.setIcon(value instanceof ColorOption ? swatchIcon(((ColorOption) value).hex) : null);
                }
                return component;
            }
        });
        selectColor(combo, hex);
        return combo;
    }

    static String colorValue(JComboBox<ColorOption> combo) {
        ColorOption option = combo.getItemAt(combo.getSelectedIndex());
        return option == null ? "#6366F1" : option.hex;
    }

    static void selectColor(JComboBox<ColorOption> combo, String hex) {
        if (hex == null || hex.trim().isEmpty()) {
            return;
        }
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (hex.equalsIgnoreCase(combo.getItemAt(i).hex)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
        combo.addItem(new ColorOption(hex, "Custom " + hex));
        combo.setSelectedIndex(combo.getItemCount() - 1);
    }

    static Icon swatchIcon(String hex) {
        final Color color = FormatUtils.color(hex, ThemeManager.accent());
        return new Icon() {
            @Override public int getIconWidth() { return 16; }
            @Override public int getIconHeight() { return 16; }
            @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(color);
                g.fillRoundRect(x + 1, y + 1, 14, 14, 5, 5);
                g.setColor(ThemeManager.border());
                g.drawRoundRect(x + 1, y + 1, 14, 14, 5, 5);
                g.dispose();
            }
        };
    }

    static JLabel swatchLabel(String hex, String text) {
        JLabel label = new JLabel(text);
        label.setIcon(swatchIcon(hex));
        return label;
    }

    static <E extends Enum<E>> JComboBox<E> enumCombo(Class<E> type, E selected) {
        JComboBox<E> combo = new JComboBox<E>(type.getEnumConstants());
        if (selected != null) {
            combo.setSelectedItem(selected);
        }
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean isSelected, boolean cellHasFocus) {
                Component component = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (component instanceof JLabel) {
                    ((JLabel) component).setText(value instanceof Enum ? label((Enum<?>) value) : "");
                }
                return component;
            }
        });
        return combo;
    }

    static String label(Enum<?> value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Priority) {
            return ((Priority) value).displayName();
        }
        if (value instanceof ScheduleStatus) {
            return ((ScheduleStatus) value).displayName();
        }
        if (value instanceof TaskStatus) {
            return ((TaskStatus) value).displayName();
        }
        if (value instanceof GoalStatus) {
            return ((GoalStatus) value).displayName();
        }
        if (value instanceof RecurrenceType) {
            return ((RecurrenceType) value).displayName();
        }
        if (value instanceof StorageMode) {
            return ((StorageMode) value).displayName();
        }
        String name = value.name().replace('_', ' ');
        return name.substring(0, 1).toUpperCase() + name.substring(1).toLowerCase();
    }

    static String recurrenceSummary(Schedule schedule) {
        if (schedule == null) {
            return "";
        }
        StringBuilder text = new StringBuilder(label(schedule.getRecurrence()));
        if (schedule.getRecurrence() != RecurrenceType.NONE) {
            text.append(" (every ").append(schedule.getInterval()).append(" ");
            text.append(schedule.getRecurrence() == RecurrenceType.MONTHLY ? "month(s)"
                    : schedule.getRecurrence() == RecurrenceType.WEEKLY || schedule.getRecurrence() == RecurrenceType.CUSTOM
                    ? "week(s)" : "day(s)");
            text.append(")");
        }
        if (schedule.getRecurrence() == RecurrenceType.CUSTOM) {
            StringBuilder days = new StringBuilder();
            String[] parts = schedule.getCustomDays() == null ? new String[0] : schedule.getCustomDays().split(",");
            for (String part : parts) {
                try {
                    int day = Integer.parseInt(part.trim());
                    if (day >= 1 && day <= 7) {
                        if (days.length() > 0) {
                            days.append(", ");
                        }
                        days.append(DayOfWeek.of(day).name().substring(0, 3));
                    }
                } catch (NumberFormatException ignored) {
                    days.append("");
                }
            }
            if (days.length() > 0) {
                text.append(" on ").append(days);
            }
        }
        if (schedule.getRecurrenceEnd() != null) {
            text.append(" until ").append(DateUtils.format(schedule.getRecurrenceEnd(), AppConfig.getDateFormat()));
        }
        return text.toString();
    }

    static String humanSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return String.format("%.1f KB", bytes / 1024.0);
        }
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }

    static Set<Integer> descendantIds(Folder source, List<Folder> folders) {
        Set<Integer> excluded = new LinkedHashSet<Integer>();
        if (source == null) {
            return excluded;
        }
        excluded.add(source.getId());
        boolean changed;
        do {
            changed = false;
            if (folders != null) {
                for (Folder folder : folders) {
                    Integer parent = folder.getParentId();
                    if (parent != null && excluded.contains(parent) && !excluded.contains(folder.getId())) {
                        excluded.add(folder.getId());
                        changed = true;
                    }
                }
            }
        } while (changed);
        return excluded;
    }

    static List<Folder> excluding(List<Folder> folders, Set<Integer> excluded) {
        List<Folder> result = new ArrayList<Folder>();
        if (folders == null) {
            return result;
        }
        for (Folder folder : folders) {
            if (!excluded.contains(folder.getId())) {
                result.add(folder);
            }
        }
        return result;
    }

    static JPanel labelled(String text, JComponent component) {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        panel.setOpaque(false);
        JLabel label = new JLabel(text);
        label.setForeground(ThemeManager.muted());
        label.setPreferredSize(new Dimension(110, label.getPreferredSize().height));
        panel.add(label, BorderLayout.WEST);
        panel.add(component, BorderLayout.CENTER);
        return panel;
    }

    static JTextArea readOnly(String text, int rows) {
        JTextArea component = area(text, rows);
        component.setEditable(false);
        component.setBackground(ThemeManager.elevated());
        component.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        return component;
    }
}
