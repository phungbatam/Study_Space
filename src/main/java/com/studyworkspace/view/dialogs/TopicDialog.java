package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

import com.studyworkspace.model.Priority;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.TopicKind;
import com.studyworkspace.model.TopicStatus;
import com.studyworkspace.service.TagService;
import com.studyworkspace.view.components.TagPicker;
import com.studyworkspace.view.components.Ui;

public final class TopicDialog {
    private TopicDialog() {
    }

    public static SubjectTopic open(Component parent, SubjectTopic source, int subjectId,
                                    List<SubjectTopic> possibleParents, TagService tags) {
        Form form = new Form(parent, source, subjectId, possibleParents, tags);
        form.initialize();
        form.populate();
        return form.showDialog() ? form.result : null;
    }

    private static final class Form extends FormDialog {
        private final SubjectTopic source;
        private final int subjectId;
        private final List<SubjectTopic> possibleParents;
        private SubjectTopic result;
        private JTextField name;
        private JComboBox<TopicKind> kind;
        private JComboBox<DialogControls.Item> parent;
        private JTextArea description;
        private JTextArea objectives;
        private JComboBox<TopicStatus> status;
        private JComboBox<Priority> priority;
        private JCheckBox hasEstimate;
        private JSpinner estimateMinutes;
        private JTextArea notes;
        private TagPicker tagPicker;

        private Form(Component parent, SubjectTopic source, int subjectId,
                     List<SubjectTopic> possibleParents, TagService tags) {
            super(parent, source == null ? "New topic" : "Edit topic", 600, 760);
            this.source = source;
            this.subjectId = subjectId;
            this.possibleParents = possibleParents;
            this.tagPicker = new TagPicker(tags);
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            name = new JTextField();
            form.addField("Name *", name);

            kind = DialogControls.enumCombo(TopicKind.class, TopicKind.TOPIC);
            form.addField("Type", kind);

            parent = new JComboBox<DialogControls.Item>();
            parent.addItem(new DialogControls.Item(null, "None (root)"));
            form.addField("Parent", parent);

            description = DialogControls.area("", 3);
            form.addField("Description", Ui.scroll(description));

            objectives = DialogControls.area("", 3);
            form.addField("Objectives", Ui.scroll(objectives));

            status = DialogControls.enumCombo(TopicStatus.class, TopicStatus.NOT_STARTED);
            form.addField("Status", status);

            priority = DialogControls.enumCombo(Priority.class, Priority.MEDIUM);
            form.addField("Priority", priority);

            hasEstimate = new JCheckBox("Estimated minutes");
            estimateMinutes = new JSpinner(new SpinnerNumberModel(60, 0, 100000, 15));
            hasEstimate.addActionListener(e -> estimateMinutes.setEnabled(hasEstimate.isSelected()));
            estimateMinutes.setEnabled(false);
            form.addField("Estimate", DialogControls.row(hasEstimate, estimateMinutes));

            form.addField("Tags", tagPicker);

            notes = DialogControls.area("", 4);
            form.addField("Notes", Ui.scroll(notes));
            return Ui.scroll(form);
        }

        private void populate() {
            for (SubjectTopic t : possibleParents) {
                if (source != null && t.getId() == source.getId()) continue;
                String label = t.getKind().displayName() + ": " + t.getName();
                parent.addItem(new DialogControls.Item(Integer.valueOf(t.getId()), label));
            }
            if (source == null) return;
            name.setText(source.getName());
            kind.setSelectedItem(source.getKind());
            DialogControls.selectId(parent, source.getParentId());
            description.setText(source.getDescription());
            objectives.setText(source.getObjectives());
            status.setSelectedItem(source.getStatus());
            priority.setSelectedItem(source.getPriority());
            if (source.getEstimatedMinutes() != null) {
                hasEstimate.setSelected(true);
                estimateMinutes.setEnabled(true);
                estimateMinutes.setValue(source.getEstimatedMinutes());
            }
            notes.setText(source.getNotes());
            tagPicker.setSelected(source.getTags());
        }

        @Override protected boolean save() {
            String value = name.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a topic name.");
                return false;
            }
            SubjectTopic topic = new SubjectTopic();
            if (source != null) {
                topic.setId(source.getId());
                topic.setSubjectId(source.getSubjectId());
                topic.setPosition(source.getPosition());
                topic.setProgress(source.getProgress());
                topic.setCreatedAt(source.getCreatedAt());
                topic.setCompletedAt(source.getCompletedAt());
            } else {
                topic.setSubjectId(subjectId);
            }
            topic.setName(value);
            topic.setKind(kind.getItemAt(kind.getSelectedIndex()));
            topic.setParentId(DialogControls.selectedId(parent));
            topic.setDescription(description.getText());
            topic.setObjectives(objectives.getText());
            topic.setStatus(status.getItemAt(status.getSelectedIndex()));
            topic.setPriority(priority.getItemAt(priority.getSelectedIndex()));
            topic.setEstimatedMinutes(hasEstimate.isSelected() ? (Integer) estimateMinutes.getValue() : null);
            topic.setNotes(notes.getText());
            topic.getTagIds().clear();
            topic.getTagIds().addAll(tagPicker.selectedIds());
            result = topic;
            return true;
        }
    }
}
