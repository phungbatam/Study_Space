package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.ChangeEvent;

import com.studyworkspace.model.Goal;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Task;
import com.studyworkspace.repository.SubjectRepository;
import com.studyworkspace.repository.SubjectTopicRepository;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.components.Ui;

public final class GoalDialog {
    private GoalDialog() {
    }

    public static Goal open(Component parent, Goal source, List<Task> allTasks) {
        List<Subject> subjects;
        List<SubjectTopic> topics;
        try {
            subjects = new SubjectRepository().findAll();
            topics = new java.util.ArrayList<SubjectTopic>();
            SubjectTopicRepository tr = new SubjectTopicRepository();
            for (Subject s : subjects) topics.addAll(tr.findBySubject(s.getId()));
        } catch (RuntimeException e) {
            subjects = Collections.emptyList();
            topics = Collections.emptyList();
        }
        GoalForm form = new GoalForm(parent, source);
        form.initialize();
        form.populate(subjects, topics, allTasks);
        return form.showDialog() ? form.result : null;
    }

    private static final class GoalForm extends FormDialog {
        private final Goal source;
        private Goal result;
        private JTextField name;
        private JComboBox<DialogControls.Item> subject;
        private JComboBox<DialogControls.Item> topic;
        private List<SubjectTopic> allTopics = new java.util.ArrayList<SubjectTopic>();
        private JTextArea description;
        private JSpinner startDate;
        private JCheckBox hasDue;
        private JSpinner dueDate;
        private JSlider progress;
        private JLabel progressLabel;
        private JComboBox<GoalStatus> status;
        private JTextArea notes;
        private JPanel taskPanel;
        private final Map<Integer, JCheckBox> taskBoxes = new LinkedHashMap<Integer, JCheckBox>();

        private GoalForm(Component parent, Goal source) {
            super(parent, source == null ? "New goal" : "Edit goal", 560, 620);
            this.source = source;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            name = new JTextField();
            form.addField("Name *", name);

            subject = new JComboBox<DialogControls.Item>();
            subject.addItem(new DialogControls.Item(null, "None"));
            form.addField("Subject", subject);

            topic = new JComboBox<DialogControls.Item>();
            topic.addItem(new DialogControls.Item(null, "None"));
            form.addField("Topic", topic);
            subject.addActionListener(e -> reloadTopics(null));

            description = DialogControls.area("", 3);
            form.addField("Description", Ui.scroll(description));

            startDate = DialogControls.dateSpinner(java.time.LocalDate.now());
            form.addField("Start date", DialogControls.row(startDate));

            hasDue = new JCheckBox("Has due date");
            dueDate = DialogControls.dateSpinner(java.time.LocalDate.now().plusMonths(1));
            form.addField("Due date", DialogControls.row(hasDue, dueDate));

            progress = new JSlider(0, 100, 0);
            progress.setMajorTickSpacing(25);
            progress.setPaintTicks(true);
            progressLabel = new JLabel(FormatUtils.percent(0));
            progress.addChangeListener((ChangeEvent e) -> progressLabel.setText(FormatUtils.percent(progress.getValue())));
            JPanel progressPanel = new JPanel(new java.awt.BorderLayout(8, 0));
            progressPanel.setOpaque(false);
            progressPanel.add(progress, java.awt.BorderLayout.CENTER);
            progressPanel.add(progressLabel, java.awt.BorderLayout.EAST);
            form.addField("Progress", progressPanel);

            status = DialogControls.enumCombo(GoalStatus.class, GoalStatus.ACTIVE);
            form.addField("Status", status);

            taskPanel = new JPanel();
            taskPanel.setLayout(new BoxLayout(taskPanel, BoxLayout.Y_AXIS));
            taskPanel.setOpaque(false);
            JScrollPane taskScroll = Ui.scroll(taskPanel);
            taskScroll.setPreferredSize(new Dimension(420, 120));
            form.addField("Linked tasks", taskScroll);

            notes = DialogControls.area("", 3);
            form.addField("Notes", Ui.scroll(notes));
            return Ui.scroll(form);
        }

        private void populate(List<Subject> subjects, List<SubjectTopic> topics, List<Task> tasks) {
            this.allTopics = topics == null ? new java.util.ArrayList<SubjectTopic>() : topics;
            subject.removeAllItems();
            subject.addItem(new DialogControls.Item(null, "None"));
            if (subjects != null) {
                for (Subject item : subjects) {
                    subject.addItem(new DialogControls.Item(item.getId(), item.getName()));
                }
            }
            hasDue.setSelected(false);
            taskBoxes.clear();
            taskPanel.removeAll();
            if (tasks != null) {
                for (Task task : tasks) {
                    JCheckBox box = new JCheckBox(FormatUtils.truncate(task.getTitle(), 48)
                            + "  ·  " + DateUtils.dueLabel(task.getDueAt()));
                    box.setOpaque(false);
                    box.setAlignmentX(JCheckBox.LEFT_ALIGNMENT);
                    taskBoxes.put(task.getId(), box);
                    taskPanel.add(box);
                }
            }
            taskPanel.revalidate();
            reloadTopics(source == null ? null : source.getTopicId());
            if (source == null) {
                return;
            }
            name.setText(source.getName());
            DialogControls.selectId(subject, source.getSubjectId());
            reloadTopics(source.getTopicId());
            description.setText(source.getDescription());
            DialogControls.setDate(startDate, source.getStartDate());
            hasDue.setSelected(source.getDueDate() != null);
            if (source.getDueDate() != null) {
                DialogControls.setDate(dueDate, source.getDueDate());
            }
            progress.setValue(source.getProgress());
            progressLabel.setText(FormatUtils.percent(source.getProgress()));
            status.setSelectedItem(source.getStatus());
            notes.setText(source.getNotes());
            for (Integer id : source.getTaskIds()) {
                JCheckBox box = taskBoxes.get(id);
                if (box != null) {
                    box.setSelected(true);
                }
            }
        }

        private void reloadTopics(Integer selectedTopicId) {
            Integer subjectId = DialogControls.selectedId(subject);
            topic.removeAllItems();
            topic.addItem(new DialogControls.Item(null, "None"));
            for (SubjectTopic t : allTopics) {
                if (subjectId == null || t.getSubjectId() == subjectId.intValue()) {
                    String prefix = t.getKind() == null ? "" : (t.getKind().displayName() + ": ");
                    topic.addItem(new DialogControls.Item(Integer.valueOf(t.getId()), prefix + t.getName()));
                }
            }
            DialogControls.selectId(topic, selectedTopicId);
        }

        @Override protected boolean save() {
            String value = name.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a name for the goal.");
                return false;
            }
            Goal goal = new Goal();
            if (source != null) {
                goal.setId(source.getId());
                goal.setCreatedAt(source.getCreatedAt());
                goal.setUpdatedAt(source.getUpdatedAt());
                goal.setSubjectName(source.getSubjectName());
            }
            goal.setName(value);
            goal.setSubjectId(DialogControls.selectedId(subject));
            goal.setTopicId(DialogControls.selectedId(topic));
            goal.setDescription(description.getText());
            goal.setStartDate(DialogControls.dateValue(startDate));
            goal.setDueDate(hasDue.isSelected() ? DialogControls.dateValue(dueDate) : null);
            goal.setProgress(progress.getValue());
            goal.setStatus(status.getItemAt(status.getSelectedIndex()));
            goal.setNotes(notes.getText());
            List<Integer> selected = new ArrayList<Integer>();
            for (Map.Entry<Integer, JCheckBox> entry : taskBoxes.entrySet()) {
                if (entry.getValue().isSelected()) {
                    selected.add(entry.getKey());
                }
            }
            goal.getTaskIds().addAll(selected);
            result = goal;
            return true;
        }
    }
}
