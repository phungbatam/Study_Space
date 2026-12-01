package com.studyworkspace.view.components;

import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentListener;

import com.studyworkspace.app.ThemeManager;

public class SearchField extends JPanel {
    private final JTextField field = new JTextField(18);
    private final JButton clear = Ui.iconButton(Icons.get("x", 14), "Clear search");

    public SearchField(String placeholder) {
        setLayout(new FlowLayout(FlowLayout.LEFT, 4, 0));
        setOpaque(false);
        field.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 4));
        field.setToolTipText(placeholder);
        clear.setVisible(false);
        clear.addActionListener(e -> {
            field.setText("");
            clear.setVisible(false);
            field.requestFocus();
        });
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
            private void update() { clear.setVisible(field.getText().length() > 0); }
        });
        add(Ui.iconButton(Icons.get("search", 16), "Search"));
        add(field);
        add(clear);
        setBorder(BorderFactory.createLineBorder(ThemeManager.border(), 1, true));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { field.requestFocus(); }
        });
    }

    public String getText() { return field.getText(); }
    public void setText(String text) { field.setText(text); }
    public JTextField getField() { return field; }
    public void addActionListener(ActionListener listener) { field.addActionListener(listener); }
    public void addDocumentListener(DocumentListener listener) { field.getDocument().addDocumentListener(listener); }
}
