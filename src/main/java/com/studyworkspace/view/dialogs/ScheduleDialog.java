package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.awt.event.ActionEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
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
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.TimetablePeriod;
import com.studyworkspace.repository.SubjectRepository;
import com.studyworkspace.view.components.Ui;

public final class ScheduleDialog {
    private ScheduleDialog() {
    }

    public static Schedule open(Component parent, Schedule source, LocalDate initialDate) {
        return open(parent, source, initialDate, null, Collections.<TimetablePeriod>emptyList());
    }

    public static Schedule open(Component parent, Schedule source, LocalDate initialDate,
                                Integer timetableId, List<TimetablePeriod> periods) {
        List<Subject> subjects;
        try {
            subjects = new SubjectRepository().findAll();
        } catch (RuntimeException e) {
            subjects = Collections.emptyList();
        }
        ScheduleForm form = new ScheduleForm(parent, source, initialDate, timetableId, periods);
        form.initialize();
        form.populate(subjects);
        return form.showDialog() ? form.result : null;
    }

    private static final class ScheduleForm extends FormDialog {
        private final Schedule source;
        private final LocalDate initialDate;
        private final Integer defaultTimetableId;
        private final List<TimetablePeriod> periods;
        private Schedule result;
        private JTextField title;
        private JComboBox<DialogControls.Item> subject;
        private JTextField room;
        private JTextField teacher;
        private JComboBox<PeriodOption> period;
        private JTextArea description;
        private JTextArea notes;
        private JSpinner startDate;
        private JSpinner startTime;
        private JSpinner endDate;
        private JSpinner endTime;
        private JComboBox<DialogControls.ColorOption> color;
        private JComboBox<Priority> priority;
        private JComboBox<ScheduleStatus> status;
        private JComboBox<RecurrenceType> recurrence;
        private JSpinner interval;
        private JCheckBox[] weekdays;
        private JCheckBox hasRecurrenceEnd;
        private JSpinner recurrenceEnd;

        private ScheduleForm(Component parent, Schedule source, LocalDate initialDate,
                             Integer timetableId, List<TimetablePeriod> periods) {
            super(parent, source == null ? "New schedule" : "Edit schedule", 580, 720);
            this.source = source;
            this.initialDate = initialDate;
            this.defaultTimetableId = timetableId;
            this.periods = periods == null
                    ? Collections.<TimetablePeriod>emptyList() : new java.util.ArrayList<TimetablePeriod>(periods);
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            title = new JTextField();
            form.addField("Title *", title);

            subject = new JComboBox<DialogControls.Item>();
            subject.addItem(new DialogControls.Item(null, "None"));
            form.addField("Subject", subject);

            room = new JTextField();
            teacher = new JTextField();
            form.addField("Room", room);
            form.addField("Teacher", teacher);

            period = new JComboBox<PeriodOption>();
            period.addActionListener((ActionEvent e) -> applyPeriodPreset());
            form.addField("Period", period);

            description = DialogControls.area("", 3);
            form.addField("Description", Ui.scroll(description));

            startDate = DialogControls.dateSpinner(LocalDate.now());
            startTime = DialogControls.timeSpinner(LocalTime.of(8, 0));
            form.addField("Start", DialogControls.row(startDate, startTime));

            endDate = DialogControls.dateSpinner(LocalDate.now());
            endTime = DialogControls.timeSpinner(LocalTime.of(9, 30));
            form.addField("End", DialogControls.row(endDate, endTime));

            color = DialogControls.colorCombo("#6366F1");
            form.addField("Color", DialogControls.row(color));

            priority = DialogControls.enumCombo(Priority.class, Priority.MEDIUM);
            status = DialogControls.enumCombo(ScheduleStatus.class, ScheduleStatus.UPCOMING);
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
            recurrence.addActionListener((ActionEvent e) -> {
                boolean custom = recurrence.getSelectedItem() == RecurrenceType.CUSTOM;
                for (JCheckBox day : weekdays) {
                    day.setEnabled(custom);
                }
            });

            hasRecurrenceEnd = new JCheckBox("Ends on");
            recurrenceEnd = DialogControls.dateSpinner(LocalDate.now().plusMonths(1));
            form.addField("Recurrence end", DialogControls.row(hasRecurrenceEnd, recurrenceEnd));

            notes = DialogControls.area("", 4);
            form.addField("Notes", Ui.scroll(notes));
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
            populatePeriods();
            hasRecurrenceEnd.setSelected(false);
            if (source == null) {
                LocalDate date = initialDate == null ? LocalDate.now() : initialDate;
                DialogControls.setDateTime(startDate, startTime, date.atTime(8, 0));
                DialogControls.setDateTime(endDate, endTime, date.atTime(9, 30));
                return;
            }
            title.setText(source.getTitle());
            DialogControls.selectId(subject, source.getSubjectId());
            room.setText(source.getRoom());
            teacher.setText(source.getTeacher());
            description.setText(source.getDescription());
            notes.setText(source.getNotes());
            DialogControls.setDateTime(startDate, startTime, source.getStart() == null
                    ? LocalDate.now().atTime(8, 0) : source.getStart());
            DialogControls.setDateTime(endDate, endTime, source.getEnd() == null
                    ? DialogControls.dateTimeValue(startDate, startTime).plusMinutes(90) : source.getEnd());
            DialogControls.selectColor(color, source.getColor());
            priority.setSelectedItem(source.getPriority());
            status.setSelectedItem(source.getStatus());
            recurrence.setSelectedItem(source.getRecurrence());
            interval.setValue(source.getInterval());
            String[] parts = source.getCustomDays() == null ? new String[0] : source.getCustomDays().split(",");
            for (String part : parts) {
                try {
                    int day = Integer.parseInt(part.trim());
                    if (day >= 1 && day <= 7) {
                        weekdays[day - 1].setSelected(true);
                    }
                } catch (NumberFormatException ignored) {
                    weekdays[0].setSelected(false);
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
        }

        private void populatePeriods() {
            period.removeAllItems();
            period.addItem(new PeriodOption(null));
            for (TimetablePeriod item : periods) {
                period.addItem(new PeriodOption(item));
            }
            period.setSelectedIndex(0);
            if (source != null && source.getPeriodStart() != null) {
                for (int i = 0; i < period.getItemCount(); i++) {
                    PeriodOption option = period.getItemAt(i);
                    if (option.period != null && option.period.getPosition() == source.getPeriodStart().intValue()) {
                        period.setSelectedIndex(i);
                        break;
                    }
                }
            }
        }

        private void applyPeriodPreset() {
            PeriodOption option = (PeriodOption) period.getSelectedItem();
            if (option == null || option.period == null || option.period.getStartTime() == null) {
                return;
            }
            DialogControls.setTime(startTime, option.period.getStartTime());
            if (option.period.getEndTime() != null) {
                DialogControls.setTime(endTime, option.period.getEndTime());
            }
            if (!DialogControls.dateValue(endDate).isAfter(DialogControls.dateValue(startDate))) {
                DialogControls.setDate(endDate, DialogControls.dateValue(startDate));
            }
        }

        @Override protected boolean save() {
            String value = title.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a title for the schedule.");
                return false;
            }
            LocalDateTime start = DialogControls.dateTimeValue(startDate, startTime);
            LocalDateTime end = DialogControls.dateTimeValue(endDate, endTime);
            if (!end.isAfter(start)) {
                Dialogs.error(this, "The end time must be after the start time.");
                return false;
            }
            Schedule schedule = new Schedule();
            if (source != null) {
                schedule.setId(source.getId());
                schedule.setCreatedAt(source.getCreatedAt());
                schedule.setUpdatedAt(source.getUpdatedAt());
                schedule.setSubjectName(source.getSubjectName());
            }
            schedule.setTitle(value);
            schedule.setSubjectId(DialogControls.selectedId(subject));
            schedule.setRoom(room.getText());
            schedule.setTeacher(teacher.getText());
            schedule.setDescription(description.getText());
            schedule.setNotes(notes.getText());
            schedule.setStart(start);
            schedule.setEnd(end);
            schedule.setColor(DialogControls.colorValue(color));
            schedule.setPriority(priority.getItemAt(priority.getSelectedIndex()));
            schedule.setStatus(status.getItemAt(status.getSelectedIndex()));
            schedule.setRecurrence(recurrence.getItemAt(recurrence.getSelectedIndex()));
            schedule.setInterval(((Integer) interval.getValue()).intValue());
            StringBuilder days = new StringBuilder();
            for (int i = 0; i < weekdays.length; i++) {
                if (weekdays[i].isSelected()) {
                    if (days.length() > 0) {
                        days.append(",");
                    }
                    days.append(i + 1);
                }
            }
            schedule.setCustomDays(days.toString());
            schedule.setRecurrenceEnd(hasRecurrenceEnd.isSelected() ? DialogControls.dateValue(recurrenceEnd) : null);
            Integer timetableId = source != null && source.getTimetableId() != null
                    ? source.getTimetableId() : defaultTimetableId;
            schedule.setTimetableId(timetableId);
            PeriodOption option = (PeriodOption) period.getSelectedItem();
            if (!periods.isEmpty()) {
                if (option != null && option.period != null) {
                    schedule.setPeriodStart(option.period.getPosition());
                    schedule.setPeriodEnd(option.period.getPosition());
                } else {
                    schedule.setPeriodStart(null);
                    schedule.setPeriodEnd(null);
                }
            } else if (source != null) {
                schedule.setPeriodStart(source.getPeriodStart());
                schedule.setPeriodEnd(source.getPeriodEnd());
            }
            result = schedule;
            return true;
        }
    }

    private static final class PeriodOption {
        private final TimetablePeriod period;

        private PeriodOption(TimetablePeriod period) {
            this.period = period;
        }

        @Override public String toString() {
            if (period == null) {
                return "Custom time";
            }
            String label = period.getLabel().isEmpty() ? "Period " + period.getPosition() : period.getLabel();
            if (period.getStartTime() == null) {
                return label;
            }
            return label + " · " + period.getStartTime() + (period.getEndTime() == null
                    ? "" : " - " + period.getEndTime());
        }
    }
}
