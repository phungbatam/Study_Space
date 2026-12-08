package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.time.LocalDate;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectStatus;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.components.Ui;

public final class SubjectDialog {
    private SubjectDialog() {
    }

    public static Subject open(Component parent, Subject source) {
        SubjectForm form = new SubjectForm(parent, source);
        form.initialize();
        form.populate();
        return form.showDialog() ? form.result : null;
    }

    private static final class SubjectForm extends FormDialog {
        private final Subject source;
        private Subject result;
        private JTextField name;
        private JTextArea description;
        private JComboBox<DialogControls.ColorOption> color;
        private JTextField icon;
        private JTextField teacher;
        private JCheckBox hasStart;
        private JSpinner startDate;
        private JCheckBox hasTarget;
        private JSpinner targetDate;
        private JComboBox<SubjectStatus> status;
        private JTextField goal;
        private JTextArea objectives;
        private JTextArea notes;

        private SubjectForm(Component parent, Subject source) {
            super(parent, source == null ? "New subject" : "Edit subject", 620, 760);
            this.source = source;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            name = new JTextField();
            form.addField("Name *", name);

            description = DialogControls.area("", 3);
            form.addField("Description", Ui.scroll(description));

            JPanel colorPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            colorPanel.setOpaque(false);
            color = DialogControls.colorCombo("#6366F1");
            JButton custom = Ui.ghost("Custom...", null);
            custom.addActionListener((ActionEvent e) -> {
                java.awt.Color chosen = JColorChooser.showDialog(SubjectForm.this, "Custom color",
                        FormatUtils.color(DialogControls.colorValue(color), ThemeManager.accent()));
                if (chosen != null) {
                    DialogControls.selectColor(color, FormatUtils.hex(chosen));
                }
            });
            colorPanel.add(color);
            colorPanel.add(custom);
            form.addField("Color", colorPanel);

            icon = new JTextField();
            form.addField("Icon key", icon);

            teacher = new JTextField();
            form.addField("Teacher", teacher);

            hasStart = new JCheckBox("Set start date");
            startDate = DialogControls.dateSpinner(LocalDate.now());
            form.addField("Start date", DialogControls.row(hasStart, startDate));

            hasTarget = new JCheckBox("Set target date");
            targetDate = DialogControls.dateSpinner(LocalDate.now().plusMonths(3));
            form.addField("Target date", DialogControls.row(hasTarget, targetDate));

            status = DialogControls.enumCombo(SubjectStatus.class, SubjectStatus.ACTIVE);
            form.addField("Status", status);

            goal = new JTextField();
            form.addField("Goal", goal);

            objectives = DialogControls.area("", 3);
            form.addField("Objectives", Ui.scroll(objectives));

            notes = DialogControls.area("", 4);
            form.addField("Notes", Ui.scroll(notes));
            return Ui.scroll(form);
        }

        private void populate() {
            icon.setText("book");
            hasStart.setSelected(false);
            hasTarget.setSelected(false);
            if (source == null) {
                return;
            }
            name.setText(source.getName());
            description.setText(source.getDescription());
            DialogControls.selectColor(color, source.getColor());
            icon.setText(source.getIcon());
            teacher.setText(source.getTeacher());
            hasStart.setSelected(source.getStartDate() != null);
            if (source.getStartDate() != null) {
                DialogControls.setDate(startDate, source.getStartDate());
            }
            hasTarget.setSelected(source.getTargetDate() != null);
            if (source.getTargetDate() != null) {
                DialogControls.setDate(targetDate, source.getTargetDate());
            }
            status.setSelectedItem(source.getStatus());
            goal.setText(source.getGoal());
            objectives.setText(source.getObjectives());
            notes.setText(source.getNotes());
        }

        @Override protected boolean save() {
            String value = name.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a name for the subject.");
                return false;
            }
            LocalDate start = hasStart.isSelected() ? DialogControls.dateValue(startDate) : null;
            LocalDate target = hasTarget.isSelected() ? DialogControls.dateValue(targetDate) : null;
            if (start != null && target != null && target.isBefore(start)) {
                Dialogs.error(this, "Target date cannot be before start date.");
                return false;
            }
            Subject subject = new Subject();
            if (source != null) {
                subject.setId(source.getId());
                subject.setCreatedAt(source.getCreatedAt());
                subject.setUpdatedAt(source.getUpdatedAt());
                subject.setSortOrder(source.getSortOrder());
            }
            subject.setName(value);
            subject.setDescription(description.getText());
            subject.setColor(DialogControls.colorValue(color));
            subject.setIcon(icon.getText());
            subject.setTeacher(teacher.getText());
            subject.setStartDate(start);
            subject.setTargetDate(target);
            subject.setStatus(status.getItemAt(status.getSelectedIndex()));
            subject.setGoal(goal.getText());
            subject.setObjectives(objectives.getText());
            subject.setNotes(notes.getText());
            result = subject;
            return true;
        }
    }
}
