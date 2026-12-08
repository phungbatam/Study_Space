package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.Map;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.model.DashboardLayout;
import com.studyworkspace.model.DashboardWidget;
import com.studyworkspace.service.DashboardLayoutService;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Ui;

public final class DashboardCustomizeDialog {
    private DashboardCustomizeDialog() {
    }

    public static DashboardLayout open(Component parent, DashboardLayout source) {
        CustomizeForm form = new CustomizeForm(parent, source);
        return form.showDialog() ? form.result : null;
    }

    private static final class CustomizeForm extends FormDialog {
        private final DashboardLayout working;
        private final JPanel rows = new JPanel();
        private DashboardLayout result;

        private CustomizeForm(Component parent, DashboardLayout source) {
            super(parent, com.studyworkspace.i18n.Messages.tr("Customize dashboard"), 460, 560);
            working = source.copy();
        }

        @Override protected JComponent buildContent() {
            JPanel content = new JPanel(new BorderLayout(0, 12));
            content.setOpaque(false);
            content.setBorder(new EmptyBorder(14, 16, 8, 16));
            content.add(Ui.subtitle(com.studyworkspace.i18n.Messages.tr("Choose the widgets to show and arrange their order.")), BorderLayout.NORTH);
            rows.setOpaque(false);
            rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
            rebuild();
            content.add(Ui.scroll(rows), BorderLayout.CENTER);
            return content;
        }

        private void rebuild() {
            rows.removeAll();
            for (int i = 0; i < working.getWidgets().size(); i++) {
                DashboardWidget widget = working.getWidgets().get(i);
                rows.add(row(widget, i));
            }
            rows.revalidate();
            rows.repaint();
        }

        private JPanel row(DashboardWidget widget, int index) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(4, 0, 4, 0));
            JCheckBox toggle = new JCheckBox(com.studyworkspace.i18n.Messages.tr(widget.getTitle()));
            toggle.setSelected(widget.isVisible());
            toggle.setOpaque(false);
            toggle.addActionListener(e -> widget.setVisible(toggle.isSelected()));
            row.add(toggle, BorderLayout.CENTER);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
            actions.setOpaque(false);
            JButton up = Ui.iconButton(Icons.get("chevron-left", 14), com.studyworkspace.i18n.Messages.tr("Move up"));
            up.setEnabled(index > 0);
            up.addActionListener(e -> reorder(index, -1));
            JButton down = Ui.iconButton(Icons.get("chevron-right", 14), com.studyworkspace.i18n.Messages.tr("Move down"));
            down.setEnabled(index < working.getWidgets().size() - 1);
            down.addActionListener(e -> reorder(index, 1));
            actions.add(up);
            actions.add(down);
            row.add(actions, BorderLayout.EAST);
            return row;
        }

        private void reorder(int index, int delta) {
            int target = index + delta;
            if (target < 0 || target >= working.getWidgets().size()) {
                return;
            }
            DashboardWidget item = working.getWidgets().remove(index);
            working.getWidgets().add(target, item);
            rebuild();
        }

        @Override protected JButton extraButton() {
            JButton reset = Ui.ghost(com.studyworkspace.i18n.Messages.tr("Reset"), Icons.get("refresh", 14));
            reset.addActionListener(e -> {
                working.getWidgets().clear();
                Map<String, String> catalog = DashboardLayoutService.catalog();
                for (String id : DashboardLayoutService.defaultOrder()) {
                    working.getWidgets().add(new DashboardWidget(id, catalog.get(id), true));
                }
                rebuild();
            });
            return reset;
        }

        @Override protected boolean save() {
            result = working;
            return true;
        }

        @Override protected String saveText() {
            return com.studyworkspace.i18n.Messages.tr("Apply");
        }
    }
}
