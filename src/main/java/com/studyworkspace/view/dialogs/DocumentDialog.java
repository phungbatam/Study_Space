package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.awt.event.ActionEvent;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import com.studyworkspace.model.Folder;
import com.studyworkspace.model.StorageMode;
import com.studyworkspace.model.Subject;
import com.studyworkspace.repository.FolderRepository;
import com.studyworkspace.service.TagService;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.components.TagPicker;
import com.studyworkspace.view.components.Ui;

public final class DocumentDialog {
    private DocumentDialog() {
    }

    public static DocumentRequest open(Component parent, Integer folderId, List<Subject> subjects, TagService tags) {
        List<Folder> folders;
        try {
            folders = new FolderRepository().findAll();
        } catch (RuntimeException e) {
            folders = Collections.emptyList();
        }
        DocumentForm form = new DocumentForm(parent, tags);
        form.initialize();
        form.populate(folders, subjects, folderId);
        return form.showDialog() ? form.result : null;
    }

    private static final class DocumentForm extends FormDialog {
        private DocumentRequest result;
        private Path sourcePath;
        private JLabel fileLabel;
        private JTextField displayName;
        private JComboBox<DialogControls.Item> folder;
        private JComboBox<DialogControls.Item> subject;
        private JRadioButton reference;
        private JRadioButton managed;
        private TagPicker tagPicker;

        private DocumentForm(Component parent, TagService tags) {
            super(parent, "Add document", 560, 720);
            this.tagPicker = new TagPicker(tags);
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();

            JButton choose = Ui.ghost("Choose file…", null);
            fileLabel = Ui.muted("No file selected");
            choose.addActionListener((ActionEvent e) -> {
                JFileChooser chooser = new JFileChooser();
                chooser.setMultiSelectionEnabled(false);
                if (chooser.showOpenDialog(DocumentForm.this) != JFileChooser.APPROVE_OPTION) {
                    return;
                }
                sourcePath = chooser.getSelectedFile().toPath();
                fileLabel.setText(FormatUtils.truncate(sourcePath.toString(), 46));
                fileLabel.setToolTipText(sourcePath.toString());
                if (displayName.getText().trim().isEmpty()) {
                    displayName.setText(sourcePath.getFileName().toString());
                }
            });
            form.addField("File *", DialogControls.row(choose, fileLabel));

            displayName = new JTextField();
            form.addField("Display name", displayName);

            folder = new JComboBox<DialogControls.Item>();
            folder.addItem(new DialogControls.Item(null, "Unfiled"));
            form.addField("Folder", folder);

            subject = new JComboBox<DialogControls.Item>();
            subject.addItem(new DialogControls.Item(null, "None"));
            form.addField("Subject", subject);

            reference = new JRadioButton(StorageMode.REFERENCE.displayName(), true);
            managed = new JRadioButton(StorageMode.MANAGED.displayName(), false);
            ButtonGroup group = new ButtonGroup();
            group.add(reference);
            group.add(managed);
            form.addField("Storage mode", DialogControls.row(reference, managed));
            form.addField("About storage", DialogControls.readOnly(
                    "Reference keeps a link to the original file. The document will be unavailable if the file is moved or deleted.\n"
                            + "Managed copies the file into the application library, so it stays available even if the original is removed.",
                     4));
            form.addField("Tags", tagPicker);
            return Ui.scroll(form);
        }

        private void populate(List<Folder> folders, List<Subject> subjects, Integer folderId) {
            for (Folder item : folders == null ? Collections.<Folder>emptyList() : folders) {
                folder.addItem(new DialogControls.Item(item.getId(), item.getName()));
            }
            DialogControls.selectId(folder, folderId);
            if (subjects != null) {
                for (Subject item : subjects) {
                    subject.addItem(new DialogControls.Item(item.getId(), item.getName()));
                }
            }
            subject.setSelectedIndex(0);
        }

        @Override protected boolean save() {
            if (sourcePath == null) {
                Dialogs.error(this, "Please choose a file.");
                return false;
            }
            String value = displayName.getText().trim();
            if (value.isEmpty()) {
                value = sourcePath.getFileName().toString();
            }
            DocumentRequest request = new DocumentRequest();
            request.setSource(sourcePath);
            request.setName(value);
            request.setFolderId(DialogControls.selectedId(folder));
            request.setSubjectId(DialogControls.selectedId(subject));
            request.setMode(reference.isSelected() ? StorageMode.REFERENCE : StorageMode.MANAGED);
            request.getTagIds().addAll(tagPicker.selectedIds());
            result = request;
            return true;
        }
    }
}
