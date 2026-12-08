package com.studyworkspace.view.components;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JTextField;

import com.studyworkspace.model.Tag;
import com.studyworkspace.service.TagService;

public class TagPicker extends JPanel {
    private final TagService tagService;
    private final JPanel options = new JPanel();
    private final JTextField input = new JTextField(14);
    private final Map<Integer, JCheckBox> boxes = new LinkedHashMap<Integer, JCheckBox>();

    public TagPicker(TagService tagService) {
        this.tagService = tagService;
        setLayout(new BorderLayout(0, 8));
        setOpaque(false);
        options.setLayout(new BoxLayout(options, BoxLayout.Y_AXIS));
        options.setOpaque(false);
        add(Ui.scroll(options), BorderLayout.CENTER);

        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        addRow.setOpaque(false);
        JButton add = Ui.ghost("Add tag", Icons.get("plus", 14));
        add.addActionListener(e -> addTag());
        input.addActionListener(e -> addTag());
        addRow.add(input);
        addRow.add(add);
        add(addRow, BorderLayout.SOUTH);
        setPreferredSize(new Dimension(420, 150));

        for (Tag tag : tagService.findAll()) {
            addCheckBox(tag);
        }
    }

    public void setSelected(List<Tag> selected) {
        for (Map.Entry<Integer, JCheckBox> entry : boxes.entrySet()) {
            entry.getValue().setSelected(false);
        }
        if (selected == null) {
            return;
        }
        for (Tag tag : selected) {
            JCheckBox box = boxes.get(tag.getId());
            if (box != null) {
                box.setSelected(true);
            }
        }
    }

    public List<Integer> selectedIds() {
        List<Integer> result = new ArrayList<Integer>();
        for (Map.Entry<Integer, JCheckBox> entry : boxes.entrySet()) {
            if (entry.getValue().isSelected()) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    public List<Tag> selectedTags() {
        List<Tag> result = new ArrayList<Tag>();
        for (Tag tag : tagService.findAll()) {
            JCheckBox box = boxes.get(tag.getId());
            if (box != null && box.isSelected()) result.add(tag);
        }
        return result;
    }

    private void addTag() {
        String name = input.getText();
        if (name == null || name.trim().isEmpty()) {
            return;
        }
        int id = tagService.createIfMissing(name);
        input.setText("");
        if (id == 0 || boxes.containsKey(id)) {
            return;
        }
        for (Tag tag : tagService.findAll()) {
            if (tag.getId() == id) {
                addCheckBox(tag);
                revalidate();
                repaint();
                return;
            }
        }
    }

    private void addCheckBox(Tag tag) {
        JCheckBox box = new JCheckBox(tag.getName());
        box.setOpaque(false);
        box.setAlignmentX(JCheckBox.LEFT_ALIGNMENT);
        boxes.put(tag.getId(), box);
        options.add(box);
    }
}
