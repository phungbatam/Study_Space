package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.controller.ActionController;
import com.studyworkspace.model.Document;
import com.studyworkspace.model.Folder;
import com.studyworkspace.model.StorageMode;
import com.studyworkspace.model.Subject;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FileUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;

public class LibraryPanel extends JPanel implements Refreshable {
    private static final String ROOT_KEY = "all";
    private static final String UNFILED_KEY = "unfiled";
    private static final String ALL_FORMATS = "All formats";
    private static final String ALL_SUBJECTS = "All subjects";
    private static final String ALL_TAGS = "All tags";
    private static final String[] SORT_OPTIONS = { "Name", "Date added", "Size" };

    private final AppContext context;
    private final MainFrame frame;
    private final ActionController actions;

    private final DefaultMutableTreeNode treeRoot = new DefaultMutableTreeNode(
            new NodeData("All documents", null, false));
    private final DefaultTreeModel treeModel = new DefaultTreeModel(treeRoot);
    private final JTree tree = new JTree(treeModel);

    private final JButton newFolderButton = Ui.ghost("New folder", Icons.get("plus", 14));
    private final JButton newSubfolderButton = Ui.ghost("New subfolder", Icons.get("folder", 14));
    private final JButton renameFolderButton = Ui.ghost("Rename folder", Icons.get("edit", 14));
    private final JButton deleteFolderButton = Ui.ghost("Delete folder", Icons.get("trash", 14));

    private final JPopupMenu folderMenu = new JPopupMenu();
    private final JMenuItem newSubfolderMenuItem = new JMenuItem("New subfolder", Icons.get("folder", 14));
    private final JMenuItem renameFolderMenuItem = new JMenuItem("Rename folder", Icons.get("edit", 14));
    private final JMenuItem deleteFolderMenuItem = new JMenuItem("Delete folder", Icons.get("trash", 14));

    private final JButton addButton = Ui.primary("Add document", Icons.get("upload", 16, Color.WHITE));
    private final SearchField search = new SearchField("Search documents…");
    private final JComboBox<String> formatFilter = new JComboBox<String>(new DefaultComboBoxModel<String>());
    private final JComboBox<String> subjectFilter = new JComboBox<String>(new DefaultComboBoxModel<String>());
    private final JComboBox<String> sortFilter = new JComboBox<String>(SORT_OPTIONS);
    private final JComboBox<String> tagFilter = new JComboBox<String>(new String[] { ALL_TAGS });
    private final JButton openButton = Ui.ghost("Open", Icons.get("external", 14));
    private final JButton copyPathButton = Ui.ghost("Copy path", Icons.get("copy", 14));
    private final JButton moveButton = Ui.ghost("Move", Icons.get("folder", 14));
    private final JButton renameButton = Ui.ghost("Rename", Icons.get("edit", 14));
    private final JButton deleteButton = Ui.ghost("Delete", Icons.get("trash", 14));
    private final JButton detailButton = Ui.ghost("Details", Icons.get("info", 14));

    private final DocumentTableModel model = new DocumentTableModel();
    private final JTable table = new JTable(model);
    private TableRowSorter<DocumentTableModel> sorter;

    private final JLabel countLabel = Ui.subtitle("");
    private final JLabel sizeLabel = Ui.subtitle("");
    private final JLabel missingLabel = Ui.subtitle("");
    private final JLabel checkResultLabel = Ui.subtitle("");
    private final JButton checkButton = Ui.ghost("Check links", Icons.get("link", 14));

    private List<Folder> folders = new ArrayList<Folder>();
    private List<Document> documents = new ArrayList<Document>();
    private List<Subject> subjects = new ArrayList<Subject>();
    private List<Document> visible = new ArrayList<Document>();
    private long librarySize;
    private SwingWorker<LibrarySnapshot, Void> loader;
    private boolean refreshPending;

    public LibraryPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        this.actions = new ActionController(context, frame);
        setLayout(new BorderLayout(0, 12));
        setBackground(ThemeManager.surface());

        configureTree();
        configureTable();
        configureControls();

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildFolderPane(), buildExplorerPane());
        split.setDividerLocation(240);
        split.setDividerSize(6);
        split.setResizeWeight(0.0);
        split.setBorder(null);
        split.setBackground(ThemeManager.surface());
        add(split, BorderLayout.CENTER);
        SwingUtilities.invokeLater(() -> split.setDividerLocation(240));

        context.getEventBus().subscribe(entity -> {
            if (DataEvents.DOCUMENTS.equals(entity) || DataEvents.FOLDERS.equals(entity)
                    || DataEvents.SUBJECTS.equals(entity) || DataEvents.TAGS.equals(entity)) {
                refresh();
            }
        });
        refresh();
    }

    @Override
    public void refresh() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refresh);
            return;
        }
        if (loader != null) {
            refreshPending = true;
            return;
        }
        loader = new SwingWorker<LibrarySnapshot, Void>() {
            @Override
            protected LibrarySnapshot doInBackground() throws Exception {
                List<Folder> loadedFolders = context.getFolderService().findAll();
                List<Document> loadedDocuments = context.getDocumentService().findAll();
                List<Subject> loadedSubjects = context.getSubjectService().findAll();
                return new LibrarySnapshot(loadedFolders, loadedDocuments, loadedSubjects,
                        context.getDocumentService().librarySize());
            }

            @Override
            protected void done() {
                try {
                    LibrarySnapshot snapshot = get();
                    String selectedKey = keyFor(selectedNodeData());
                    folders = snapshot.folders;
                    documents = snapshot.documents;
                    subjects = snapshot.subjects;
                    librarySize = snapshot.librarySize;
                    rebuildTree(selectedKey);
                    updateFilterOptions();
                    applyFilters();
                } catch (Exception e) {
                    Dialogs.error(LibraryPanel.this,
                            e.getMessage() == null ? "Unable to load the document library." : e.getMessage());
                } finally {
                    loader = null;
                    if (refreshPending) {
                        refreshPending = false;
                        refresh();
                    }
                }
            }
        };
        loader.execute();
    }

    private void configureTree() {
        tree.setRootVisible(true);
        tree.setShowsRootHandles(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.setCellRenderer(new FolderTreeRenderer());
        tree.setBackground(ThemeManager.surface());
        tree.addTreeSelectionListener(e -> {
            updateTreeButtons();
            applyFilters();
        });

        folderMenu.add(newSubfolderMenuItem);
        folderMenu.add(renameFolderMenuItem);
        folderMenu.addSeparator();
        folderMenu.add(deleteFolderMenuItem);
        newSubfolderMenuItem.addActionListener(e -> {
            Integer folderId = selectedFolderId();
            if (folderId != null) {
                actions.createFolder(this, folderId);
            }
        });
        renameFolderMenuItem.addActionListener(e -> {
            Folder folder = selectedFolder();
            if (folder != null) {
                actions.editFolder(this, folder);
            }
        });
        deleteFolderMenuItem.addActionListener(e -> {
            Folder folder = selectedFolder();
            if (folder != null) {
                actions.deleteFolder(this, folder);
            }
        });
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                showFolderPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showFolderPopup(e);
            }
        });
        tree.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteFolder");
        tree.getActionMap().put("deleteFolder", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Folder folder = selectedFolder();
                if (folder != null) {
                    actions.deleteFolder(LibraryPanel.this, folder);
                }
            }
        });
    }

    private void showFolderPopup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        if (path == null) {
            return;
        }
        tree.setSelectionPath(path);
        if (selectedFolder() == null) {
            return;
        }
        folderMenu.show(e.getComponent(), e.getX(), e.getY());
    }

    private void configureTable() {
        Ui.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        int[] widths = { 220, 80, 90, 150, 150, 120, 120, 260, 120, 140 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(0).setCellRenderer(new NameRenderer());
        table.getColumnModel().getColumn(1).setCellRenderer(new FormatRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(new SizeRenderer());
        table.getColumnModel().getColumn(3).setCellRenderer(new DateRenderer());
        table.getColumnModel().getColumn(4).setCellRenderer(new DateRenderer());
        table.getColumnModel().getColumn(7).setCellRenderer(new PathRenderer());
        table.getColumnModel().getColumn(8).setCellRenderer(new StatusRenderer());

        sorter = new TableRowSorter<DocumentTableModel>(model);
        Comparator<LocalDateTime> dates = (first, second) -> {
            if (first == null) {
                return second == null ? 0 : 1;
            }
            if (second == null) {
                return -1;
            }
            return first.compareTo(second);
        };
        sorter.setComparator(3, dates);
        sorter.setComparator(4, dates);
        table.setRowSorter(sorter);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionButtons();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    Document document = selectedDocument();
                    if (document != null) {
                        if (document.isMissing()) {
                            actions.showDocumentDetail(LibraryPanel.this, document);
                        } else {
                            openDocument(document);
                        }
                    }
                }
            }
        });
    }

    private void configureControls() {
        formatFilter.setPreferredSize(new Dimension(120, 32));
        subjectFilter.setPreferredSize(new Dimension(140, 32));
        sortFilter.setPreferredSize(new Dimension(120, 32));
        tagFilter.setPreferredSize(new Dimension(130, 32));
        formatFilter.addActionListener(e -> applyFilters());
        subjectFilter.addActionListener(e -> applyFilters());
        sortFilter.addActionListener(e -> applySort());
        tagFilter.addActionListener(e -> applyFilters());
        search.addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilters(); }
        });

        newFolderButton.addActionListener(e -> actions.createFolder(this, null));
        newSubfolderButton.addActionListener(e -> {
            Integer folderId = selectedFolderId();
            if (folderId != null) {
                actions.createFolder(this, folderId);
            }
        });
        renameFolderButton.addActionListener(e -> {
            Folder folder = selectedFolder();
            if (folder != null) {
                actions.editFolder(this, folder);
            }
        });
        deleteFolderButton.addActionListener(e -> {
            Folder folder = selectedFolder();
            if (folder != null) {
                actions.deleteFolder(this, folder);
            }
        });
        deleteFolderButton.setToolTipText("Delete the selected folder and its subfolders");

        addButton.addActionListener(e -> actions.addDocument(this, selectedFolderId()));
        openButton.addActionListener(e -> {
            Document document = selectedDocument();
            if (document != null && !document.isMissing()) {
                openDocument(document);
            }
        });
        copyPathButton.addActionListener(e -> {
            Document document = selectedDocument();
            if (document != null) {
                copyPath(document);
            }
        });
        moveButton.addActionListener(e -> {
            Document document = selectedDocument();
            if (document != null) {
                actions.moveDocument(this, document);
            }
        });
        renameButton.addActionListener(e -> {
            Document document = selectedDocument();
            if (document != null) {
                actions.renameDocument(this, document);
            }
        });
        deleteButton.addActionListener(e -> {
            Document document = selectedDocument();
            if (document != null) {
                actions.deleteDocument(this, document);
            }
        });
        detailButton.addActionListener(e -> {
            Document document = selectedDocument();
            if (document != null) {
                actions.showDocumentDetail(this, document);
            }
        });
        checkButton.addActionListener(e -> checkLinks());
    }

    private JPanel buildFolderPane() {
        JPanel pane = new JPanel(new BorderLayout(0, 10));
        pane.setBackground(ThemeManager.surface());
        pane.setBorder(new EmptyBorder(12, 12, 12, 12));

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.Y_AXIS));
        buttons.add(Ui.toolbar(newFolderButton, newSubfolderButton));
        buttons.add(Box.createVerticalStrut(6));
        buttons.add(Ui.toolbar(renameFolderButton, deleteFolderButton));

        JPanel north = new JPanel(new BorderLayout(0, 8));
        north.setOpaque(false);
        north.add(Ui.title("Folders"), BorderLayout.NORTH);
        north.add(buttons, BorderLayout.CENTER);
        pane.add(north, BorderLayout.NORTH);
        pane.add(Ui.scroll(tree), BorderLayout.CENTER);
        return pane;
    }

    private JPanel buildExplorerPane() {
        JPanel pane = new JPanel(new BorderLayout());
        pane.setBackground(ThemeManager.surface());
        pane.setBorder(new EmptyBorder(12, 12, 12, 0));

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(Ui.toolbar(addButton, search, formatFilter, subjectFilter, tagFilter, sortFilter));
        controls.add(Box.createVerticalStrut(8));
        controls.add(Ui.toolbar(openButton, copyPathButton, moveButton, renameButton, deleteButton, detailButton));

        RoundPanel card = Ui.card();
        card.setArc(16);
        card.setLayout(new BorderLayout(0, 12));
        card.add(controls, BorderLayout.NORTH);
        card.add(Ui.scroll(table), BorderLayout.CENTER);
        card.add(buildStatusBar(), BorderLayout.SOUTH);
        pane.add(card, BorderLayout.CENTER);
        return pane;
    }

    private JPanel buildStatusBar() {
        JPanel labels = Ui.toolbar(countLabel, Ui.muted("·"), sizeLabel, Ui.muted("·"),
                missingLabel, Ui.muted("·"), checkResultLabel);
        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.setOpaque(false);
        bar.add(labels, BorderLayout.CENTER);
        bar.add(checkButton, BorderLayout.EAST);
        return bar;
    }

    private void rebuildTree(String selectKey) {
        DefaultMutableTreeNode root = new DefaultMutableTreeNode(new NodeData("All documents", null, false));
        DefaultMutableTreeNode unfiled = new DefaultMutableTreeNode(new NodeData("Unfiled", null, true));
        root.add(unfiled);

        Map<Integer, DefaultMutableTreeNode> nodes = new LinkedHashMap<Integer, DefaultMutableTreeNode>();
        Map<Integer, List<Folder>> children = new HashMap<Integer, List<Folder>>();
        List<Folder> topLevel = new ArrayList<Folder>();
        for (Folder folder : folders) {
            nodes.put(Integer.valueOf(folder.getId()), new DefaultMutableTreeNode(
                    new NodeData(folder.getName(), Integer.valueOf(folder.getId()), false)));
        }
        for (Folder folder : folders) {
            Integer parentId = folder.getParentId();
            if (parentId != null && nodes.containsKey(parentId)) {
                List<Folder> siblings = children.get(parentId);
                if (siblings == null) {
                    siblings = new ArrayList<Folder>();
                    children.put(parentId, siblings);
                }
                siblings.add(folder);
            } else {
                topLevel.add(folder);
            }
        }
        Comparator<Folder> byName = (first, second) -> first.getName().compareToIgnoreCase(second.getName());
        Collections.sort(topLevel, byName);
        for (Folder folder : topLevel) {
            root.add(nodes.get(Integer.valueOf(folder.getId())));
        }
        for (Map.Entry<Integer, List<Folder>> entry : children.entrySet()) {
            DefaultMutableTreeNode parent = nodes.get(entry.getKey());
            List<Folder> siblings = entry.getValue();
            Collections.sort(siblings, byName);
            for (Folder folder : siblings) {
                parent.add(nodes.get(Integer.valueOf(folder.getId())));
            }
        }
        for (Map.Entry<Integer, DefaultMutableTreeNode> entry : nodes.entrySet()) {
            if (entry.getValue().getParent() == null) {
                root.add(entry.getValue());
            }
        }

        treeModel.setRoot(root);
        TreePath path = findPath(root, selectKey);
        if (path == null) {
            path = new TreePath(root);
        }
        tree.setSelectionPath(path);
        tree.expandPath(path.getParentPath() == null ? new TreePath(root) : path.getParentPath());
        tree.scrollPathToVisible(path);
        updateTreeButtons();
    }

    private TreePath findPath(DefaultMutableTreeNode node, String key) {
        Object userObject = node.getUserObject();
        if (userObject instanceof NodeData && key.equals(keyFor((NodeData) userObject))) {
            return new TreePath(node.getPath());
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            TreePath found = findPath((DefaultMutableTreeNode) node.getChildAt(i), key);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    public void setTagFilter(String tagName) {
        if (tagName == null || tagName.trim().isEmpty()) {
            tagFilter.setSelectedItem(ALL_TAGS);
        } else {
            boolean exists = false;
            for (int i = 0; i < tagFilter.getItemCount(); i++) {
                if (tagName.equals(tagFilter.getItemAt(i))) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                tagFilter.addItem(tagName);
            }
            tagFilter.setSelectedItem(tagName);
        }
        applyFilters();
    }

    private void updateFilterOptions() {
        String currentFormat = (String) formatFilter.getSelectedItem();
        TreeSet<String> formats = new TreeSet<String>();
        for (Document document : documents) {
            String format = document.getFormat();
            if (format != null && !format.trim().isEmpty()) {
                formats.add(format.toUpperCase());
            }
        }
        DefaultComboBoxModel<String> formatModel = new DefaultComboBoxModel<String>();
        formatModel.addElement(ALL_FORMATS);
        for (String format : formats) {
            formatModel.addElement(format);
        }
        if (currentFormat != null && formatModel.getIndexOf(currentFormat) >= 0) {
            formatModel.setSelectedItem(currentFormat);
        }
        formatFilter.setModel(formatModel);

        String currentSubject = (String) subjectFilter.getSelectedItem();
        DefaultComboBoxModel<String> subjectModel = new DefaultComboBoxModel<String>();
        subjectModel.addElement(ALL_SUBJECTS);
        List<String> names = new ArrayList<String>();
        for (Subject subject : subjects) {
            names.add(subject.getName());
        }
        Collections.sort(names);
        for (String name : names) {
            subjectModel.addElement(name);
        }
        if (currentSubject != null && subjectModel.getIndexOf(currentSubject) >= 0) {
            subjectModel.setSelectedItem(currentSubject);
        }
        subjectFilter.setModel(subjectModel);

        String currentTag = (String) tagFilter.getSelectedItem();
        DefaultComboBoxModel<String> tagModel = new DefaultComboBoxModel<String>();
        tagModel.addElement(ALL_TAGS);
        List<String> tagNames = new ArrayList<String>();
        for (com.studyworkspace.model.Tag tag : context.getTagService().findAll()) {
            if (!tagNames.contains(tag.getName())) {
                tagNames.add(tag.getName());
            }
        }
        for (Document document : documents) {
            for (com.studyworkspace.model.Tag tag : document.getTags()) {
                if (!tagNames.contains(tag.getName())) {
                    tagNames.add(tag.getName());
                }
            }
        }
        Collections.sort(tagNames);
        for (String name : tagNames) {
            tagModel.addElement(name);
        }
        if (currentTag != null && tagModel.getIndexOf(currentTag) >= 0) {
            tagModel.setSelectedItem(currentTag);
        }
        tagFilter.setModel(tagModel);
    }

    private void applyFilters() {
        Object formatItem = formatFilter.getSelectedItem();
        String format = formatItem == null || ALL_FORMATS.equals(formatItem) ? null : formatItem.toString();
        NodeData selected = selectedNodeData();
        List<Document> base;
        // The Unfiled node and the root both have a null folder id; only the marker tells them apart.
        if (selected != null && !selected.isRoot() && !selected.unfiled && selected.folderId != null) {
            base = context.getDocumentService().search(search.getText(), format, selectedSubjectId(),
                    selected.folderId, true);
        } else {
            base = context.getDocumentService().search(search.getText(), format, selectedSubjectId(), null, false);
            if (selected != null && selected.unfiled) {
                List<Document> unfiled = new ArrayList<Document>();
                for (Document document : base) {
                    if (document.getFolderId() == null) {
                        unfiled.add(document);
                    }
                }
                base = unfiled;
            }
        }

        String tag = (String) tagFilter.getSelectedItem();
        visible = new ArrayList<Document>();
        model.setRowCount(0);
        for (Document document : base) {
            if (tag != null && !ALL_TAGS.equals(tag) && !hasTag(document, tag)) {
                continue;
            }
            visible.add(document);
            model.addRow(rowFor(document));
        }
        updateActionButtons();
        updateStatusLabels();
    }

    private Object[] rowFor(Document document) {
        String status = document.isMissing() ? "Missing file"
                : "OK · " + (document.getStorageMode() == StorageMode.MANAGED ? "Managed" : "Reference");
        return new Object[] {
                document.getName(),
                document.getFormat(),
                Long.valueOf(document.getFileSize()),
                document.getAddedAt(),
                document.getUpdatedAt(),
                document.getSubjectName(),
                document.getFolderName(),
                document.getFilePath(),
                status,
                tagNames(document)
        };
    }

    private boolean hasTag(Document document, String name) {
        for (com.studyworkspace.model.Tag tag : document.getTags()) {
            if (tag.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private String tagNames(Document document) {
        StringBuilder builder = new StringBuilder();
        for (com.studyworkspace.model.Tag tag : document.getTags()) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(tag.getName());
        }
        return builder.toString();
    }

    private void applySort() {
        Object item = sortFilter.getSelectedItem();
        int column = "Date added".equals(item) ? 3 : "Size".equals(item) ? 2 : 0;
        sorter.setSortKeys(Collections.singletonList(new RowSorter.SortKey(column, SortOrder.ASCENDING)));
    }

    private Integer selectedSubjectId() {
        Object item = subjectFilter.getSelectedItem();
        if (item == null || ALL_SUBJECTS.equals(item)) {
            return null;
        }
        for (Subject subject : subjects) {
            if (item.equals(subject.getName())) {
                return Integer.valueOf(subject.getId());
            }
        }
        return null;
    }

    private Document selectedDocument() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int index = table.convertRowIndexToModel(row);
        return index >= 0 && index < visible.size() ? visible.get(index) : null;
    }

    private NodeData selectedNodeData() {
        TreePath path = tree.getSelectionPath();
        if (path == null || !(path.getLastPathComponent() instanceof DefaultMutableTreeNode)) {
            return null;
        }
        Object userObject = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return userObject instanceof NodeData ? (NodeData) userObject : null;
    }

    private static String keyFor(NodeData data) {
        if (data == null || data.isRoot()) {
            return ROOT_KEY;
        }
        if (data.unfiled) {
            return UNFILED_KEY;
        }
        return "folder:" + data.folderId;
    }

    private Integer selectedFolderId() {
        NodeData data = selectedNodeData();
        if (data == null || data.isRoot() || data.unfiled) {
            return null;
        }
        return data.folderId;
    }

    private Folder selectedFolder() {
        Integer folderId = selectedFolderId();
        if (folderId == null) {
            return null;
        }
        for (Folder folder : folders) {
            if (folder.getId() == folderId.intValue()) {
                return folder;
            }
        }
        return null;
    }

    private void updateTreeButtons() {
        NodeData data = selectedNodeData();
        boolean folder = data != null && !data.isRoot() && !data.unfiled && data.folderId != null;
        newSubfolderButton.setEnabled(folder);
        renameFolderButton.setEnabled(folder);
        deleteFolderButton.setEnabled(folder);
    }

    private void updateActionButtons() {
        Document document = selectedDocument();
        boolean selected = document != null;
        openButton.setEnabled(selected && !document.isMissing());
        copyPathButton.setEnabled(selected);
        moveButton.setEnabled(selected);
        renameButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
        detailButton.setEnabled(selected);
    }

    private void updateStatusLabels() {
        countLabel.setText(visible.size() + " of " + documents.size() + " documents");
        sizeLabel.setText("Library size: " + FileUtils.humanSize(librarySize));
        int missing = 0;
        for (Document document : documents) {
            if (document.isMissing()) {
                missing++;
            }
        }
        missingLabel.setText(missing + " missing");
        missingLabel.setForeground(missing > 0 ? ThemeManager.danger() : ThemeManager.muted());
    }

    private void openDocument(Document document) {
        try {
            context.getDocumentService().open(document);
            frame.showNotification("Opened " + document.getName(), false);
        } catch (Exception e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to open the document." : e.getMessage());
        }
    }

    private void copyPath(Document document) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(document.getFilePath()), null);
            frame.showNotification("Path copied to clipboard", false);
        } catch (Exception e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to copy the path." : e.getMessage());
        }
    }

    private void checkLinks() {
        checkButton.setEnabled(false);
        checkResultLabel.setText("Checking links…");
        SwingWorker<List<Document>, Void> worker = new SwingWorker<List<Document>, Void>() {
            @Override
            protected List<Document> doInBackground() throws Exception {
                return context.getDocumentService().findAll();
            }

            @Override
            protected void done() {
                try {
                    documents = get();
                    int missing = 0;
                    for (Document document : documents) {
                        if (document.isMissing()) {
                            missing++;
                        }
                    }
                    checkResultLabel.setText("Checked " + documents.size() + " links · " + missing + " missing");
                    applyFilters();
                } catch (Exception e) {
                    checkResultLabel.setText("");
                    Dialogs.error(LibraryPanel.this,
                            e.getMessage() == null ? "Unable to check document links." : e.getMessage());
                } finally {
                    checkButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private static final class NodeData {
        private final String label;
        private final Integer folderId;
        private final boolean unfiled;

        NodeData(String label, Integer folderId, boolean unfiled) {
            this.label = label;
            this.folderId = folderId;
            this.unfiled = unfiled;
        }

        boolean isRoot() {
            return folderId == null && !unfiled;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final class LibrarySnapshot {
        final List<Folder> folders;
        final List<Document> documents;
        final List<Subject> subjects;
        final long librarySize;

        LibrarySnapshot(List<Folder> folders, List<Document> documents, List<Subject> subjects, long librarySize) {
            this.folders = folders;
            this.documents = documents;
            this.subjects = subjects;
            this.librarySize = librarySize;
        }
    }

    private static class DocumentTableModel extends DefaultTableModel {
        DocumentTableModel() {
            super(new String[] { "Name", "Format", "Size", "Added", "Updated", "Subject", "Folder", "Path",
                    "Status", "Tags" }, 0);
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 2) {
                return Long.class;
            }
            if (columnIndex == 3 || columnIndex == 4) {
                return LocalDateTime.class;
            }
            return String.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }

    private static class FolderTreeRenderer extends javax.swing.tree.DefaultTreeCellRenderer {
        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                      boolean leaf, int row, boolean hasFocus) {
            Component component = super.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row,
                    hasFocus);
            Object userObject = value instanceof DefaultMutableTreeNode
                    ? ((DefaultMutableTreeNode) value).getUserObject() : null;
            if (userObject instanceof NodeData) {
                NodeData data = (NodeData) userObject;
                setText(data.label);
                String icon = data.isRoot() ? "database" : "folder";
                setIcon(Icons.get(icon, 16));
            }
            return component;
        }
    }

    private static class NameRenderer extends DefaultTableCellRenderer {
        NameRenderer() {
            setIcon(Icons.get("file", 16));
        }

        @Override
        protected void setValue(Object value) {
            setText(value == null ? "" : value.toString());
        }
    }

    private static class FormatRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row,
                    column);
            String format = value == null ? "" : value.toString();
            setText(format);
            if (!isSelected) {
                setForeground(formatColor(format));
            }
            return component;
        }

        private Color formatColor(String format) {
            String upper = format.toUpperCase();
            if (upper.startsWith("PDF")) {
                return ThemeManager.dangerForeground();
            }
            if (upper.startsWith("DOC")) {
                return ThemeManager.infoForeground();
            }
            if (upper.startsWith("XLS") || upper.startsWith("CSV")) {
                return ThemeManager.successForeground();
            }
            if (upper.startsWith("PPT")) {
                return ThemeManager.warningForeground();
            }
            if (upper.startsWith("PNG") || upper.startsWith("JPG") || upper.startsWith("JPEG")
                    || upper.startsWith("GIF")) {
                return ThemeManager.neutralForeground();
            }
            return ThemeManager.muted();
        }
    }

    private static class SizeRenderer extends DefaultTableCellRenderer {
        @Override
        protected void setValue(Object value) {
            setText(value instanceof Number ? FileUtils.humanSize(((Number) value).longValue()) : "");
        }
    }

    private static class DateRenderer extends DefaultTableCellRenderer {
        @Override
        protected void setValue(Object value) {
            setText(value instanceof LocalDateTime
                    ? DateUtils.format((LocalDateTime) value, "yyyy-MM-dd HH:mm") : "");
        }
    }

    private static class PathRenderer extends DefaultTableCellRenderer {
        @Override
        protected void setValue(Object value) {
            String text = value == null ? "" : value.toString();
            setText(FormatUtils.truncate(text, 70));
            setToolTipText(text.isEmpty() ? null : text);
        }
    }

    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row,
                    column);
            String status = value == null ? "" : value.toString();
            setText(status);
            setFont(table.getFont());
            if (!isSelected) {
                if (status.startsWith("Missing")) {
                    setForeground(ThemeManager.danger());
                    setFont(table.getFont().deriveFont(Font.BOLD));
                } else {
                    setForeground(ThemeManager.success());
                }
            }
            return component;
        }
    }
}
