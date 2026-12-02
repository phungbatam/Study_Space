package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.command.Command;
import com.studyworkspace.command.CommandRegistry;
import com.studyworkspace.command.KeybindingManager;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;

public final class CommandPaletteDialog {
    private static final int MAX_RESULTS = 80;

    private CommandPaletteDialog() {
    }

    public static void open(Component parent, MainFrame frame) {
        Palette dialog = new Palette(parent, frame);
        dialog.setVisible(true);
    }

    private static final class Palette extends JDialog {
        private final MainFrame frame;
        private final CommandRegistry commands;
        private final KeybindingManager keybindings;
        private final SearchField search = new SearchField("Type a command, page, or action...");
        private final DefaultListModel<Command> model = new DefaultListModel<Command>();
        private final JList<Command> results = new JList<Command>(model);
        private final JLabel status = Ui.muted("");
        private final JButton runButton = Ui.primary("Run", Icons.get("check", 16));
        private final JButton closeButton = Ui.ghost("Close", Icons.get("x", 14));

        private Palette(Component parent, MainFrame selectedFrame) {
            super(SwingUtilities.getWindowAncestor(parent), "Command Palette", ModalityType.APPLICATION_MODAL);
            this.frame = selectedFrame;
            this.commands = frame.getContext().getCommandRegistry();
            this.keybindings = frame.getContext().getKeybindingManager();
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);

            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBackground(ThemeManager.surface());
            root.setBorder(new EmptyBorder(16, 16, 16, 16));
            setContentPane(root);

            JPanel heading = new JPanel(new BorderLayout(0, 4));
            heading.setOpaque(false);
            heading.add(Ui.title("Command Palette"), BorderLayout.NORTH);
            heading.add(Ui.subtitle("Run any StudySpace command without leaving the keyboard."),
                    BorderLayout.SOUTH);

            JPanel top = new JPanel(new BorderLayout(0, 10));
            top.setOpaque(false);
            top.add(heading, BorderLayout.NORTH);
            search.getField().setColumns(42);
            search.addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { update(); }
                @Override public void removeUpdate(DocumentEvent e) { update(); }
                @Override public void changedUpdate(DocumentEvent e) { update(); }
            });
            search.addActionListener(e -> runSelected());
            top.add(search, BorderLayout.SOUTH);
            root.add(top, BorderLayout.NORTH);

            JPanel body = new JPanel(new BorderLayout(0, 8));
            body.setOpaque(false);
            results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            results.setCellRenderer(new CommandRenderer(keybindings));
            results.setFixedCellHeight(58);
            results.setVisibleRowCount(11);
            results.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        runSelected();
                    }
                }
            });
            body.add(new JScrollPane(results), BorderLayout.CENTER);
            body.add(status, BorderLayout.SOUTH);
            root.add(body, BorderLayout.CENTER);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            buttons.setOpaque(false);
            buttons.add(closeButton);
            buttons.add(runButton);
            root.add(buttons, BorderLayout.SOUTH);

            closeButton.addActionListener(e -> dispose());
            runButton.addActionListener(e -> runSelected());
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
            getRootPane().getActionMap().put("close", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    dispose();
                }
            });
            getRootPane().setDefaultButton(runButton);

            setSize(760, 560);
            setMinimumSize(new Dimension(620, 420));
            setLocationRelativeTo(SwingUtilities.getWindowAncestor(parent));
            update();
            search.getField().requestFocusInWindow();
        }

        private void update() {
            model.clear();
            List<Command> found = commands.search(search.getText());
            int count = 0;
            for (Command command : found) {
                if (count++ >= MAX_RESULTS) {
                    break;
                }
                model.addElement(command);
            }
            runButton.setEnabled(!model.isEmpty());
            status.setText(model.isEmpty() ? "No matching commands"
                    : model.size() + " command" + (model.size() == 1 ? "" : "s")
                            + " · Enter to run · Esc to close");
            if (!model.isEmpty()) {
                results.setSelectedIndex(0);
            }
        }

        private void runSelected() {
            Command command = results.getSelectedValue();
            if (command == null) {
                return;
            }
            dispose();
            frame.runCommand(command.id());
        }
    }

    private static final class CommandRenderer extends JPanel implements ListCellRenderer<Command> {
        private final KeybindingManager keybindings;
        private final JLabel title = new JLabel();
        private final JLabel meta = new JLabel();
        private final JLabel chord = new JLabel();

        CommandRenderer(KeybindingManager keybindings) {
            super(new BorderLayout(12, 0));
            this.keybindings = keybindings;
            setBorder(new EmptyBorder(8, 10, 8, 10));
            JPanel text = new JPanel(new BorderLayout(0, 2));
            text.setOpaque(false);
            title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
            meta.setFont(meta.getFont().deriveFont(12f));
            text.add(title, BorderLayout.NORTH);
            text.add(meta, BorderLayout.SOUTH);
            add(text, BorderLayout.CENTER);
            chord.setFont(chord.getFont().deriveFont(Font.PLAIN, 12f));
            add(chord, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Command> list, Command value, int index,
                boolean isSelected, boolean cellHasFocus) {
            Color background = isSelected ? ThemeManager.accentBackground() : ThemeManager.surface();
            Color foreground = isSelected ? ThemeManager.accentForeground() : ThemeManager.text();
            setBackground(background);
            setOpaque(true);
            title.setForeground(foreground);
            meta.setForeground(isSelected ? foreground : ThemeManager.muted());
            chord.setForeground(isSelected ? foreground : ThemeManager.muted());
            if (value != null) {
                title.setText(value.title());
                meta.setText(value.category() + (value.description().isEmpty() ? "" : " · " + value.description()));
                chord.setText(keybindings.display(keybindings.chordFor(value.id())));
            }
            return this;
        }
    }
}
