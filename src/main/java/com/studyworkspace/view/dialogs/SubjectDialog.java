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
        private JCheckBox hasStart;
        private JSpinner startDate;
        private JTextField goal;
        private JTextArea notes;

        private SubjectForm(Component parent, Subject source) {
            super(parent, source == null ? "New subject" : "Edit subject", 560, 620);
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
            JButton custom = Ui.ghost("Custom…", null);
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

            hasStart = new JCheckBox("Set start date");
            startDate = DialogControls.dateSpinner(LocalDate.now());
            form.addField("Start date", DialogControls.row(hasStart, startDate));

            goal = new JTextField();
            form.addField("Goal", goal);

            notes = DialogControls.area("", 4);
            form.addField("Notes", Ui.scroll(notes));
            return Ui.scroll(form);
        }

        private void populate() {
            if (source == null) {
                hasStart.setSelected(false);
                return;
            }
            name.setText(source.getName());
            description.setText(source.getDescription());
            DialogControls.selectColor(color, source.getColor());
            hasStart.setSelected(source.getStartDate() != null);
            if (source.getStartDate() != null) {
                DialogControls.setDate(startDate, source.getStartDate());
            }
            goal.setText(source.getGoal());
            notes.setText(source.getNotes());
        }

        @Override protected boolean save() {
            String value = name.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a name for the subject.");
                return false;
            }
            Subject subject = new Subject();
            if (source != null) {
                subject.setId(source.getId());
                subject.setCreatedAt(source.getCreatedAt());
                subject.setUpdatedAt(source.getUpdatedAt());
            }
            subject.setName(value);
            subject.setDescription(description.getText());
            subject.setColor(DialogControls.colorValue(color));
            subject.setStartDate(hasStart.isSelected() ? DialogControls.dateValue(startDate) : null);
            subject.setGoal(goal.getText());
            subject.setNotes(notes.getText());
            result = subject;
            return true;
        }
    }
}
