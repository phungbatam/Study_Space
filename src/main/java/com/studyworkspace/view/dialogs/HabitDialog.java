package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.model.Habit;
import com.studyworkspace.view.components.Ui;

public final class HabitDialog {
    private HabitDialog() {}

    public static Habit open(Component parent, Habit existing) {
        Form form = new Form(parent, existing);
        return form.showDialog() ? form.result : null;
    }

    private static final class Form extends FormDialog {
        private final Habit existing;
        private final JTextField name = new JTextField();
        private final JTextArea description = new JTextArea(4, 20);
        private final JSpinner target = new JSpinner(new SpinnerNumberModel(7, 1, 999, 1));
        private final JCheckBox archived = new JCheckBox(com.studyworkspace.i18n.Messages.tr("Archived"));
        private Habit result;

        private Form(Component parent, Habit existing) {
            super(parent, existing == null ? com.studyworkspace.i18n.Messages.tr("New habit") : com.studyworkspace.i18n.Messages.tr("Edit habit"), 520, 360);
            this.existing = existing;
            description.setLineWrap(true);
            description.setWrapStyleWord(true);
            description.setFont(name.getFont());
            archived.setOpaque(false);
            if (existing != null) {
                name.setText(existing.getName());
                description.setText(existing.getDescription());
                target.setValue(Integer.valueOf(existing.getTargetPerWeek()));
                archived.setSelected(existing.isArchived());
            }
        }

        @Override protected JComponent buildContent() {
            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setOpaque(false);
            root.setBorder(new EmptyBorder(14, 16, 8, 16));
            JPanel form = new JPanel(new BorderLayout(0, 8));
            form.setOpaque(false);
            JPanel nameRow = new JPanel(new BorderLayout(8, 0));
            nameRow.setOpaque(false); nameRow.add(new JLabel(com.studyworkspace.i18n.Messages.tr("Name")), BorderLayout.WEST); nameRow.add(name, BorderLayout.CENTER);
            form.add(nameRow, BorderLayout.NORTH);

            JPanel meta = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            meta.setOpaque(false);
            meta.add(new JLabel(com.studyworkspace.i18n.Messages.tr("Target / week"))); meta.add(target); meta.add(archived);
            form.add(meta, BorderLayout.SOUTH);
            root.add(form, BorderLayout.NORTH);

            JPanel desc = new JPanel(new BorderLayout(0, 6));
            desc.setOpaque(false); desc.add(new JLabel(com.studyworkspace.i18n.Messages.tr("Description (optional)")), BorderLayout.NORTH);
            desc.add(Ui.scroll(description), BorderLayout.CENTER);
            root.add(desc, BorderLayout.CENTER);
            return root;
        }

        @Override protected boolean save() {
            String n = name.getText() == null ? "" : name.getText().trim();
            if (n.isEmpty()) { Dialogs.error(getOwner(), com.studyworkspace.i18n.Messages.tr("Habit name is required.")); return false; }
            Habit h = existing == null ? new Habit() : existing;
            h.setName(n);
            h.setDescription(description.getText() == null ? "" : description.getText().trim());
            h.setTargetPerWeek(((Number) target.getValue()).intValue());
            h.setArchived(archived.isSelected());
            result = h;
            return true;
        }
    }
}
