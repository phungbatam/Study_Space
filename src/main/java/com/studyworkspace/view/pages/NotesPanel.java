package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.Note;
import com.studyworkspace.model.Subject;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.NoteDialog;

public class NotesPanel extends JPanel implements Refreshable {
    private final AppContext context;
    private final MainFrame frame;
    private final SearchField search = new SearchField("Search pages...");
    private final JComboBox<SubjectItem> subjectFilter = new JComboBox<SubjectItem>();
    private final DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode("Pages");
    private final DefaultTreeModel treeModel = new DefaultTreeModel(rootNode);
    private final JTree tree = new JTree(treeModel);
    private final JTextField titleField = new JTextField();
    private final JTextArea contentArea = new JTextArea();
    private final JLabel metaLabel = Ui.muted("Select a page.");
    private SwingWorker<List<Note>, Void> loader;
    private boolean pending;
    private boolean loadingSelection;
    private List<Note> allNotes = new ArrayList<Note>();
    private Note current;

    public NotesPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setLayout(new BorderLayout());
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 24, 28));

        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.add(Ui.title("Notes / Pages"));
        left.add(Box.createVerticalStrut(4));
        left.add(Ui.subtitle("Notion-style pages: nest pages, tag them, link to subjects, edit inline."));
        header.add(left, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        subjectFilter.setPreferredSize(new Dimension(180, subjectFilter.getPreferredSize().height));
        actions.add(subjectFilter);
        actions.add(search);
        JButton add = Ui.primary("New page", Icons.get("plus", 14));
        add.addActionListener(e -> create(null));
        JButton addSub = Ui.ghost("Subpage", Icons.get("plus", 14));
        addSub.addActionListener(e -> create(current));
        JButton dup = Ui.ghost("Duplicate", Icons.get("copy", 14));
        dup.addActionListener(e -> duplicateCurrent());
        JButton tmpl = Ui.ghost("Template", Icons.get("file", 14));
        tmpl.addActionListener(e -> createFromTemplate());
        JButton del = Ui.ghost("Delete", Icons.get("trash", 14));
        del.addActionListener(e -> { if (current != null) delete(current); });
        actions.add(add); actions.add(addSub); actions.add(tmpl); actions.add(dup); actions.add(del);
        header.add(actions, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.setCellRenderer((t, value, sel, expanded, leaf, row, hasFocus) -> {
            JLabel l = new JLabel();
            l.setOpaque(true);
            l.setBackground(sel ? ThemeManager.hoverBackground() : ThemeManager.surface());
            l.setForeground(ThemeManager.text());
            l.setBorder(new EmptyBorder(4, 4, 4, 4));
            Object u = ((DefaultMutableTreeNode) value).getUserObject();
            if (u instanceof Note) {
                Note n = (Note) u;
                String pin = n.isPinned() ? "* " : "";
                l.setText(pin + (n.getTitle().isEmpty() ? "(Untitled)" : n.getTitle()));
                l.setIcon(Icons.get(n.getIcon() == null ? "file" : n.getIcon(), 14, ThemeManager.muted()));
            } else {
                l.setText(String.valueOf(u));
            }
            return l;
        });
        tree.addTreeSelectionListener(e -> showSelected());
        tree.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && current != null) openProperties(current);
            }
        });

        RoundPanel leftCard = Ui.card();
        leftCard.setLayout(new BorderLayout(0, 8));
        leftCard.add(Ui.title("Pages"), BorderLayout.NORTH);
        leftCard.add(new JScrollPane(tree), BorderLayout.CENTER);
        leftCard.setPreferredSize(new Dimension(340, 0));

        titleField.setFont(titleField.getFont().deriveFont(Font.BOLD, 20f));
        titleField.setBorder(new EmptyBorder(6, 6, 6, 6));
        contentArea.setLineWrap(true);
        contentArea.setWrapStyleWord(true);
        contentArea.setFont(new JTextField().getFont());
        contentArea.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel rightHead = new JPanel(new BorderLayout(0, 6));
        rightHead.setOpaque(false);
        rightHead.add(titleField, BorderLayout.NORTH);
        rightHead.add(metaLabel, BorderLayout.SOUTH);

        JPanel editorButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        editorButtons.setOpaque(false);
        JButton save = Ui.primary("Save page", Icons.get("check", 14));
        save.addActionListener(e -> saveCurrent());
        JButton pin = Ui.ghost("Pin/Unpin", Icons.get("star", 14));
        pin.addActionListener(e -> togglePin());
        JButton props = Ui.ghost("Properties", Icons.get("edit", 14));
        props.addActionListener(e -> { if (current != null) openProperties(current); });
        editorButtons.add(pin); editorButtons.add(props); editorButtons.add(save);

        RoundPanel previewCard = Ui.card();
        previewCard.setLayout(new BorderLayout(0, 8));
        previewCard.add(rightHead, BorderLayout.NORTH);
        previewCard.add(new JScrollPane(contentArea), BorderLayout.CENTER);
        previewCard.add(editorButtons, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(14, 0));
        center.setOpaque(false);
        center.add(leftCard, BorderLayout.WEST);
        center.add(previewCard, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        search.getField().getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refresh(); }
            public void removeUpdate(DocumentEvent e) { refresh(); }
            public void changedUpdate(DocumentEvent e) { refresh(); }
        });
        subjectFilter.addActionListener(e -> refresh());
        context.getEventBus().subscribe(entity -> {
            if (DataEvents.NOTES.equals(entity) || DataEvents.SUBJECTS.equals(entity) || DataEvents.TAGS.equals(entity)) refresh();
        });
        refresh();
    }

    private void loadSubjects() {
        Object sel = subjectFilter.getSelectedItem();
        Integer selectedId = (sel instanceof SubjectItem) ? ((SubjectItem) sel).id : null;
        subjectFilter.removeAllItems();
        subjectFilter.addItem(new SubjectItem(null, "All subjects"));
        for (Subject s : context.getSubjectService().findAll()) {
            subjectFilter.addItem(new SubjectItem(Integer.valueOf(s.getId()), s.getName()));
        }
        if (selectedId != null) {
            for (int i = 0; i < subjectFilter.getItemCount(); i++) {
                SubjectItem it = subjectFilter.getItemAt(i);
                if (it.id != null && it.id.equals(selectedId)) { subjectFilter.setSelectedIndex(i); break; }
            }
        }
    }

    @Override public void refresh() {
        if (loader != null) { pending = true; return; }
        loadSubjects();
        final String q = search.getField().getText();
        SubjectItem sel = (SubjectItem) subjectFilter.getSelectedItem();
        final Integer sid = sel == null ? null : sel.id;
        final Integer keepId = current == null ? null : Integer.valueOf(current.getId());
        loader = new SwingWorker<List<Note>, Void>() {
            @Override protected List<Note> doInBackground() { return context.getNoteService().findAll(q, sid); }
            @Override protected void done() {
                try { allNotes = get(); render(keepId); } catch (Exception e) { /* ignore */ }
                loader = null;
                if (pending) { pending = false; refresh(); }
            }
        };
        loader.execute();
    }

    public void openNote(int noteId) {
        refresh();
        // select after refresh completes by setting current id hint via search-clear render; simple scan now
        for (int i = 0; i < rootNode.getChildCount(); i++) {
            // handled in render via keepId on next refresh; store desired id
        }
        // fallback: find in loaded notes
        for (Note n : allNotes) {
            if (n.getId() == noteId) { selectNoteById(noteId); return; }
        }
        // will be picked up when refresh renders; set pending selection by storing in field
        pendingSelectId = Integer.valueOf(noteId);
    }
    private Integer pendingSelectId = null;

    private void selectNoteById(int noteId) {
        selectInTree(rootNode, noteId);
    }

    private boolean selectInTree(DefaultMutableTreeNode node, int noteId) {
        Object u = node.getUserObject();
        if (u instanceof Note && ((Note) u).getId() == noteId) {
            tree.setSelectionPath(new TreePath(node.getPath()));
            return true;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (selectInTree((DefaultMutableTreeNode) node.getChildAt(i), noteId)) return true;
        }
        return false;
    }

    private void render(Integer keepId) {
        rootNode.removeAllChildren();
        Map<Integer, DefaultMutableTreeNode> nodes = new HashMap<Integer, DefaultMutableTreeNode>();
        for (Note n : allNotes) nodes.put(Integer.valueOf(n.getId()), new DefaultMutableTreeNode(n));
        for (Note n : allNotes) {
            DefaultMutableTreeNode node = nodes.get(Integer.valueOf(n.getId()));
            Integer pid = n.getParentNoteId();
            DefaultMutableTreeNode parent = (pid != null) ? nodes.get(pid) : null;
            if (parent != null && parent != node) parent.add(node); else rootNode.add(node);
        }
        treeModel.reload();
        for (int i = 0; i < tree.getRowCount(); i++) tree.expandRow(i);
        if (rootNode.getChildCount() == 0) {
            current = null;
            loadingSelection = true;
            titleField.setText("");
            contentArea.setText("");
            metaLabel.setText("Create a page to get started.");
            loadingSelection = false;
            return;
        }
        DefaultMutableTreeNode select = null;
        Integer wanted = pendingSelectId != null ? pendingSelectId : keepId;
        if (wanted != null) select = nodes.get(wanted);
        if (pendingSelectId != null && select != null) pendingSelectId = null;
        if (select == null) select = (DefaultMutableTreeNode) rootNode.getFirstChild();
        tree.setSelectionPath(new TreePath(select.getPath()));
    }

    private Note selectedNote() {
        TreePath path = tree.getSelectionPath();
        if (path == null) return null;
        Object u = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return (u instanceof Note) ? (Note) u : null;
    }

    private void showSelected() {
        Note n = selectedNote();
        current = n;
        loadingSelection = true;
        if (n == null) { titleField.setText(""); metaLabel.setText(""); contentArea.setText(""); loadingSelection = false; return; }
        titleField.setText(n.getTitle());
        titleField.setCaretPosition(0);
        StringBuilder meta = new StringBuilder();
        if (n.getSubjectName() != null && !n.getSubjectName().isEmpty()) meta.append("Subject: ").append(n.getSubjectName());
        if (!n.getTags().isEmpty()) { if (meta.length() > 0) meta.append("  |  "); meta.append("Tags: ").append(n.tagLabel()); }
        if (n.getParentNoteId() != null) { if (meta.length() > 0) meta.append("  |  "); meta.append("Subpage"); }
        if (n.getUpdatedAt() != null) { if (meta.length() > 0) meta.append("  |  "); meta.append("Updated: ").append(n.getUpdatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))); }
        metaLabel.setText(meta.length() == 0 ? "No metadata" : meta.toString());
        contentArea.setText(n.getContent());
        contentArea.setCaretPosition(0);
        loadingSelection = false;
    }

    private void saveCurrent() {
        if (current == null) return;
        try {
            Note fresh = context.getNoteService().findById(current.getId());
            fresh.setTitle(titleField.getText() == null ? "" : titleField.getText().trim());
            fresh.setContent(contentArea.getText() == null ? "" : contentArea.getText());
            context.getNoteService().save(fresh);
            frame.showNotification("Page saved", false);
        } catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void togglePin() {
        if (current == null) return;
        try { context.getNoteService().togglePinned(context.getNoteService().findById(current.getId())); frame.showNotification("Pin updated", false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void create(Note parent) {
        Note template = null;
        if (parent != null) {
            template = new Note();
            template.setParentNoteId(Integer.valueOf(parent.getId()));
            template.setSubjectId(parent.getSubjectId());
        }
        Note n = NoteDialog.open(this, template, context.getSubjectService().findAll(), allNotes, context.getTagService());
        if (n == null) return;
        try { context.getNoteService().save(n); frame.showNotification(parent == null ? "Page created" : "Subpage created", false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void duplicateCurrent() {
        if (current == null) return;
        try {
            Note src = context.getNoteService().findById(current.getId());
            Note copy = new Note();
            copy.setTitle(src.getTitle() + " (copy)");
            copy.setContent(src.getContent());
            copy.setSubjectId(src.getSubjectId());
            copy.setParentNoteId(src.getParentNoteId());
            copy.setIcon(src.getIcon());
            copy.setPinned(false);
            copy.getTags().addAll(src.getTags());
            context.getNoteService().save(copy);
            frame.showNotification("Page duplicated", false);
        } catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void createFromTemplate() {
        String[] options = new String[] {"Blank page", "Lecture notes", "Assignment plan", "Meeting notes", "Exam revision"};
        String choice = (String) javax.swing.JOptionPane.showInputDialog(this, "Choose a template:", "New from template",
                javax.swing.JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (choice == null) return;
        Note n = new Note();
        if ("Lecture notes".equals(choice)) {
            n.setTitle("Lecture notes"); n.setIcon("book");
            n.setContent("## Topic\n\n## Key points\n- \n\n## Summary\n\n## Questions\n- ");
        } else if ("Assignment plan".equals(choice)) {
            n.setTitle("Assignment plan"); n.setIcon("target");
            n.setContent("## Goal\n\n## Tasks\n- [ ] \n\n## Resources\n- \n\n## Deadline / Notes\n");
        } else if ("Meeting notes".equals(choice)) {
            n.setTitle("Meeting notes"); n.setIcon("calendar");
            n.setContent("## Date / Attendees\n\n## Agenda\n- \n\n## Notes\n\n## Action items\n- [ ] ");
        } else if ("Exam revision".equals(choice)) {
            n.setTitle("Exam revision"); n.setIcon("star");
            n.setContent("## Topics to cover\n- [ ] \n\n## Key formulas / facts\n\n## Practice questions\n- \n\n## Weak areas\n");
        } else {
            n.setTitle("Untitled"); n.setIcon("file"); n.setContent("");
        }
        Note created = NoteDialog.open(this, n, context.getSubjectService().findAll(), allNotes, context.getTagService());
        if (created == null) return;
        try { context.getNoteService().save(created); frame.showNotification("Page created from template", false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void openProperties(Note note) {
        Note copy = context.getNoteService().findById(note.getId());
        Note edited = NoteDialog.open(this, copy, context.getSubjectService().findAll(), allNotes, context.getTagService());
        if (edited == null) return;
        try { context.getNoteService().save(edited); frame.showNotification("Page updated", false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void delete(Note note) {
        if (!Dialogs.confirm(this, "Delete page", "Delete \"" + note.getTitle() + "\"? Subpages may also be removed.")) return;
        try { context.getNoteService().delete(note.getId()); frame.showNotification("Page deleted", false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private static final class SubjectItem {
        final Integer id; final String name;
        SubjectItem(Integer id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }
}
