package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDateTime;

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
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.view.components.Ui;

public final class ScheduleDetailDialog {
    private ScheduleDetailDialog() {
    }

    public static DetailAction open(Component parent, ScheduleOccurrence occurrence) {
        DetailDialog dialog = new DetailDialog(parent, occurrence);
        dialog.setVisible(true);
        return dialog.result;
    }

    private static final class DetailDialog extends JDialog {
        private DetailAction result = DetailAction.CLOSE;

        private DetailDialog(Component parent, ScheduleOccurrence occurrence) {
            super(SwingUtilities.getWindowAncestor(parent), "Schedule details", ModalityType.APPLICATION_MODAL);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getContentPane().setBackground(ThemeManager.surface());
            setLayout(new BorderLayout());

            Schedule schedule = occurrence.getSchedule();
            FormPanel form = new FormPanel();
            form.addField("Title", Ui.title(occurrence.getTitle()));
            String subjectName = occurrence.getSubjectName();
            form.addField("Subject", new JLabel(subjectName == null || subjectName.trim().isEmpty() ? "None" : subjectName));
            LocalDateTime start = occurrence.getStart();
            LocalDateTime end = occurrence.getEnd();
            String when = start == null ? "" : DateUtils.format(start.toLocalDate(), AppConfig.getDateFormat());
            if (start != null && end != null) {
                when += "  ·  " + DateUtils.timeRange(start, end);
            }
            form.addField("Date & time", new JLabel(when));
            form.addField("Status", new JLabel(DialogControls.label(occurrence.getStatus())));
            form.addField("Priority", new JLabel(DialogControls.label(schedule.getPriority())));
            form.addField("Color", DialogControls.swatchLabel(schedule.getColor(), schedule.getColor()));
            form.addField("Recurrence", new JLabel(DialogControls.recurrenceSummary(schedule)));
            form.addField("Description", Ui.scroll(DialogControls.readOnly(schedule.getDescription(), 3)));
            form.addField("Notes", Ui.scroll(DialogControls.readOnly(occurrence.getNotes(), 3)));
            form.addSpacing();

            JLabel header = Ui.title("Schedule details");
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

        private JPanel buildButtons() {
            JPanel buttons = new JPanel(new java.awt.GridLayout(2, 4, 8, 8));
            buttons.setOpaque(false);
            buttons.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.border()),
                    new EmptyBorder(12, 16, 12, 16)));
            buttons.add(actionButton("Edit", DetailAction.EDIT, true));
            buttons.add(actionButton("Duplicate +1 day", DetailAction.DUPLICATE_OCCURRENCE, false));
            buttons.add(actionButton("Edit status/notes", DetailAction.EDIT_OCCURRENCE, false));
            buttons.add(actionButton("Toggle complete", DetailAction.TOGGLE_COMPLETE, false));
            buttons.add(actionButton("Delete occurrence", DetailAction.DELETE_OCCURRENCE, false));
            buttons.add(actionButton("Delete series", DetailAction.DELETE_SERIES, false));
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
