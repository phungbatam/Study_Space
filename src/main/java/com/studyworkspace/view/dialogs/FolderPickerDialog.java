package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.Folder;
import com.studyworkspace.view.components.Ui;

public final class FolderPickerDialog {
    private FolderPickerDialog() {
    }

    public static final class Selection {
        public final boolean confirmed;
        public final Integer folderId;

        private Selection(boolean confirmed, Integer folderId) {
            this.confirmed = confirmed;
            this.folderId = folderId;
        }
    }

    public static Selection open(Component parent, List<Folder> folders, Integer currentId, String title) {
        PickerDialog dialog = new PickerDialog(parent, folders, currentId, title);
        dialog.setVisible(true);
        return dialog.result;
    }

    private static final class PickerDialog extends JDialog {
        private Selection result = new Selection(false, null);
        private final JList<DialogControls.Item> list;

        private PickerDialog(Component parent, List<Folder> folders, Integer currentId, String title) {
            super(SwingUtilities.getWindowAncestor(parent), title == null ? "Select folder" : title,
                    ModalityType.APPLICATION_MODAL);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getContentPane().setBackground(ThemeManager.surface());
            setLayout(new BorderLayout());

            DefaultListModel<DialogControls.Item> model = new DefaultListModel<DialogControls.Item>();
            model.addElement(new DialogControls.Item(null, "Unfiled (root)"));
            Map<Integer, Folder> byId = new HashMap<Integer, Folder>();
            if (folders != null) {
                for (Folder folder : folders) {
                    byId.put(folder.getId(), folder);
                }
                for (Folder folder : folders) {
                    model.addElement(new DialogControls.Item(folder.getId(), indent(folder, byId) + folder.getName()));
                }
            }
            list = new JList<DialogControls.Item>(model);
            list.setSelectedIndex(0);
            if (currentId != null) {
                for (int i = 0; i < model.size(); i++) {
                    if (currentId.equals(model.get(i).id)) {
                        list.setSelectedIndex(i);
                        break;
                    }
                }
            }
            list.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        confirm();
                    }
                }
            });
            add(Ui.scroll(list), BorderLayout.CENTER);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
            buttons.setOpaque(false);
            buttons.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.border()));
            JButton cancel = Ui.ghost("Cancel", null);
            cancel.addActionListener((ActionEvent e) -> dispose());
            JButton ok = Ui.primary("OK", null);
            ok.addActionListener((ActionEvent e) -> confirm());
            buttons.add(cancel);
            buttons.add(ok);
            add(buttons, BorderLayout.SOUTH);
            getRootPane().setDefaultButton(ok);
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
            getRootPane().getActionMap().put("cancel", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { dispose(); }
            });
            setSize(460, 460);
            setMinimumSize(new Dimension(340, 300));
            setLocationRelativeTo(SwingUtilities.getWindowAncestor(parent));
        }

        private String indent(Folder folder, Map<Integer, Folder> byId) {
            StringBuilder prefix = new StringBuilder();
            Integer parentId = folder.getParentId();
            for (int level = 0; parentId != null && level < 8; level++) {
                Folder parent = byId.get(parentId);
                if (parent == null) {
                    break;
                }
                prefix.append("    ");
                parentId = parent.getParentId();
            }
            return prefix.toString();
        }

        private void confirm() {
            DialogControls.Item selected = list.getSelectedValue();
            result = new Selection(true, selected == null ? null : selected.id);
            dispose();
        }
    }
}
