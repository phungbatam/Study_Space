package com.studyworkspace.i18n;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.WindowEvent;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.table.TableColumnModel;

public final class Localization {
    private static final String RENDERER_KEY = "studyspace.i18n.localizingRenderer";

    private Localization() {
    }

    public static void install() {
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (event instanceof WindowEvent) {
                WindowEvent windowEvent = (WindowEvent) event;
                if (windowEvent.getID() == WindowEvent.WINDOW_OPENED) {
                    applyWindow(windowEvent.getWindow());
                }
            }
        }, AWTEvent.WINDOW_EVENT_MASK);
    }

    public static void applyWindow(Window window) {
        if (window == null) {
            return;
        }
        if (window instanceof Frame) {
            Frame frame = (Frame) window;
            String title = Messages.tr(frame.getTitle());
            if (title != null && !title.equals(frame.getTitle())) {
                frame.setTitle(title);
            }
        } else if (window instanceof Dialog) {
            Dialog dialog = (Dialog) window;
            String title = Messages.tr(dialog.getTitle());
            if (title != null && !title.equals(dialog.getTitle())) {
                dialog.setTitle(title);
            }
        }
        applyTree(window);
    }

    public static void applyTree(Component component) {
        if (component == null) {
            return;
        }
        translate(component);
        if (component instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) component).getComponents()) {
                applyTree(child);
            }
        }
    }

    private static void translate(Component component) {
        if (component instanceof AbstractButton) {
            AbstractButton button = (AbstractButton) component;
            setButtonText(button, button.getText());
            setTooltip(button, button.getToolTipText());
        } else if (component instanceof JLabel) {
            JLabel label = (JLabel) component;
            String text = Messages.tr(label.getText());
            if (text != null && !text.equals(label.getText())) {
                label.setText(text);
            }
            setTooltip(label, label.getToolTipText());
        }

        if (component instanceof JTabbedPane) {
            JTabbedPane tabs = (JTabbedPane) component;
            for (int i = 0; i < tabs.getTabCount(); i++) {
                String title = Messages.tr(tabs.getTitleAt(i));
                if (!title.equals(tabs.getTitleAt(i))) {
                    tabs.setTitleAt(i, title);
                }
                setTooltip(tabs, tabs.getToolTipTextAt(i), i);
            }
        }

        if (component instanceof JTable) {
            JTable table = (JTable) component;
            TableColumnModel columns = table.getColumnModel();
            for (int i = 0; i < columns.getColumnCount(); i++) {
                Object header = columns.getColumn(i).getHeaderValue();
                if (header instanceof String) {
                    String translated = Messages.tr((String) header);
                    if (!translated.equals(header)) {
                        columns.getColumn(i).setHeaderValue(translated);
                    }
                }
            }
        }

        if (component instanceof JComboBox) {
            wrapComboRenderer((JComboBox<?>) component);
        }
    }

    private static void setButtonText(AbstractButton button, String text) {
        if (text == null) {
            return;
        }
        String translated = Messages.tr(text);
        if (!translated.equals(text)) {
            button.setText(translated);
        }
    }

    private static void setTooltip(JComponent component, String tooltip) {
        if (tooltip == null) {
            return;
        }
        String translated = Messages.tr(tooltip);
        if (!translated.equals(tooltip)) {
            component.setToolTipText(translated);
        }
    }

    private static void setTooltip(JTabbedPane tabs, String tooltip, int index) {
        if (tooltip == null) {
            return;
        }
        String translated = Messages.tr(tooltip);
        if (!translated.equals(tooltip)) {
            tabs.setToolTipTextAt(index, translated);
        }
    }

    @SuppressWarnings("unchecked")
    private static void wrapComboRenderer(JComboBox<?> combo) {
        if (Boolean.TRUE.equals(combo.getClientProperty(RENDERER_KEY))) {
            return;
        }
        ListCellRenderer<?> delegate = combo.getRenderer();
        if (delegate == null) {
            return;
        }
        combo.setRenderer(new LocalizingRenderer((ListCellRenderer<Object>) delegate));
        combo.putClientProperty(RENDERER_KEY, Boolean.TRUE);
    }

    private static final class LocalizingRenderer implements ListCellRenderer<Object> {
        private final ListCellRenderer<Object> delegate;

        private LocalizingRenderer(ListCellRenderer<Object> delegate) {
            this.delegate = delegate;
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Object> list, Object value, int index,
                boolean isSelected, boolean cellHasFocus) {
            Component component = delegate.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (component instanceof JLabel) {
                JLabel label = (JLabel) component;
                String text = Messages.tr(label.getText());
                if (text != null && !text.equals(label.getText())) {
                    label.setText(text);
                }
            }
            return component;
        }
    }
}
