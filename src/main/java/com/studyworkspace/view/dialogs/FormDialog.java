package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.view.components.Ui;

public abstract class FormDialog extends JDialog {
    private boolean confirmed;
    private boolean initialized;

    protected FormDialog(Component parent, String title, int width, int height) {
        super(window(parent), title, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(ThemeManager.surface());
        setLayout(new BorderLayout());
        setSize(width, height);
        setMinimumSize(new Dimension(Math.min(width, 420), 280));
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        getRootPane().getActionMap().put("cancel", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { dispose(); }
        });
    }

    private static Window window(Component parent) {
        if (parent == null) {
            return null;
        }
        return SwingUtilities.getWindowAncestor(parent);
    }

    protected abstract JComponent buildContent();

    public final void initialize() {
        if (initialized) {
            return;
        }
        add(buildContent(), BorderLayout.CENTER);
        add(buildButtonBar(), BorderLayout.SOUTH);
        initialized = true;
    }

    protected abstract boolean save() throws Exception;

    protected String saveText() { return "Save"; }

    protected JButton extraButton() { return null; }

    protected void afterSave() {
    }

    private JPanel buildButtonBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.border()));
        bar.setOpaque(false);
        JButton extra = extraButton();
        if (extra != null) {
            bar.add(extra);
        }
        JButton cancel = Ui.ghost("Cancel", null);
        cancel.addActionListener(e -> dispose());
        JButton save = Ui.primary(saveText(), null);
        save.addActionListener(e -> {
            try {
                if (save()) {
                    confirmed = true;
                    afterSave();
                    dispose();
                }
            } catch (Exception exception) {
                Dialogs.error(this, exception.getMessage());
            }
        });
        getRootPane().setDefaultButton(save);
        bar.add(cancel);
        bar.add(save);
        return bar;
    }

    public boolean showDialog() {
        initialize();
        setLocationRelativeTo(getOwner());
        setVisible(true);
        return confirmed;
    }

    public boolean isConfirmed() { return confirmed; }
}
