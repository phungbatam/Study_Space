package com.studyworkspace.view.dialogs;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.studyworkspace.app.ThemeManager;

public class FormPanel extends JPanel {
    private int row;

    public FormPanel() {
        setLayout(new GridBagLayout());
        setOpaque(false);
        setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 22, 18, 22));
    }

    public void addField(String label, JComponent component) {
        GridBagConstraints labelConstraints = new GridBagConstraints();
        labelConstraints.gridx = 0;
        labelConstraints.gridy = row;
        labelConstraints.anchor = GridBagConstraints.LINE_START;
        labelConstraints.insets = new Insets(0, 0, 12, 12);
        JLabel labelComponent = new JLabel(label);
        labelComponent.setForeground(ThemeManager.muted());
        add(labelComponent, labelConstraints);
        GridBagConstraints fieldConstraints = new GridBagConstraints();
        fieldConstraints.gridx = 1;
        fieldConstraints.gridy = row;
        fieldConstraints.weightx = 1;
        fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
        fieldConstraints.insets = new Insets(0, 0, 12, 0);
        add(component, fieldConstraints);
        row++;
    }

    public void addFull(JComponent component) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row;
        constraints.gridwidth = 2;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(0, 0, 12, 0);
        add(component, constraints);
        row++;
    }

    public void addSpacing() {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row++;
        constraints.weighty = 1;
        constraints.fill = GridBagConstraints.BOTH;
        add(new JPanel() {
            { setOpaque(false); }
        }, constraints);
    }
}
