package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.model.SessionReflection;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.utils.DateUtils;

public final class SessionReflectionDialog {
    private SessionReflectionDialog() { }

    public static boolean open(Component parent, AppContext context, StudySession session) {
        if (session == null || session.getId() <= 0) {
            Dialogs.error(parent, "Study session is not available for reflection.");
            return false;
        }
        Form form = new Form(parent, context, session);
        return form.showDialog();
    }

    private static final class Form extends FormDialog {
        private final AppContext context;
        private final StudySession session;
        private final JTextArea studiedContent = area();
        private final JTextArea accomplishments = area();
        private final JTextArea difficulties = area();
        private final JTextArea nextSteps = area();
        private final JTextArea additionalNotes = area();
        private final JComboBox<String> concentration = ratingBox();
        private final JComboBox<String> productivity = ratingBox();
        private final JComboBox<String> difficulty = ratingBox();
        private final JCheckBox objectiveCompleted = new JCheckBox("Completed objective");
        private final JCheckBox objectiveKnown = new JCheckBox("Set objective status");

        private Form(Component parent, AppContext context, StudySession session) {
            super(parent, "Session Reflection", 760, 680);
            this.context = context;
            this.session = session;
        }

        @Override
        protected JComponent buildContent() {
            SessionReflection existing = null;
            try { existing = context.getSessionReflectionService().findByStudySessionId(session.getId()); }
            catch (RuntimeException ignored) { }
            if (existing != null) {
                studiedContent.setText(existing.getStudiedContent());
                accomplishments.setText(existing.getAccomplishments());
                difficulties.setText(existing.getDifficulties());
                nextSteps.setText(existing.getNextSteps());
                additionalNotes.setText(existing.getAdditionalNotes());
                setRating(concentration, existing.getConcentrationRating());
                setRating(productivity, existing.getProductivityRating());
                setRating(difficulty, existing.getDifficultyRating());
                if (existing.getObjectiveCompleted() != null) {
                    objectiveKnown.setSelected(true);
                    objectiveCompleted.setSelected(existing.getObjectiveCompleted().booleanValue());
                }
            }
            objectiveCompleted.setEnabled(objectiveKnown.isSelected());
            objectiveKnown.addActionListener(e -> objectiveCompleted.setEnabled(objectiveKnown.isSelected()));

            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setOpaque(false);
            root.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));

            String subject = session.getSubjectName() == null || session.getSubjectName().trim().isEmpty() ? "No subject" : session.getSubjectName();
            String topic = session.getTopicName() == null || session.getTopicName().trim().isEmpty() ? "" : " / " + session.getTopicName();
            String when = session.getStart() == null ? "" : DateUtils.format(session.getStart(), "dd/MM/yyyy HH:mm");
            String plan = session.getPlannedDurationMinutes() == null ? "not set" : session.getPlannedDurationMinutes() + " min";
            JLabel meta = Ui.muted(subject + topic + "  •  " + when + "  •  Actual: " + DateUtils.duration(session.getDurationMinutes()) + "  •  Planned: " + plan);
            meta.setBorder(BorderFactory.createEmptyBorder(0,0,8,0));
            root.add(meta, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            form.setOpaque(false);
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(6, 6, 6, 6);
            c.fill = GridBagConstraints.BOTH;
            c.weightx = 1;
            int row = 0;
            addArea(form, c, row++, "Studied content", studiedContent);
            addArea(form, c, row++, "Accomplishments", accomplishments);
            addArea(form, c, row++, "Difficulties", difficulties);
            addArea(form, c, row++, "Next steps", nextSteps);
            addArea(form, c, row++, "Additional notes", additionalNotes);

            JPanel ratings = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
            ratings.setOpaque(false);
            ratings.add(labeled("Concentration", concentration));
            ratings.add(labeled("Productivity", productivity));
            ratings.add(labeled("Difficulty", difficulty));
            ratings.add(objectiveKnown);
            ratings.add(objectiveCompleted);
            c.gridx = 0; c.gridy = row; c.gridwidth = 2; c.weighty = 0;
            form.add(ratings, c);

            root.add(Ui.scroll(form), BorderLayout.CENTER);
            return root;
        }

        @Override
        protected String saveText() { return "Save reflection"; }

        @Override
        protected JButton extraButton() {
            JButton skip = Ui.ghost("Skip", null);
            skip.addActionListener(e -> dispose());
            return skip;
        }

        @Override
        protected boolean save() {
            SessionReflection reflection = new SessionReflection();
            reflection.setStudySessionId(session.getId());
            reflection.setStudiedContent(studiedContent.getText());
            reflection.setAccomplishments(accomplishments.getText());
            reflection.setDifficulties(difficulties.getText());
            reflection.setNextSteps(nextSteps.getText());
            reflection.setAdditionalNotes(additionalNotes.getText());
            reflection.setConcentrationRating(ratingValue(concentration));
            reflection.setProductivityRating(ratingValue(productivity));
            reflection.setDifficultyRating(ratingValue(difficulty));
            reflection.setObjectiveCompleted(objectiveKnown.isSelected() ? Boolean.valueOf(objectiveCompleted.isSelected()) : null);
            context.getSessionReflectionService().save(reflection);
            return true;
        }

        private static JTextArea area() {
            JTextArea a = new JTextArea(3, 24);
            a.setLineWrap(true);
            a.setWrapStyleWord(true);
            return a;
        }

        private static JComboBox<String> ratingBox() {
            JComboBox<String> box = new JComboBox<String>(new String[] { "Not set", "1", "2", "3", "4", "5" });
            box.setPreferredSize(new Dimension(90, 30));
            return box;
        }

        private static void setRating(JComboBox<String> box, Integer value) {
            if (value == null) { box.setSelectedIndex(0); return; }
            int n = Math.max(1, Math.min(5, value.intValue()));
            box.setSelectedItem(String.valueOf(n));
        }

        private static Integer ratingValue(JComboBox<String> box) {
            Object v = box.getSelectedItem();
            if (v == null) return null;
            String s = String.valueOf(v).trim();
            if (s.isEmpty() || "Not set".equalsIgnoreCase(s)) return null;
            try { int n = Integer.parseInt(s); return (n>=1 && n<=5) ? Integer.valueOf(n) : null; } catch (NumberFormatException e) { return null; }
        }

        private static JPanel labeled(String label, JComponent comp) {
            JPanel p = new JPanel(new BorderLayout(0,4));
            p.setOpaque(false);
            p.add(Ui.muted(label), BorderLayout.NORTH);
            p.add(comp, BorderLayout.CENTER);
            return p;
        }

        private static void addArea(JPanel form, GridBagConstraints c, int row, String label, JTextArea area) {
            c.gridx = 0; c.gridy = row; c.gridwidth = 1; c.weighty = 0; c.weightx = 0;
            form.add(Ui.muted(label), c);
            c.gridx = 1; c.weightx = 1; c.weighty = 0.2;
            JScrollPane sp = Ui.scroll(area);
            sp.setPreferredSize(new Dimension(400, 72));
            form.add(sp, c);
        }
    }
}
