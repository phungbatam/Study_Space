package com.studyworkspace.view.dialogs;

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;

import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextField;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.Tag;
import com.studyworkspace.utils.FormatUtils;
import com.studyworkspace.view.components.Ui;

public final class TagDialog {
    private TagDialog() {
    }

    public static Tag open(Component parent, Tag source) {
        TagForm form = new TagForm(parent, source);
        form.initialize();
        form.populate();
        return form.showDialog() ? form.result : null;
    }

    private static final class TagForm extends FormDialog {
        private final Tag source;
        private Tag result;
        private JTextField name;
        private JComboBox<DialogControls.ColorOption> color;

        private TagForm(Component parent, Tag source) {
            super(parent, source == null ? "New tag" : "Edit tag", 420, 260);
            this.source = source;
        }

        @Override protected JComponent buildContent() {
            FormPanel form = new FormPanel();
            name = new JTextField();
            form.addField("Name *", name);

            JPanel colorPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            colorPanel.setOpaque(false);
            color = DialogControls.colorCombo("#6366F1");
            JButton custom = Ui.ghost("Custom…", null);
            custom.addActionListener((ActionEvent e) -> {
                java.awt.Color chosen = JColorChooser.showDialog(TagForm.this, "Custom color",
                        FormatUtils.color(DialogControls.colorValue(color), ThemeManager.accent()));
                if (chosen != null) {
                    DialogControls.selectColor(color, FormatUtils.hex(chosen));
                }
            });
            colorPanel.add(color);
            colorPanel.add(custom);
            form.addField("Color", colorPanel);
            return form;
        }

        private void populate() {
            if (source == null) {
                DialogControls.selectColor(color, "#6366F1");
                return;
            }
            name.setText(source.getName());
            DialogControls.selectColor(color, source.getColor());
        }

        @Override protected boolean save() {
            String value = name.getText().trim();
            if (value.isEmpty()) {
                Dialogs.error(this, "Please enter a name for the tag.");
                return false;
            }
            Tag tag = new Tag();
            if (source != null) {
                tag.setId(source.getId());
            }
            tag.setName(value);
            tag.setColor(DialogControls.colorValue(color));
            result = tag;
            return true;
        }
    }
}
