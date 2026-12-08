package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.model.Note;
import com.studyworkspace.model.Subject;
import com.studyworkspace.service.TagService;
import com.studyworkspace.view.components.TagPicker;
import com.studyworkspace.view.components.Ui;

public final class NoteDialog {
    private NoteDialog() {}

    public static Note open(Component parent, Note existing, List<Subject> subjects, List<Note> allNotes, TagService tagService) {
        Form form = new Form(parent, existing, subjects, allNotes, tagService);
        return form.showDialog() ? form.result : null;
    }

    private static final class Form extends FormDialog {
        private final Note existing;
        private final JTextField title = new JTextField();
        private final JTextArea content = new JTextArea();
        private final JComboBox<SubjectItem> subject = new JComboBox<SubjectItem>();
        private final JComboBox<NoteItem> parentPage = new JComboBox<NoteItem>();
        private final JComboBox<String> icon = new JComboBox<String>(new String[]{"file","book","target","star","calendar","flag","folder","lightbulb"});
        private final JCheckBox pinned = new JCheckBox("Pin this note");
        private final TagPicker tags;
        private Note result;

        private Form(Component parent, Note existing, List<Subject> subjects, List<Note> allNotes, TagService tagService) {
            super(parent, (existing == null || existing.getId() == 0) ? "New page" : "Edit page", 820, 620);
            this.existing = existing;
            this.tags = new TagPicker(tagService);
            subject.addItem(new SubjectItem(null, "No subject"));
            for (Subject s : subjects) subject.addItem(new SubjectItem(Integer.valueOf(s.getId()), s.getName()));
            parentPage.addItem(new NoteItem(null, "No parent (top-level page)"));
            if (allNotes != null) {
                for (Note n : allNotes) {
                    if (existing != null && n.getId() != 0 && n.getId() == existing.getId()) continue;
                    parentPage.addItem(new NoteItem(Integer.valueOf(n.getId()), n.getTitle().isEmpty() ? "(Untitled)" : n.getTitle()));
                }
            }
            content.setLineWrap(true);
            content.setWrapStyleWord(true);
            content.setFont(new JTextField().getFont());
            pinned.setOpaque(false);
            if (existing != null) {
                title.setText(existing.getTitle());
                content.setText(existing.getContent());
                pinned.setSelected(existing.isPinned());
                selectSubject(existing.getSubjectId());
                selectParent(existing.getParentNoteId());
                icon.setSelectedItem(existing.getIcon() == null ? "file" : existing.getIcon());
                tags.setSelected(existing.getTags());
            }
        }

        private void selectSubject(Integer id) {
            if (id == null) return;
            for (int i = 0; i < subject.getItemCount(); i++) {
                SubjectItem it = subject.getItemAt(i);
                if (it.id != null && it.id.equals(id)) { subject.setSelectedIndex(i); return; }
            }
        }
        private void selectParent(Integer id) {
            if (id == null) return;
            for (int i = 0; i < parentPage.getItemCount(); i++) {
                NoteItem it = parentPage.getItemAt(i);
                if (it.id != null && it.id.equals(id)) { parentPage.setSelectedIndex(i); return; }
            }
        }

        @Override protected JComponent buildContent() {
            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setOpaque(false);
            root.setBorder(new EmptyBorder(14, 16, 8, 16));

            JPanel top = new JPanel(new BorderLayout(8, 8));
            top.setOpaque(false);
            JPanel titleRow = new JPanel(new BorderLayout(8, 0));
            titleRow.setOpaque(false);
            titleRow.add(new JLabel("Title"), BorderLayout.WEST);
            titleRow.add(title, BorderLayout.CENTER);
            top.add(titleRow, BorderLayout.NORTH);
            JPanel meta = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            meta.setOpaque(false);
            meta.add(new JLabel("Icon")); meta.add(icon);
            meta.add(new JLabel("Subject"));
            subject.setPreferredSize(new Dimension(200, subject.getPreferredSize().height));
            meta.add(subject);
            meta.add(new JLabel("Parent"));
            parentPage.setPreferredSize(new Dimension(220, parentPage.getPreferredSize().height));
            meta.add(parentPage);
            meta.add(pinned);
            top.add(meta, BorderLayout.SOUTH);
            root.add(top, BorderLayout.NORTH);

            JPanel center = new JPanel(new BorderLayout(0, 6));
            center.setOpaque(false);
            center.add(new JLabel("Content"), BorderLayout.NORTH);
            center.add(Ui.scroll(content), BorderLayout.CENTER);
            root.add(center, BorderLayout.CENTER);

            JPanel bottom = new JPanel(new BorderLayout(0, 6));
            bottom.setOpaque(false);
            bottom.add(new JLabel("Tags"), BorderLayout.NORTH);
            bottom.add(tags, BorderLayout.CENTER);
            root.add(bottom, BorderLayout.SOUTH);
            return root;
        }

        @Override protected boolean save() {
            String t = title.getText() == null ? "" : title.getText().trim();
            String c = content.getText() == null ? "" : content.getText().trim();
            if (t.isEmpty() && c.isEmpty()) {
                Dialogs.error(getOwner(), "Page title or content is required.");
                return false;
            }
            Note n = existing == null ? new Note() : existing;
            n.setTitle(t);
            n.setContent(c);
            SubjectItem sel = (SubjectItem) subject.getSelectedItem();
            n.setSubjectId(sel == null ? null : sel.id);
            NoteItem par = (NoteItem) parentPage.getSelectedItem();
            n.setParentNoteId(par == null ? null : par.id);
            n.setPinned(pinned.isSelected());
            n.setIcon((String) icon.getSelectedItem());
            n.getTags().clear();
            n.getTags().addAll(tags.selectedTags());
            result = n;
            return true;
        }

        @Override protected String saveText() { return existing == null ? "Create" : "Save"; }
    }

    private static final class SubjectItem {
        final Integer id; final String name;
        SubjectItem(Integer id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }
    private static final class NoteItem {
        final Integer id; final String name;
        NoteItem(Integer id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }
}
