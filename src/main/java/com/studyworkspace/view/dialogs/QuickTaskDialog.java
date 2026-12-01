package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JTextField;

import com.studyworkspace.model.Priority;
import com.studyworkspace.model.Task;
import com.studyworkspace.view.components.Ui;

public final class QuickTaskDialog {
    private QuickTaskDialog() {
    }

    public static Task open(Component parent, boolean deadline) {
        QuickTaskForm form = new QuickTaskForm(parent, deadline);
        return form.showDialog() ? form.result : null;
    }

    private static final class QuickTaskForm extends FormDialog {
        private final boolean deadline;
        private Task result;
        private JTextField title;
        private JSpinner dueDate;
        private JSpinner dueTime;
        private javax.swing.JComboBox<Priority> priority;

        private QuickTaskForm(Component parent, boolean deadline) {
            super(parent, deadline ? "New deadline" : "New task", 440, 260);
            this.deadline = deadline;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            title = new JTextField();
            form.addField(deadline ? "Deadline *" : "Task title *", title);
            dueDate = DialogControls.dateSpinner(LocalDate.now().plusDays(deadline ? 1 : 0));
            dueTime = DialogControls.timeSpinner(LocalTime.of(17, 0));
            form.addField("Due", DialogControls.row(dueDate, dueTime));
            priority = DialogControls.enumCombo(Priority.class,
                    deadline ? Priority.HIGH : Priority.MEDIUM);
            form.addField("Priority", priority);
            return Ui.scroll(form);
        }

        @Override protected boolean save() {
            String value = title.getText() == null ? "" : title.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, deadline ? "Please enter a deadline title." : "Please enter a task title.");
                return false;
            }
            LocalDateTime due = DialogControls.dateTimeValue(dueDate, dueTime);
            Task task = new Task();
            task.setTitle(value);
            task.setDueAt(due);
            task.setPriority(priority.getItemAt(priority.getSelectedIndex()));
            result = task;
            return true;
        }
    }
}
