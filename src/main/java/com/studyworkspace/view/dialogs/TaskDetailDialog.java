package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.Task;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.view.components.Ui;

public final class TaskDetailDialog {
    private TaskDetailDialog() {
    }

    public static DetailAction open(Component parent, Task task) {
        DetailDialog dialog = new DetailDialog(parent, task);
        dialog.setVisible(true);
        return dialog.result;
    }

    private static final class DetailDialog extends JDialog {
        private DetailAction result = DetailAction.CLOSE;

        private DetailDialog(Component parent, Task task) {
            super(SwingUtilities.getWindowAncestor(parent), "Task details", ModalityType.APPLICATION_MODAL);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getContentPane().setBackground(ThemeManager.surface());
            setLayout(new BorderLayout());

            FormPanel form = new FormPanel();
            form.addField("ID", new JLabel(String.valueOf(task.getId())));
            form.addField("Title", Ui.title(task.getTitle()));
            String subjectName = task.getSubjectName();
            form.addField("Subject", new JLabel(subjectName == null || subjectName.trim().isEmpty() ? "None" : subjectName));
            form.addField("Status", new JLabel(DialogControls.label(task.getStatus())));
            form.addField("Priority", new JLabel(DialogControls.label(task.getPriority())));
            form.addField("Plan date", new JLabel(planLabel(task)));
            form.addField("Start time", new JLabel(task.getStartAt() == null
                    ? "—" : DateUtils.format(task.getStartAt(), "HH:mm")));
            form.addField("Deadline", new JLabel(DateUtils.dueLabel(task.getDueAt())));
            form.addField("Parent task", new JLabel(task.getParentTaskId() == null ? "None" : "#" + task.getParentTaskId()));
            form.addField("Subtasks", new JLabel(String.valueOf(task.getChildCount())));
            form.addField("Depends on", new JLabel(task.getDependencyIds().isEmpty() ? "None" : task.getDependencyIds().toString()));
            form.addField("Reminder", new JLabel(reminderLabel(task)));
            form.addField("Repeat", new JLabel(repeatLabel(task)));
            form.addField("Created", new JLabel(timestamp(task.getCreatedAt())));
            form.addField("Completed", new JLabel(timestamp(task.getCompletedAt())));
            form.addField("Updated", new JLabel(timestamp(task.getUpdatedAt())));
            form.addField("Description", Ui.scroll(DialogControls.readOnly(task.getDescription(), 3)));
            form.addField("Notes", Ui.scroll(DialogControls.readOnly(task.getNotes(), 4)));
            form.addSpacing();

            JLabel header = Ui.title("Task details");
            header.setBorder(new EmptyBorder(18, 22, 0, 22));
            add(header, BorderLayout.NORTH);
            add(Ui.scroll(form), BorderLayout.CENTER);
            add(buildButtons(), BorderLayout.SOUTH);
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
            getRootPane().getActionMap().put("close", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { dispose(); }
            });
            setSize(560, 620);
            setMinimumSize(new Dimension(480, 420));
            setLocationRelativeTo(SwingUtilities.getWindowAncestor(parent));
        }

        private String planLabel(Task task) {
            return task.getPlanDate() == null ? "Unplanned"
                    : DateUtils.friendlyDate(task.getPlanDate());
        }

        private String reminderLabel(Task task) {
            Integer lead = task.getReminderLeadMinutes();
            if (lead == null && task.getRemindBeforeMinutes() != null && task.getDueAt() != null) {
                lead = task.getRemindBeforeMinutes();
                return lead + " min before deadline";
            }
            if (lead == null) {
                return "None";
            }
            if (task.getReminderReference() == com.studyworkspace.model.ReminderReference.START
                    && task.getStartAt() != null) {
                return lead + " min before start";
            }
            return task.getDueAt() == null ? "None" : lead + " min before deadline";
        }

        private String repeatLabel(Task task) {
            if (task.getRecurrence() == RecurrenceType.NONE) {
                return DialogControls.label(task.getRecurrence());
            }
            String text = DialogControls.label(task.getRecurrence()) + " · every " + task.getInterval();
            if (task.getRecurrenceEnd() != null) {
                text += " · until " + DateUtils.format(task.getRecurrenceEnd(), AppConfig.getDateFormat());
            }
            return text;
        }

        private String timestamp(java.time.LocalDateTime value) {
            return value == null ? "—" : DateUtils.format(value, AppConfig.getDateFormat() + " HH:mm");
        }

        private JPanel buildButtons() {
            JPanel buttons = new JPanel(new java.awt.GridLayout(1, 5, 8, 0));
            buttons.setOpaque(false);
            buttons.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.border()),
                    new EmptyBorder(12, 16, 12, 16)));
            buttons.add(actionButton("Edit", DetailAction.EDIT, true));
            buttons.add(actionButton("Add subtask", DetailAction.ADD_SUBTASK, false));
            buttons.add(actionButton("Toggle complete", DetailAction.TOGGLE_COMPLETE, false));
            buttons.add(actionButton("Delete", DetailAction.DELETE, false));
            buttons.add(actionButton("Close", DetailAction.CLOSE, false));
            return buttons;
        }

        private JButton actionButton(String text, DetailAction action, boolean primary) {
            JButton button = primary ? Ui.primary(text, null) : Ui.ghost(text, null);
            button.addActionListener((ActionEvent e) -> {
                result = action;
                dispose();
            });
            return button;
        }
    }
}
