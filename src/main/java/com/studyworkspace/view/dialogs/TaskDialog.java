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
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.SubjectRepository;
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
        java.util.List<Subject> subjects;
        try {
            subjects = new SubjectRepository().findAll();
        } catch (RuntimeException e) {
            subjects = java.util.Collections.emptyList();
        }
        TaskForm form = new TaskForm(parent, source, tags, reminders);
        form.initialize();
        form.populate(subjects);
        return form.showDialog() ? form.result : null;
    }

    private static final class TaskForm extends FormDialog {
        private final Task source;
        private final ReminderService reminders;
        private Task result;
        private JTextField title;
        private JComboBox<DialogControls.Item> subject;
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
        private JComboBox<RecurrenceType> recurrence;
        private JSpinner interval;
        private JCheckBox[] weekdays;
        private JCheckBox hasRecurrenceEnd;
        private JSpinner recurrenceEnd;
        private TagPicker tagPicker;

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

        private void populate(List<Subject> subjects) {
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
            recurrence.setSelectedItem(RecurrenceType.NONE);
            interval.setValue(Integer.valueOf(1));
            hasRecurrenceEnd.setSelected(false);
            for (JCheckBox day : weekdays) {
                day.setSelected(false);
                day.setEnabled(false);
            }
            if (source == null) {
                return;
            }
            title.setText(source.getTitle());
            DialogControls.selectId(subject, source.getSubjectId());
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
            }
            task.setTitle(value);
            task.setSubjectId(DialogControls.selectedId(subject));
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
            task.getTagIds().addAll(tagPicker.selectedIds());
            result = task;
            return true;
        }
    }
}
