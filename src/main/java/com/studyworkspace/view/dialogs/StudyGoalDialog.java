package com.studyworkspace.view.dialogs;

import java.awt.Component;

import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import com.studyworkspace.view.components.Ui;

public final class StudyGoalDialog {
    private StudyGoalDialog() {
    }

    public static GoalValues open(Component parent, int dailyMinutes, int weeklyMinutes, int taskGoal) {
        GoalForm form = new GoalForm(parent, dailyMinutes, weeklyMinutes, taskGoal);
        return form.showDialog() ? form.result : null;
    }

    public static final class GoalValues {
        private final int dailyMinutes;
        private final int weeklyMinutes;
        private final int taskGoal;

        private GoalValues(int dailyMinutes, int weeklyMinutes, int taskGoal) {
            this.dailyMinutes = dailyMinutes;
            this.weeklyMinutes = weeklyMinutes;
            this.taskGoal = taskGoal;
        }

        public int getDailyMinutes() { return dailyMinutes; }
        public int getWeeklyMinutes() { return weeklyMinutes; }
        public int getTaskGoal() { return taskGoal; }
    }

    private static final class GoalForm extends FormDialog {
        private GoalValues result;
        private final JSpinner dailyMinutes;
        private final JSpinner weeklyMinutes;
        private final JSpinner taskGoal;

        private GoalForm(Component parent, int daily, int weekly, int tasks) {
            super(parent, "Study goals", 420, 280);
            dailyMinutes = new JSpinner(new SpinnerNumberModel(daily, 10, 960, 10));
            weeklyMinutes = new JSpinner(new SpinnerNumberModel(weekly, 50, 6720, 30));
            taskGoal = new JSpinner(new SpinnerNumberModel(tasks, 1, 50, 1));
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            form.addField("Daily focus (minutes)", dailyMinutes);
            form.addField("Weekly focus (minutes)", weeklyMinutes);
            form.addField("Tasks per day", taskGoal);
            return Ui.scroll(form);
        }

        @Override protected boolean save() {
            result = new GoalValues(((Integer) dailyMinutes.getValue()).intValue(),
                    ((Integer) weeklyMinutes.getValue()).intValue(),
                    ((Integer) taskGoal.getValue()).intValue());
            return true;
        }
    }
}
