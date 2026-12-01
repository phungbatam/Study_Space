package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JComponent;

import com.studyworkspace.model.Subject;
import com.studyworkspace.service.ValidationException;
import com.studyworkspace.view.components.Ui;

public final class SubjectMergeDialog {
    private SubjectMergeDialog() {
    }

    public static Integer open(Component parent, Subject source, List<Subject> subjects) {
        List<Subject> candidates = new ArrayList<Subject>();
        if (subjects != null) {
            for (Subject subject : subjects) {
                if (subject.getId() != source.getId()) {
                    candidates.add(subject);
                }
            }
        }
        if (candidates.isEmpty()) {
            Dialogs.error(parent, "Create another subject before merging.");
            return null;
        }
        MergeForm form = new MergeForm(parent, source, candidates);
        return form.showDialog() ? form.targetId : null;
    }

    private static final class MergeForm extends FormDialog {
        private final Subject source;
        private final List<Subject> candidates;
        private Integer targetId;
        private JComboBox<DialogControls.Item> target;

        private MergeForm(Component parent, Subject source, List<Subject> candidates) {
            super(parent, "Merge subject", 440, 280);
            this.source = source;
            this.candidates = candidates;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            form.addFull(Ui.muted("Move all records from '" + source.getName()
                    + "' into another subject, then delete the source subject."));
            target = DialogControls.subjectCombo(candidates, null);
            form.addField("Merge into", target);
            return form;
        }

        @Override protected String saveText() {
            return "Merge";
        }

        @Override protected boolean save() {
            targetId = DialogControls.selectedId(target);
            if (targetId == null) {
                throw new ValidationException("Select a subject to merge into.");
            }
            return true;
        }
    }
}
