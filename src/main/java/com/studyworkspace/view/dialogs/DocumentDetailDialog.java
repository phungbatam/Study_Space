package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.List;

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
import com.studyworkspace.model.Document;
import com.studyworkspace.model.Subject;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.view.components.Ui;

public final class DocumentDetailDialog {
    private DocumentDetailDialog() {
    }

    public static void open(Component parent, Document document, List<Subject> subjects) {
        DetailDialog dialog = new DetailDialog(parent, document, subjects);
        dialog.setVisible(true);
    }

    private static final class DetailDialog extends JDialog {
        private DetailDialog(Component parent, Document document, List<Subject> subjects) {
            super(SwingUtilities.getWindowAncestor(parent), "Document details", ModalityType.APPLICATION_MODAL);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getContentPane().setBackground(ThemeManager.surface());
            setLayout(new BorderLayout());

            FormPanel form = new FormPanel();
            form.addField("Name", Ui.title(document.getName()));
            form.addField("Format", new JLabel(document.getFormat() == null || document.getFormat().isEmpty()
                    ? "—" : document.getFormat()));
            form.addField("Size", new JLabel(DialogControls.humanSize(document.getFileSize())));
            form.addField("Storage mode", new JLabel(DialogControls.label(document.getStorageMode())));
            form.addField("Folder", new JLabel(document.getFolderName() == null ? "Unfiled" : document.getFolderName()));
            form.addField("Subject", new JLabel(subjectName(document, subjects)));
            form.addField("Added", new JLabel(timestamp(document.getAddedAt())));
            form.addField("Updated", new JLabel(timestamp(document.getUpdatedAt())));
            form.addField("Status", new JLabel(document.isMissing() ? "File missing" : "File available"));
            form.addField("Full path", Ui.scroll(DialogControls.readOnly(document.getFilePath(), 2)));
            form.addField("Notes", Ui.scroll(DialogControls.readOnly(document.getNotes(), 4)));
            form.addSpacing();

            JLabel header = Ui.title("Document details");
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

        private String subjectName(Document document, List<Subject> subjects) {
            if (document.getSubjectId() == null) {
                return "None";
            }
            if (subjects != null) {
                for (Subject subject : subjects) {
                    if (subject.getId() == document.getSubjectId().intValue()) {
                        return subject.getName();
                    }
                }
            }
            return document.getSubjectName() == null || document.getSubjectName().isEmpty()
                    ? "None" : document.getSubjectName();
        }

        private String timestamp(java.time.LocalDateTime value) {
            return value == null ? "—" : DateUtils.format(value, AppConfig.getDateFormat() + " HH:mm");
        }

        private JPanel buildButtons() {
            JPanel buttons = new JPanel(new BorderLayout());
            buttons.setOpaque(false);
            buttons.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.border()),
                    new EmptyBorder(12, 16, 12, 16)));
            JButton close = Ui.primary("Close", null);
            close.addActionListener((ActionEvent e) -> dispose());
            buttons.add(close, BorderLayout.EAST);
            getRootPane().setDefaultButton(close);
            return buttons;
        }
    }
}
