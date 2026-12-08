package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

import com.studyworkspace.model.Priority;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.ReminderReference;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.SubjectRepository;
import com.studyworkspace.repository.SubjectTopicRepository;
import com.studyworkspace.service.ReminderService;
import com.studyworkspace.service.TagService;
import com.studyworkspace.view.components.TagPicker;
import com.studyworkspace.view.components.Ui;

public final class TaskDialog {
    private static final String REMINDER_NONE = "None";
    private static final String REMINDER_START = "Before start";
    private static final String REMINDER_DEADLINE = "Before deadline";

    private TaskDialog() {
    }

    public static Task open(Component parent, Task source, TagService tags, ReminderService reminders) {
        return open(parent, source, tags, reminders, java.util.Collections.<Task>emptyList());
    }

    public static Task openSubtask(Component parent, Task parentTask, TagService tags, ReminderService reminders, java.util.List<Task> allTasks) {
        Task template = new Task();
        template.setParentTaskId(parentTask.getId());
        template.setSubjectId(parentTask.getSubjectId());
        template.setTopicId(parentTask.getTopicId());
        template.setPriority(parentTask.getPriority());
        TaskForm form = new TaskForm(parent, null, tags, reminders);
        form.initialize();
        java.util.List<Subject> subjects;
        java.util.List<SubjectTopic> topics;
        try {
            subjects = new SubjectRepository().findAll();
            topics = new java.util.ArrayList<SubjectTopic>();
            SubjectTopicRepository tr = new SubjectTopicRepository();
            for (Subject s : subjects) topics.addAll(tr.findBySubject(s.getId()));
        } catch (RuntimeException e) {
            subjects = java.util.Collections.emptyList();
            topics = java.util.Collections.emptyList();
        }
        form.populate(subjects, topics, allTasks);
        form.presetParent(template);
        return form.showDialog() ? form.result : null;
    }

    public static Task open(Component parent, Task source, TagService tags, ReminderService reminders, java.util.List<Task> allTasks) {
        java.util.List<Subject> subjects;
        java.util.List<SubjectTopic> topics;
        try {
            subjects = new SubjectRepository().findAll();
            topics = new java.util.ArrayList<SubjectTopic>();
            SubjectTopicRepository tr = new SubjectTopicRepository();
            for (Subject s : subjects) topics.addAll(tr.findBySubject(s.getId()));
        } catch (RuntimeException e) {
            subjects = java.util.Collections.emptyList();
            topics = java.util.Collections.emptyList();
        }
        TaskForm form = new TaskForm(parent, source, tags, reminders);
        form.initialize();
        form.populate(subjects, topics, allTasks);
        return form.showDialog() ? form.result : null;
    }

    private static final class TaskForm extends FormDialog {
        private final Task source;
        private final ReminderService reminders;
        private Task result;
        private JTextField title;
        private JComboBox<DialogControls.Item> subject;
        private JComboBox<DialogControls.Item> topic;
        private List<SubjectTopic> allTopics = new java.util.ArrayList<SubjectTopic>();
        private JTextArea description;
        private JTextArea notes;
        private JCheckBox hasPlan;
        private JSpinner planDate;
        private JCheckBox hasStart;
        private JSpinner startTime;
        private JCheckBox hasDue;
        private JSpinner dueDate;
        private JSpinner dueTime;
        private JComboBox<String> reminderMode;
        private JSpinner reminderLead;
        private JComboBox<Priority> priority;
        private JComboBox<TaskStatus> status;
        private JCheckBox hasEstimate;
        private JSpinner estimateMinutes;
        private JCheckBox hasActual;
        private JSpinner actualMinutes;
        private JComboBox<RecurrenceType> recurrence;
        private JSpinner interval;
        private JCheckBox[] weekdays;
        private JCheckBox hasRecurrenceEnd;
        private JSpinner recurrenceEnd;
        private TagPicker tagPicker;
        private JComboBox<DialogControls.Item> parentTask;
        private JPanel depsPanel;
        private final java.util.List<JCheckBox> depChecks = new java.util.ArrayList<JCheckBox>();
        private List<Task> allTasks = new java.util.ArrayList<Task>();

        private TaskForm(Component parent, Task source, TagService tags, ReminderService reminders) {
            super(parent, source == null ? "New task" : "Edit task", 580, 880);
            this.source = source;
            this.reminders = reminders;
            this.tagPicker = new TagPicker(tags);
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            title = new JTextField();
            form.addField("Title *", title);

            subject = new JComboBox<DialogControls.Item>();
            subject.addItem(new DialogControls.Item(null, "None"));
            form.addField("Subject", subject);

            topic = new JComboBox<DialogControls.Item>();
            topic.addItem(new DialogControls.Item(null, "None"));
            form.addField("Topic", topic);
            subject.addActionListener(e -> reloadTopics(null));

            description = DialogControls.area("", 3);
            form.addField("Description", Ui.scroll(description));

            hasPlan = new JCheckBox("Planned");
            planDate = DialogControls.dateSpinner(LocalDate.now());
            form.addField("Plan date", DialogControls.row(hasPlan, planDate));

            hasStart = new JCheckBox("Has start time");
            startTime = DialogControls.timeSpinner(LocalTime.of(9, 0));
            form.addField("Start time", DialogControls.row(hasStart, startTime));

            hasDue = new JCheckBox("Has deadline");
            dueDate = DialogControls.dateSpinner(LocalDate.now().plusDays(1));
            dueTime = DialogControls.timeSpinner(LocalTime.of(17, 0));
            form.addField("Deadline", DialogControls.row(hasDue, dueDate, dueTime));

            reminderMode = new JComboBox<String>(new String[] { REMINDER_NONE, REMINDER_START, REMINDER_DEADLINE });
            reminderLead = new JSpinner(new SpinnerNumberModel(60, 0, 10080, 5));
            form.addField("Reminder", DialogControls.row(reminderMode, reminderLead));

            priority = DialogControls.enumCombo(Priority.class, Priority.MEDIUM);
            status = DialogControls.enumCombo(TaskStatus.class, TaskStatus.NOT_STARTED);
            form.addField("Priority", priority);
            form.addField("Status", status);

            hasEstimate = new JCheckBox("Estimate");
            estimateMinutes = new JSpinner(new SpinnerNumberModel(30, 5, 10080, 5));
            hasEstimate.addActionListener(e -> estimateMinutes.setEnabled(hasEstimate.isSelected()));
            form.addField("Time estimate", DialogControls.row(hasEstimate, estimateMinutes));
            hasActual = new JCheckBox("Log time");
            actualMinutes = new JSpinner(new SpinnerNumberModel(0, 0, 10080, 5));
            hasActual.addActionListener(e -> actualMinutes.setEnabled(hasActual.isSelected()));
            form.addField("Time spent", DialogControls.row(hasActual, actualMinutes));

            recurrence = DialogControls.enumCombo(RecurrenceType.class, RecurrenceType.NONE);
            form.addField("Repeat", recurrence);
            interval = new JSpinner(new SpinnerNumberModel(1, 1, 365, 1));
            form.addField("Every (interval)", interval);
            weekdays = new JCheckBox[] {
                    new JCheckBox("Mon"), new JCheckBox("Tue"), new JCheckBox("Wed"),
                    new JCheckBox("Thu"), new JCheckBox("Fri"), new JCheckBox("Sat"), new JCheckBox("Sun")
            };
            JPanel days = new JPanel(new java.awt.GridLayout(1, 7, 3, 0));
            days.setOpaque(false);
            for (JCheckBox day : weekdays) {
                day.setEnabled(false);
                days.add(day);
            }
            form.addField("Repeat on", days);
            recurrence.addActionListener(e -> {
                boolean custom = recurrence.getSelectedItem() == RecurrenceType.CUSTOM;
                for (JCheckBox day : weekdays) {
                    day.setEnabled(custom);
                }
            });
            hasRecurrenceEnd = new JCheckBox("Ends on");
            recurrenceEnd = DialogControls.dateSpinner(LocalDate.now().plusMonths(1));
            form.addField("Recurrence end", DialogControls.row(hasRecurrenceEnd, recurrenceEnd));

            parentTask = new JComboBox<DialogControls.Item>();
            parentTask.addItem(new DialogControls.Item(null, "None (top-level task)"));
            form.addField("Parent task", parentTask);

            depsPanel = new JPanel();
            depsPanel.setOpaque(false);
            depsPanel.setLayout(new javax.swing.BoxLayout(depsPanel, javax.swing.BoxLayout.Y_AXIS));
            javax.swing.JScrollPane depsScroll = Ui.scroll(depsPanel);
            depsScroll.setPreferredSize(new java.awt.Dimension(320, 90));
            form.addField("Depends on", depsScroll);

            form.addField("Tags", tagPicker);

            notes = DialogControls.area("", 4);
            form.addField("Notes", Ui.scroll(notes));

            hasStart.addActionListener(e -> {
                if (hasStart.isSelected() && !hasPlan.isSelected()) {
                    hasPlan.setSelected(true);
                }
            });
            hasPlan.addActionListener(e -> {
                if (!hasPlan.isSelected()) {
                    hasStart.setSelected(false);
                }
            });
            reminderMode.addActionListener(e -> {
                String mode = selectedReminderMode();
                reminderLead.setEnabled(!REMINDER_NONE.equals(mode));
                if (REMINDER_START.equals(mode) && !hasStart.isSelected()) {
                    hasStart.setSelected(true);
                    hasPlan.setSelected(true);
                } else if (REMINDER_DEADLINE.equals(mode) && !hasDue.isSelected()) {
                    hasDue.setSelected(true);
                }
            });
            return Ui.scroll(form);
        }

        private void populate(List<Subject> subjects, List<SubjectTopic> topics, List<Task> allTasks) {
            this.allTopics = topics == null ? new java.util.ArrayList<SubjectTopic>() : topics;
            this.allTasks = allTasks == null ? new java.util.ArrayList<Task>() : allTasks;
            subject.removeAllItems();
            subject.addItem(new DialogControls.Item(null, "None"));
            if (subjects != null) {
                for (Subject item : subjects) {
                    subject.addItem(new DialogControls.Item(item.getId(), item.getName()));
                }
            }
            hasPlan.setSelected(false);
            DialogControls.setDate(planDate, LocalDate.now());
            hasStart.setSelected(false);
            DialogControls.setTime(startTime, LocalTime.of(9, 0));
            hasDue.setSelected(false);
            DialogControls.setDateTime(dueDate, dueTime, LocalDate.now().plusDays(1).atTime(17, 0));
            reminderMode.setSelectedItem(REMINDER_NONE);
            reminderLead.setValue(Integer.valueOf(defaultLead()));
            reminderLead.setEnabled(false);
            hasEstimate.setSelected(false);
            estimateMinutes.setValue(Integer.valueOf(30));
            estimateMinutes.setEnabled(false);
            hasActual.setSelected(false);
            actualMinutes.setValue(Integer.valueOf(0));
            actualMinutes.setEnabled(false);
            recurrence.setSelectedItem(RecurrenceType.NONE);
            interval.setValue(Integer.valueOf(1));
            hasRecurrenceEnd.setSelected(false);
            for (JCheckBox day : weekdays) {
                day.setSelected(false);
                day.setEnabled(false);
            }
            reloadTopics(source == null ? null : source.getTopicId());
            populateParentAndDeps(source);
            if (source == null) {
                return;
            }
            title.setText(source.getTitle());
            DialogControls.selectId(subject, source.getSubjectId());
            reloadTopics(source.getTopicId());
            description.setText(source.getDescription());
            notes.setText(source.getNotes());
            hasPlan.setSelected(source.getPlanDate() != null);
            if (source.getPlanDate() != null) {
                DialogControls.setDate(planDate, source.getPlanDate());
            }
            hasStart.setSelected(source.getStartAt() != null);
            if (source.getStartAt() != null) {
                DialogControls.setTime(startTime, source.getStartAt().toLocalTime());
            }
            hasDue.setSelected(source.getDueAt() != null);
            if (source.getDueAt() != null) {
                DialogControls.setDateTime(dueDate, dueTime, source.getDueAt());
            }
            populateReminder(source);
            priority.setSelectedItem(source.getPriority());
            status.setSelectedItem(source.getStatus());
            hasEstimate.setSelected(source.getEstimatedMinutes() != null);
            if (source.getEstimatedMinutes() != null) {
                estimateMinutes.setValue(source.getEstimatedMinutes());
            }
            estimateMinutes.setEnabled(hasEstimate.isSelected());
            hasActual.setSelected(source.getActualMinutes() != null);
            if (source.getActualMinutes() != null) {
                actualMinutes.setValue(source.getActualMinutes());
            }
            actualMinutes.setEnabled(hasActual.isSelected());
            recurrence.setSelectedItem(source.getRecurrence());
            interval.setValue(Integer.valueOf(source.getInterval()));
            String[] parts = source.getCustomDays().split(",");
            for (String part : parts) {
                try {
                    int day = Integer.parseInt(part.trim());
                    if (day >= 1 && day <= 7) {
                        weekdays[day - 1].setSelected(true);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            boolean custom = source.getRecurrence() == RecurrenceType.CUSTOM;
            for (JCheckBox day : weekdays) {
                day.setEnabled(custom);
            }
            hasRecurrenceEnd.setSelected(source.getRecurrenceEnd() != null);
            if (source.getRecurrenceEnd() != null) {
                DialogControls.setDate(recurrenceEnd, source.getRecurrenceEnd());
            }
            tagPicker.setSelected(source.getTags());
        }

        private void reloadTopics(Integer selectedTopicId) {
            Integer subjectId = DialogControls.selectedId(subject);
            Object keep = selectedTopicId;
            topic.removeAllItems();
            topic.addItem(new DialogControls.Item(null, "None"));
            for (SubjectTopic t : allTopics) {
                if (subjectId == null || t.getSubjectId() == subjectId.intValue()) {
                    String prefix = t.getKind() == null ? "" : (t.getKind().displayName() + ": ");
                    topic.addItem(new DialogControls.Item(Integer.valueOf(t.getId()), prefix + t.getName()));
                }
            }
            DialogControls.selectId(topic, keep == null ? null : (Integer) keep);
        }

        private void presetParent(Task template) {
            if (template == null) return;
            DialogControls.selectId(subject, template.getSubjectId());
            reloadTopics(template.getTopicId());
            DialogControls.selectId(parentTask, template.getParentTaskId());
            if (template.getPriority() != null) priority.setSelectedItem(template.getPriority());
        }

        private void populateParentAndDeps(Task source) {
            parentTask.removeAllItems();
            parentTask.addItem(new DialogControls.Item(null, "None (top-level task)"));
            depsPanel.removeAll();
            depChecks.clear();
            int selfId = source == null ? 0 : source.getId();
            java.util.Set<Integer> depIds = new java.util.HashSet<Integer>();
            if (source != null) depIds.addAll(source.getDependencyIds());
            for (Task t : allTasks) {
                if (selfId != 0 && t.getId() == selfId) continue;
                String label = t.getTitle();
                if (t.getSubjectName() != null && !t.getSubjectName().isEmpty()) label = t.getSubjectName() + " / " + label;
                if (t.getParentTaskId() == null) {
                    parentTask.addItem(new DialogControls.Item(Integer.valueOf(t.getId()), label));
                }
                JCheckBox cb = new JCheckBox(label);
                cb.setOpaque(false);
                cb.putClientProperty("taskId", Integer.valueOf(t.getId()));
                cb.setSelected(depIds.contains(Integer.valueOf(t.getId())));
                depChecks.add(cb);
                depsPanel.add(cb);
            }
            if (source != null) DialogControls.selectId(parentTask, source.getParentTaskId());
            depsPanel.revalidate();
            depsPanel.repaint();
        }
        private void populateReminder(Task task) {
            Integer lead = task.getReminderLeadMinutes();
            ReminderReference reference = task.getReminderReference();
            if (lead == null && task.getRemindBeforeMinutes() != null && task.getDueAt() != null) {
                lead = task.getRemindBeforeMinutes();
                reference = ReminderReference.DEADLINE;
            }
            if (lead == null) {
                reminderMode.setSelectedItem(REMINDER_NONE);
            } else if (reference == ReminderReference.START && task.getStartAt() != null) {
                reminderMode.setSelectedItem(REMINDER_START);
                reminderLead.setValue(lead);
            } else if (task.getDueAt() != null) {
                reminderMode.setSelectedItem(REMINDER_DEADLINE);
                reminderLead.setValue(lead);
            } else {
                reminderMode.setSelectedItem(REMINDER_NONE);
            }
            reminderLead.setEnabled(!REMINDER_NONE.equals(selectedReminderMode()));
        }

        private int defaultLead() {
            if (reminders != null) {
                try {
                    return reminders.leadMinutes();
                } catch (RuntimeException ignored) {
                }
            }
            return 60;
        }

        private String selectedReminderMode() {
            Object value = reminderMode.getSelectedItem();
            return value == null ? REMINDER_NONE : value.toString();
        }

        @Override protected boolean save() {
            String value = title.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a title for the task.");
                return false;
            }
            LocalDate plan = hasPlan.isSelected() ? DialogControls.dateValue(planDate) : null;
            LocalDateTime start = null;
            if (hasStart.isSelected()) {
                if (plan == null) {
                    Dialogs.error(this, "Please choose a plan date for the start time.");
                    return false;
                }
                start = plan.atTime(DialogControls.timeValue(startTime));
            }
            LocalDateTime due = hasDue.isSelected() ? DialogControls.dateTimeValue(dueDate, dueTime) : null;
            LocalDate recurrenceEndValue = hasRecurrenceEnd.isSelected()
                    ? DialogControls.dateValue(recurrenceEnd) : null;
            if (due != null && recurrenceEndValue != null && recurrenceEndValue.isBefore(due.toLocalDate())) {
                Dialogs.error(this, "Recurrence end date cannot be before the deadline.");
                return false;
            }
            String mode = selectedReminderMode();
            Integer lead = null;
            ReminderReference reference = ReminderReference.DEADLINE;
            if (REMINDER_START.equals(mode)) {
                if (start == null) {
                    Dialogs.error(this, "Start reminders require a start time.");
                    return false;
                }
                lead = (Integer) reminderLead.getValue();
                reference = ReminderReference.START;
            } else if (REMINDER_DEADLINE.equals(mode)) {
                if (due == null) {
                    Dialogs.error(this, "Deadline reminders require a deadline.");
                    return false;
                }
                lead = (Integer) reminderLead.getValue();
                reference = ReminderReference.DEADLINE;
            }
            Task task = new Task();
            if (source != null) {
                task.setId(source.getId());
                task.setCreatedAt(source.getCreatedAt());
                task.setCompletedAt(source.getCompletedAt());
                task.setUpdatedAt(source.getUpdatedAt());
                task.setSubjectName(source.getSubjectName());
                task.setSortOrder(source.getSortOrder());
                task.setParentTaskId(source.getParentTaskId());
                task.getDependencyIds().addAll(source.getDependencyIds());
            }
            task.setTitle(value);
            task.setSubjectId(DialogControls.selectedId(subject));
            task.setTopicId(DialogControls.selectedId(topic));
            task.setDescription(description.getText());
            task.setNotes(notes.getText());
            task.setPlanDate(plan);
            task.setStartAt(start);
            task.setDueAt(due);
            task.setReminderLeadMinutes(lead);
            task.setReminderReference(reference);
            task.setRemindBeforeMinutes(reference == ReminderReference.DEADLINE && lead != null && due != null
                    ? lead : null);
            task.setPriority(priority.getItemAt(priority.getSelectedIndex()));
            task.setStatus(status.getItemAt(status.getSelectedIndex()));
            task.setRecurrence(recurrence.getItemAt(recurrence.getSelectedIndex()));
            task.setInterval(((Integer) interval.getValue()).intValue());
            StringBuilder days = new StringBuilder();
            for (int i = 0; i < weekdays.length; i++) {
                if (weekdays[i].isSelected()) {
                    if (days.length() > 0) {
                        days.append(',');
                    }
                    days.append(i + 1);
                }
            }
            task.setCustomDays(days.toString());
            task.setRecurrenceEnd(recurrenceEndValue);
            task.setEstimatedMinutes(hasEstimate.isSelected() ? (Integer) estimateMinutes.getValue() : null);
            task.setActualMinutes(hasActual.isSelected() ? (Integer) actualMinutes.getValue() : null);
            task.getTagIds().addAll(tagPicker.selectedIds());
            task.setParentTaskId(DialogControls.selectedId(parentTask));
            task.getDependencyIds().clear();
            for (JCheckBox cb : depChecks) {
                if (cb.isSelected()) {
                    Object v = cb.getClientProperty("taskId");
                    if (v instanceof Integer) task.getDependencyIds().add((Integer) v);
                }
            }
            result = task;
            return true;
        }
    }
}
