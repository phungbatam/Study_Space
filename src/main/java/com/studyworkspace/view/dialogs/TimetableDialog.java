package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.time.LocalDate;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JTextField;

import com.studyworkspace.model.Timetable;
import com.studyworkspace.view.components.Ui;

public final class TimetableDialog {
    private TimetableDialog() {
    }

    public static Timetable open(Component parent, Timetable source) {
        TimetableForm form = new TimetableForm(parent, source);
        form.initialize();
        form.populate();
        return form.showDialog() ? form.result : null;
    }

    private static final class TimetableForm extends FormDialog {
        private final Timetable source;
        private Timetable result;
        private JTextField name;
        private JSpinner startDate;
        private JSpinner endDate;
        private JCheckBox active;

        private TimetableForm(Component parent, Timetable source) {
            super(parent, source == null ? "New timetable" : "Edit timetable", 460, 360);
            this.source = source;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            name = new JTextField();
            form.addField("Name *", name);

            startDate = DialogControls.dateSpinner(LocalDate.now());
            form.addField("Start date", startDate);

            endDate = DialogControls.dateSpinner(LocalDate.now().plusMonths(4));
            form.addField("End date", endDate);

            active = new JCheckBox("Use as the active timetable");
            form.addField("Active", active);
            return Ui.scroll(form);
        }

        private void populate() {
            if (source == null) {
                name.setText("My timetable");
                active.setSelected(true);
                return;
            }
            name.setText(source.getName());
            if (source.getStartDate() != null) {
                DialogControls.setDate(startDate, source.getStartDate());
            }
            if (source.getEndDate() != null) {
                DialogControls.setDate(endDate, source.getEndDate());
            }
            active.setSelected(source.isActive());
        }

        @Override protected boolean save() {
            String value = name.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a name for the timetable.");
                return false;
            }
            LocalDate start = DialogControls.dateValue(startDate);
            LocalDate end = DialogControls.dateValue(endDate);
            if (end.isBefore(start)) {
                Dialogs.error(this, "The end date cannot be before the start date.");
                return false;
            }
            Timetable timetable = new Timetable();
            if (source != null) {
                timetable.setId(source.getId());
                timetable.setCreatedAt(source.getCreatedAt());
                timetable.setUpdatedAt(source.getUpdatedAt());
            }
            timetable.setName(value);
            timetable.setStartDate(start);
            timetable.setEndDate(end);
            timetable.setActive(active.isSelected());
            result = timetable;
            return true;
        }
    }
}
