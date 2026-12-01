package com.studyworkspace.view.dialogs;

import java.awt.Component;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import com.studyworkspace.service.SecurityService;
import com.studyworkspace.service.ValidationException;
import com.studyworkspace.view.components.Ui;

public final class SecurityDialog {
    private SecurityDialog() {
    }

    public static boolean unlock(Component parent, SecurityService security) {
        return new UnlockForm(parent, security).showDialog();
    }

    public static boolean setPin(Component parent, SecurityService security) {
        return new SetForm(parent, security).showDialog();
    }

    public static boolean changePin(Component parent, SecurityService security) {
        return new ChangeForm(parent, security).showDialog();
    }

    public static boolean disable(Component parent, SecurityService security) {
        return new DisableForm(parent, security).showDialog();
    }

    private static JPasswordField focus(JPasswordField field) {
        SwingUtilities.invokeLater(field::requestFocusInWindow);
        return field;
    }

    private static void requireMatch(JPasswordField pin, JPasswordField confirm) {
        if (!new String(pin.getPassword()).equals(new String(confirm.getPassword()))) {
            throw new ValidationException("PIN confirmation does not match.");
        }
    }

    private static final class UnlockForm extends FormDialog {
        private final SecurityService security;
        private JPasswordField pin;

        private UnlockForm(Component parent, SecurityService security) {
            super(parent, "Unlock StudySpace", 400, 250);
            this.security = security;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            form.addFull(Ui.muted("Enter your PIN to open StudySpace."));
            pin = focus(new JPasswordField(16));
            form.addField("PIN", pin);
            return form;
        }

        @Override protected String saveText() {
            return "Unlock";
        }

        @Override protected boolean save() {
            if (!security.verify(new String(pin.getPassword()))) {
                throw new ValidationException("Incorrect PIN.");
            }
            return true;
        }
    }

    private static final class SetForm extends FormDialog {
        private final SecurityService security;
        private JPasswordField pin;
        private JPasswordField confirm;

        private SetForm(Component parent, SecurityService security) {
            super(parent, "Set PIN", 420, 300);
            this.security = security;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            form.addFull(Ui.muted("Use 4 to 16 digits. The PIN is stored as a salted PBKDF2 hash."));
            pin = focus(new JPasswordField(16));
            confirm = new JPasswordField(16);
            form.addField("New PIN", pin);
            form.addField("Confirm PIN", confirm);
            return form;
        }

        @Override protected String saveText() {
            return "Enable lock";
        }

        @Override protected boolean save() {
            requireMatch(pin, confirm);
            security.enable(new String(pin.getPassword()));
            return true;
        }
    }

    private static final class ChangeForm extends FormDialog {
        private final SecurityService security;
        private JPasswordField current;
        private JPasswordField pin;
        private JPasswordField confirm;

        private ChangeForm(Component parent, SecurityService security) {
            super(parent, "Change PIN", 440, 340);
            this.security = security;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            current = focus(new JPasswordField(16));
            pin = new JPasswordField(16);
            confirm = new JPasswordField(16);
            form.addField("Current PIN", current);
            form.addField("New PIN", pin);
            form.addField("Confirm PIN", confirm);
            return form;
        }

        @Override protected String saveText() {
            return "Change PIN";
        }

        @Override protected boolean save() {
            requireMatch(pin, confirm);
            security.changePin(new String(current.getPassword()), new String(pin.getPassword()));
            return true;
        }
    }

    private static final class DisableForm extends FormDialog {
        private final SecurityService security;
        private JPasswordField pin;

        private DisableForm(Component parent, SecurityService security) {
            super(parent, "Disable PIN lock", 400, 250);
            this.security = security;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            JLabel note = Ui.muted("Enter your PIN to remove the startup lock.");
            form.addFull(note);
            pin = focus(new JPasswordField(16));
            form.addField("PIN", pin);
            return form;
        }

        @Override protected String saveText() {
            return "Disable lock";
        }

        @Override protected boolean save() {
            security.disable(new String(pin.getPassword()));
            return true;
        }
    }
}
