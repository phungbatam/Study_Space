package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.TagStat;
import com.studyworkspace.utils.DateUtils;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.TagDialog;

public class TagsPanel extends JPanel implements Refreshable {
    private final AppContext context;
    private final MainFrame frame;
    private final JButton addButton = Ui.primary("Add tag", Icons.get("plus", 16, Color.WHITE));
    private final JButton editButton = Ui.ghost("Rename / color", Icons.get("edit", 14));
    private final JButton deleteButton = Ui.ghost("Delete", Icons.get("trash", 14));
    private final JButton openTasksButton = Ui.ghost("Open tasks", Icons.get("external", 14));
    private final JButton openDocumentsButton = Ui.ghost("Open documents", Icons.get("external", 14));
    private final DefaultTableModel model = new DefaultTableModel(
            new String[] { "Name", "Color", "Tasks", "Documents", "Study time" }, 0);
    private final JTable table = new JTable(model);
    private List<Tag> tags = new ArrayList<Tag>();

    public TagsPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setLayout(new BorderLayout(0, 14));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(12, 12, 12, 12));

        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        card.add(Ui.toolbar(addButton, editButton, deleteButton, openTasksButton, openDocumentsButton), BorderLayout.NORTH);
        Ui.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getColumnModel().getColumn(1).setCellRenderer(new ColorRenderer());
        card.add(Ui.scroll(table), BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);

        addButton.addActionListener(e -> addTag());
        editButton.addActionListener(e -> editTag());
        deleteButton.addActionListener(e -> deleteTag());
        openTasksButton.addActionListener(e -> openTagged("tasks"));
        openDocumentsButton.addActionListener(e -> openTagged("library"));
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    editTag();
                }
            }
        });
        refresh();
    }

    @Override
    public void refresh() {
        tags = context.getTagService().findAll();
        Map<Integer, TagStat> stats = new HashMap<Integer, TagStat>();
        for (TagStat stat : context.getAdvancedStatsService().report(365).getTags()) {
            stats.put(Integer.valueOf(stat.getTagId()), stat);
        }
        model.setRowCount(0);
        for (Tag tag : tags) {
            TagStat stat = stats.get(Integer.valueOf(tag.getId()));
            int tasks = stat == null ? 0 : stat.getTaskCount();
            int documents = stat == null ? 0 : stat.getDocumentCount();
            int study = stat == null ? 0 : stat.getStudyMinutes();
            model.addRow(new Object[] {
                    tag.getName(),
                    tag.getColor(),
                    Integer.valueOf(tasks),
                    Integer.valueOf(documents),
                    DateUtils.duration(study)
            });
        }
        updateButtons();
    }

    private void addTag() {
        Tag tag = TagDialog.open(this, null);
        if (tag == null) {
            return;
        }
        try {
            context.getTagService().create(tag.getName(), tag.getColor());
            frame.showNotification("Tag created", false);
            refresh();
        } catch (RuntimeException e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to create the tag." : e.getMessage());
        }
    }

    private void editTag() {
        Tag source = selectedTag();
        if (source == null) {
            return;
        }
        Tag edited = TagDialog.open(this, source);
        if (edited == null) {
            return;
        }
        try {
            if (!source.getName().equals(edited.getName())) {
                context.getTagService().rename(source.getId(), edited.getName());
            }
            context.getTagService().setColor(source.getId(), edited.getColor());
            frame.showNotification("Tag updated", false);
            refresh();
        } catch (RuntimeException e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to update the tag." : e.getMessage());
            refresh();
        }
    }

    private void deleteTag() {
        Tag tag = selectedTag();
        if (tag == null) {
            return;
        }
        if (!Dialogs.confirm(this, "Delete tag",
                "Delete tag '" + tag.getName() + "'? It will be removed from tasks and documents.")) {
            return;
        }
        try {
            context.getTagService().delete(tag.getId());
            frame.showNotification("Tag deleted", false);
            refresh();
        } catch (RuntimeException e) {
            Dialogs.error(this, e.getMessage() == null ? "Unable to delete the tag." : e.getMessage());
        }
    }

    private void openTagged(String tab) {
        Tag tag = selectedTag();
        if (tag == null) {
            return;
        }
        frame.showStudyTabForTag(tab, tag.getName());
    }

    private Tag selectedTag() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(row);
        return modelRow >= 0 && modelRow < tags.size() ? tags.get(modelRow) : null;
    }

    private void updateButtons() {
        boolean selected = selectedTag() != null;
        editButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
        openTasksButton.setEnabled(selected);
        openDocumentsButton.setEnabled(selected);
    }

    private static final class ColorRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable target, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(
                    target, value, isSelected, hasFocus, row, column);
            String hex = value == null ? "" : String.valueOf(value);
            label.setText("  " + hex);
            label.setToolTipText(hex);
            label.setIcon(new ColorIcon(hex));
            return label;
        }
    }

    private static final class ColorIcon implements Icon {
        private final Color color;

        private ColorIcon(String hex) {
            this.color = FormatUtils.color(hex, ThemeManager.muted());
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            graphics.setColor(color);
            graphics.fillRoundRect(x, y + 2, 14, 14, 4, 4);
        }

        @Override
        public int getIconWidth() { return 14; }

        @Override
        public int getIconHeight() { return 18; }
    }
}
