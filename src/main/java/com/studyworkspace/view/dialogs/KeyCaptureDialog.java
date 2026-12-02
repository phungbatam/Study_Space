package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.command.KeybindingManager;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Ui;

public final class KeyCaptureDialog {
    private KeyCaptureDialog() {
    }

    public static String capture(Component parent, String title, String current, KeybindingManager keybindings) {
        Capture dialog = new Capture(parent, title, current, keybindings);
        dialog.setVisible(true);
        return dialog.result;
    }

    private static final class Capture extends JDialog {
        private final KeybindingManager keybindings;
        private final JTextField field = new JTextField(18);
        private final JLabel hint = Ui.subtitle("Press the shortcut you want to use.");
        private String result;

        private Capture(Component parent, String title, String current, KeybindingManager keybindings) {
            super(SwingUtilities.getWindowAncestor(parent), title, ModalityType.APPLICATION_MODAL);
            this.keybindings = keybindings;
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);

            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBackground(ThemeManager.surface());
            root.setBorder(new EmptyBorder(20, 20, 20, 20));
            setContentPane(root);
            root.add(Ui.title(title), BorderLayout.NORTH);

            JPanel body = new JPanel(new BorderLayout(0, 8));
            body.setOpaque(false);
            field.setText(current == null ? "" : current);
            field.setEditable(false);
            field.setHorizontalAlignment(JTextField.CENTER);
            field.setFont(field.getFont().deriveFont(java.awt.Font.BOLD, 16f));
            field.addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    e.consume();
                    if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                        dispose();
                        return;
                    }
                    if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                        accept();
                        return;
                    }
                    if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE || e.getKeyCode() == KeyEvent.VK_DELETE) {
                        field.setText("");
                        hint.setText("Shortcut cleared. Choose Unbind to remove it.");
                        return;
                    }
                    String chord = Capture.this.keybindings.parse(e);
                    if (!chord.isEmpty()) {
                        field.setText(chord);
                        hint.setText("Click Apply to use this shortcut.");
                    }
                }
            });
            body.add(field, BorderLayout.NORTH);
            body.add(hint, BorderLayout.CENTER);
            root.add(body, BorderLayout.CENTER);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            buttons.setOpaque(false);
            JButton cancel = Ui.ghost("Cancel", Icons.get("x", 14));
            JButton apply = Ui.primary("Apply", Icons.get("check", 16));
            cancel.addActionListener(e -> dispose());
            apply.addActionListener(e -> accept());
            buttons.add(cancel);
            buttons.add(apply);
            root.add(buttons, BorderLayout.SOUTH);

            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
            getRootPane().getActionMap().put("cancel", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    dispose();
                }
            });
            getRootPane().setDefaultButton(apply);

            setSize(440, 220);
            setMinimumSize(new Dimension(380, 200));
            setLocationRelativeTo(SwingUtilities.getWindowAncestor(parent));
            field.requestFocusInWindow();
        }

        private void accept() {
            result = field.getText() == null ? "" : field.getText().trim();
            dispose();
        }
    }
}
