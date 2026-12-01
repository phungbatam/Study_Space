package com.studyworkspace.view.dialogs;

import java.awt.Component;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JTextArea;

import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.view.components.Ui;

public final class ScheduleOccurrenceDialog {
    private ScheduleOccurrenceDialog() {
    }

    public static Result open(Component parent, ScheduleOccurrence occurrence) {
        Form form = new Form(parent, occurrence);
        form.initialize();
        form.populate();
        return form.showDialog() ? form.result : null;
    }

    public static final class Result {
        private final ScheduleStatus status;
        private final String notes;
        private final boolean reset;

        private Result(ScheduleStatus status, String notes, boolean reset) {
            this.status = status;
            this.notes = notes;
            this.reset = reset;
        }

        public ScheduleStatus getStatus() { return status; }
        public String getNotes() { return notes; }
        public boolean isReset() { return reset; }
    }

    private static final class Form extends FormDialog {
        private final ScheduleOccurrence occurrence;
        private Result result;
        private JComboBox<String> status;
        private JTextArea notes;
        private JCheckBox reset;

        private Form(Component parent, ScheduleOccurrence occurrence) {
            super(parent, "Edit occurrence", 460, 340);
            this.occurrence = occurrence;
        }

        @Override
        protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            status = new JComboBox<String>(new String[] {
                    "Upcoming", "In Progress", "Completed", "Cancelled" });
            notes = DialogControls.area("", 4);
            reset = new JCheckBox("Reset to automatic status and notes");
            reset.addActionListener(e -> {
                boolean enabled = !reset.isSelected();
                status.setEnabled(enabled);
                notes.setEnabled(enabled);
            });
            form.addField("Status", status);
            form.addField("Notes", Ui.scroll(notes));
            form.addFull(reset);
            return form;
        }

        private void populate() {
            status.setSelectedIndex(occurrence.getStatus() == null ? 0 : occurrence.getStatus().ordinal());
            notes.setText(occurrence.getNotes() == null ? "" : occurrence.getNotes());
        }

        @Override
        protected boolean save() {
            if (reset.isSelected()) {
                result = new Result(null, "", true);
                return true;
            }
            result = new Result(ScheduleStatus.values()[status.getSelectedIndex()], notes.getText(), false);
            return true;
        }
    }
}
