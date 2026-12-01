package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JTextField;

import com.studyworkspace.model.Folder;

public final class FolderDialog {
    private FolderDialog() {
    }

    public static FolderRequest open(Component parent, Folder source, List<Folder> folders, Integer initialParentId) {
        List<Folder> allowed = DialogControls.excluding(folders, DialogControls.descendantIds(source, folders));
        FolderForm form = new FolderForm(parent, source);
        form.initialize();
        form.populate(allowed, source == null ? initialParentId : source.getParentId());
        return form.showDialog() ? form.result : null;
    }

    private static final class FolderForm extends FormDialog {
        private final Folder source;
        private FolderRequest result;
        private JTextField name;
        private JComboBox<DialogControls.Item> parent;

        private FolderForm(Component parent, Folder source) {
            super(parent, source == null ? "New folder" : "Edit folder", 560, 420);
            this.source = source;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            name = new JTextField();
            form.addField("Name *", name);
            parent = DialogControls.folderCombo(null, null, "Root");
            form.addField("Parent folder", parent);
            form.addSpacing();
            return form;
        }

        private void populate(List<Folder> folders, Integer parentId) {
            parent.removeAllItems();
            parent.addItem(new DialogControls.Item(null, "Root"));
            if (folders != null) {
                for (Folder folder : folders) {
                    parent.addItem(new DialogControls.Item(folder.getId(), folder.getName()));
                }
            }
            DialogControls.selectId(parent, parentId);
            if (source != null) {
                name.setText(source.getName());
            }
        }

        @Override protected boolean save() {
            String value = name.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a folder name.");
                return false;
            }
            FolderRequest request = new FolderRequest();
            request.setName(value);
            request.setParentId(DialogControls.selectedId(parent));
            result = request;
            return true;
        }
    }
}
