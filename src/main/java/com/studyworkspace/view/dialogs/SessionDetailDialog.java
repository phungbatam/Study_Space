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
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.model.SessionReflection;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.view.components.Ui;

public final class SessionDetailDialog {
    private SessionDetailDialog() { }

    public static void open(Component parent, AppContext context, StudySession session) {
        if (session == null || session.getId() <= 0) {
            Dialogs.error(parent, "Study session is not available.");
            return;
        }
        new DetailDialog(parent, context, session).showDialog();
    }

    private static final class DetailDialog extends javax.swing.JDialog {
        private final Component parent;
        private final AppContext context;
        private final StudySession session;
        private final JPanel reflectionPanel = new JPanel(new BorderLayout());
        private final JButton reflectionButton = Ui.primary("Add reflection", null);

        DetailDialog(Component parent, AppContext context, StudySession session) {
            super(javax.swing.SwingUtilities.getWindowAncestor(parent), "Study Session Details", ModalityType.APPLICATION_MODAL);
            this.parent = parent;
            this.context = context;
            this.session = session;
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getContentPane().setBackground(com.studyworkspace.app.ThemeManager.surface());
            setLayout(new BorderLayout());
            setSize(720, 620);
            setMinimumSize(new Dimension(560, 420));
            add(buildContent(), BorderLayout.CENTER);
            add(buildButtons(), BorderLayout.SOUTH);
            setLocationRelativeTo(getOwner());
        }

        void showDialog() {
            loadReflection();
            setVisible(true);
        }

        private JComponent buildContent() {
            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setOpaque(false);
            root.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));

            JPanel meta = new JPanel(new GridBagLayout());
            meta.setOpaque(false);
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(4,4,4,4);
            c.anchor = GridBagConstraints.WEST;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.weightx = 1;
            int row = 0;
            addRow(meta, c, row++, "Subject", value(session.getSubjectName(), "No subject"));
            addRow(meta, c, row++, "Topic", value(session.getTopicName(), "No topic"));
            addRow(meta, c, row++, "Date", session.getStart() == null ? "Unknown" : DateUtils.format(session.getStart(), "dd/MM/yyyy HH:mm"));
            addRow(meta, c, row++, "Actual duration", DateUtils.duration(session.getDurationMinutes()));
            addRow(meta, c, row++, "Planned duration", session.getPlannedDurationMinutes() == null ? "Not set" : DateUtils.duration(session.getPlannedDurationMinutes()));
            addRow(meta, c, row++, "Planned vs actual", plannedVsActual());
            addRow(meta, c, row++, "Source", source());
            addRow(meta, c, row++, "Notes", value(session.getNotes(), "No notes"));
            root.add(meta, BorderLayout.NORTH);

            reflectionPanel.setOpaque(false);
            reflectionPanel.setBorder(BorderFactory.createTitledBorder("Reflection"));
            root.add(Ui.scroll(reflectionPanel), BorderLayout.CENTER);
            return root;
        }

        private JPanel buildButtons() {
            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            left.setOpaque(false);
            JButton openSubject = Ui.ghost("Open subject", null);
            openSubject.setEnabled(session.getSubjectId() != null);
            openSubject.addActionListener(e -> openSubject());
            JButton openTopic = Ui.ghost("Open topic", null);
            openTopic.setEnabled(session.getSubjectId() != null && session.getTopicId() != null);
            openTopic.addActionListener(e -> openTopic());
            left.add(openSubject);
            left.add(openTopic);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            right.setOpaque(false);
            reflectionButton.addActionListener(e -> editReflection());
            JButton close = Ui.ghost("Close", null);
            close.addActionListener(e -> dispose());
            right.add(reflectionButton);
            right.add(close);

            JPanel bar = new JPanel(new BorderLayout());
            bar.setOpaque(false);
            bar.setBorder(BorderFactory.createMatteBorder(1,0,0,0, com.studyworkspace.app.ThemeManager.border()));
            bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1,0,0,0, com.studyworkspace.app.ThemeManager.border()), BorderFactory.createEmptyBorder(10,10,10,10)));
            bar.add(left, BorderLayout.WEST);
            bar.add(right, BorderLayout.EAST);
            return bar;
        }

        private void openSubject() {
            java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(this);
            if (w instanceof com.studyworkspace.view.MainFrame && session.getSubjectId() != null) {
                dispose();
                ((com.studyworkspace.view.MainFrame) w).openSubjectDetail(context.getSubjectService().findById(session.getSubjectId()));
            }
        }

        private void openTopic() {
            java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(this);
            if (w instanceof com.studyworkspace.view.MainFrame && session.getSubjectId() != null && session.getTopicId() != null) {
                dispose();
                ((com.studyworkspace.view.MainFrame) w).openSubjectTopic(session.getSubjectId().intValue(), session.getTopicId());
            }
        }

        private void loadReflection() {
            reflectionPanel.removeAll();
            SessionReflection r = null;
            try { r = context.getSessionReflectionService().findByStudySessionId(session.getId()); }
            catch (RuntimeException ignored) { }
            if (r == null) {
                reflectionButton.setText("Add reflection");
                reflectionPanel.add(Ui.muted("No reflection."), BorderLayout.NORTH);
            } else {
                reflectionButton.setText("Edit reflection");
                JPanel body = new JPanel(new GridBagLayout());
                body.setOpaque(false);
                GridBagConstraints c = new GridBagConstraints();
                c.insets = new Insets(4,4,4,4);
                c.anchor = GridBagConstraints.NORTHWEST;
                c.fill = GridBagConstraints.HORIZONTAL;
                c.weightx = 1;
                int row = 0;
                addRow(body, c, row++, "Studied content", value(r.getStudiedContent(), "-"));
                addRow(body, c, row++, "Accomplishments", value(r.getAccomplishments(), "-"));
                addRow(body, c, row++, "Difficulties", value(r.getDifficulties(), "-"));
                addRow(body, c, row++, "Next steps", value(r.getNextSteps(), "-"));
                addRow(body, c, row++, "Additional notes", value(r.getAdditionalNotes(), "-"));
                addRow(body, c, row++, "Concentration", rating(r.getConcentrationRating()));
                addRow(body, c, row++, "Productivity", rating(r.getProductivityRating()));
                addRow(body, c, row++, "Difficulty", rating(r.getDifficultyRating()));
                addRow(body, c, row++, "Objective completed", objective(r.getObjectiveCompleted()));
                reflectionPanel.add(body, BorderLayout.NORTH);
            }
            reflectionPanel.revalidate();
            reflectionPanel.repaint();
        }

        private void editReflection() {
            try {
                SessionReflectionDialog.open(this, context, session);
                loadReflection();
            } catch (RuntimeException e) {
                Dialogs.error(this, "Unable to open reflection: " + (e.getMessage() == null ? "Unknown error" : e.getMessage()));
            }
        }

        private String plannedVsActual() {
            if (session.getPlannedDurationMinutes() == null) return "Not available";
            int diff = session.getDurationMinutes() - session.getPlannedDurationMinutes().intValue();
            String sign = diff > 0 ? "+" : "";
            return sign + diff + " min (actual - planned)";
        }

        private String source() {
            String n = session.getNotes() == null ? "" : session.getNotes().toLowerCase();
            if (n.contains("pomodoro")) return "Pomodoro/Focus";
            if (session.getScheduleId() != null) return "Schedule";
            return "Study session";
        }

        private static String rating(Integer v) { return v == null ? "Not set" : (v + " / 5"); }
        private static String objective(Boolean v) { return v == null ? "Not set" : (v.booleanValue() ? "Yes" : "No"); }
        private static String value(String v, String fallback) { return (v == null || v.trim().isEmpty()) ? fallback : v.trim(); }

        private static void addRow(JPanel panel, GridBagConstraints c, int row, String label, String value) {
            c.gridx = 0; c.gridy = row; c.weightx = 0; c.gridwidth = 1;
            panel.add(Ui.muted(label), c);
            c.gridx = 1; c.weightx = 1;
            JTextArea area = new JTextArea(value);
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            area.setEditable(false);
            area.setOpaque(false);
            area.setBorder(null);
            panel.add(area, c);
        }
    }
}
