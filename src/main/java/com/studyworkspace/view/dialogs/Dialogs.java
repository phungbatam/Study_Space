package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.time.LocalDate;
import java.util.function.Consumer;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import com.studyworkspace.app.ThemeManager;

public final class Dialogs {
    private Dialogs() {
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(window(parent), message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(window(parent), message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(window(parent), message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static LocalDate pickDate(Component parent, String title, LocalDate initial) {
        JSpinner spinner = DialogControls.dateSpinner(initial == null ? LocalDate.now() : initial);
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        panel.add(new JLabel("Plan date"));
        panel.add(spinner);
        int option = JOptionPane.showConfirmDialog(window(parent), panel, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        return option == JOptionPane.OK_OPTION ? DialogControls.dateValue(spinner) : null;
    }

    public static <T> void runWithProgress(Component parent, String message, SwingWorker<T, Void> worker,
                                           Consumer<T> onDone) {
        Window owner = window(parent);
        JDialog progress = new JDialog(owner, "Please wait", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanelHolder holder = new JPanelHolder(message);
        progress.setContentPane(holder.panel);
        progress.setSize(360, 130);
        progress.setLocationRelativeTo(owner);
        progress.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        worker.addPropertyChangeListener(event -> {
            if (!"state".equals(event.getPropertyName()) || worker.getState() != SwingWorker.StateValue.DONE) {
                return;
            }
            progress.dispose();
            try {
                T result = worker.get();
                if (onDone != null) {
                    onDone.accept(result);
                }
            } catch (Exception e) {
                error(parent, e.getMessage() == null ? "Operation failed." : e.getMessage());
            }
        });
        worker.execute();
        progress.setVisible(true);
    }

    private static Window window(Component parent) {
        if (parent == null) {
            return null;
        }
        Window window = SwingUtilities.getWindowAncestor(parent);
        return window == null ? null : window;
    }

    private static final class JPanelHolder {
        final javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.BorderLayout());

        JPanelHolder(String message) {
            panel.setBackground(ThemeManager.surface());
            JLabel label = new JLabel(message);
            label.setHorizontalAlignment(JLabel.CENTER);
            label.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 16, 8, 16));
            panel.add(label, java.awt.BorderLayout.CENTER);
            javax.swing.JProgressBar bar = new javax.swing.JProgressBar();
            bar.setIndeterminate(true);
            panel.add(bar, java.awt.BorderLayout.SOUTH);
        }
    }
}
