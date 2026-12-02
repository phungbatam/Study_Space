package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ItemEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.command.Command;
import com.studyworkspace.command.KeybindingManager;
import com.studyworkspace.config.ConfigDefinition;
import com.studyworkspace.config.ConfigType;
import com.studyworkspace.config.ConfigurationManager;
import com.studyworkspace.config.ConfigurationProfileManager;
import com.studyworkspace.config.JsonFileProvider;
import com.studyworkspace.service.update.Json;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.SearchField;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.KeyCaptureDialog;

public class ConfigurationCenterPanel extends JPanel implements Refreshable {
    private final AppContext context;
    private final MainFrame frame;
    private final ConfigurationManager configuration;
    private final KeybindingManager keybindings;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JLabel status = Ui.muted("");

    private final SearchField search = new SearchField("Filter configuration keys...");
    private final JPanel settingsList = new JPanel(new GridBagLayout());
    private final Map<String, JComponent> rows = new LinkedHashMap<String, JComponent>();
    private final Map<String, RoundPanel> categories = new LinkedHashMap<String, RoundPanel>();
    private final Map<String, JComponent> editors = new LinkedHashMap<String, JComponent>();

    private final DefaultListModel<Command> commandModel = new DefaultListModel<Command>();
    private final JList<Command> commandList = new JList<Command>(commandModel);
    private final JLabel commandBinding = Ui.title("");
    private final JLabel commandDefault = Ui.subtitle("");
    private final JLabel commandConflicts = Ui.subtitle("");

    private final DefaultListModel<ConfigurationProfileManager.ProfileInfo> profileModel =
            new DefaultListModel<ConfigurationProfileManager.ProfileInfo>();
    private final JList<ConfigurationProfileManager.ProfileInfo> profileList =
            new JList<ConfigurationProfileManager.ProfileInfo>(profileModel);
    private final JLabel profileDetail = Ui.subtitle("");

    private final JTextArea fileEditor = new JTextArea();
    private final JLabel filePath = Ui.subtitle("");
    private boolean refreshing;

    public ConfigurationCenterPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        this.configuration = context.getConfigurationManager();
        this.keybindings = context.getKeybindingManager();

        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(false);
        header.add(Ui.heading("Configuration Center"), BorderLayout.NORTH);
        header.add(Ui.subtitle("Profiles, appearance, workspace behavior, keybindings and advanced files."),
                BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        Ui.styleTabs(tabs);
        tabs.setOpaque(false);
        tabs.addTab("Settings", buildSettingsTab());
        tabs.addTab("Keybindings", buildKeybindingsTab());
        tabs.addTab("Profiles", buildProfilesTab());
        tabs.addTab("Advanced", buildAdvancedTab());
        tabs.addChangeListener(e -> refreshCurrentTab());

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(new EmptyBorder(8, 0, 0, 0));
        wrap.add(tabs, BorderLayout.CENTER);
        add(wrap, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        refresh();
    }

    @Override
    public void refresh() {
        refreshing = true;
        try {
            refreshSettings();
            refreshKeybindings();
            refreshProfiles();
            refreshFilePath();
        } finally {
            refreshing = false;
        }
    }

    private void refreshCurrentTab() {
        int index = tabs.getSelectedIndex();
        refreshing = true;
        try {
            if (index == 0) {
                refreshSettings();
            } else if (index == 1) {
                refreshKeybindings();
            } else if (index == 2) {
                refreshProfiles();
            } else {
                refreshFilePath();
            }
        } finally {
            refreshing = false;
        }
    }

    private JComponent buildSettingsTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 10));
        tab.setOpaque(false);
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        search.setPreferredSize(new Dimension(320, 36));
        search.addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filterSettings(); }
            @Override public void removeUpdate(DocumentEvent e) { filterSettings(); }
            @Override public void changedUpdate(DocumentEvent e) { filterSettings(); }
        });
        JButton save = Ui.primary("Save now", Icons.get("check", 16));
        save.addActionListener(e -> saveNow());
        JButton reload = Ui.ghost("Reload", Icons.get("download", 16));
        reload.addActionListener(e -> reloadConfiguration());
        JButton resetAll = Ui.ghost("Reset all", Icons.get("x", 14));
        resetAll.addActionListener(e -> resetAll());
        toolbar.add(search);
        toolbar.add(save);
        toolbar.add(reload);
        toolbar.add(resetAll);
        tab.add(toolbar, BorderLayout.NORTH);

        settingsList.setOpaque(false);
        buildSettingRows();
        tab.add(Ui.scroll(settingsList), BorderLayout.CENTER);
        return tab;
    }

    private void buildSettingRows() {
        settingsList.removeAll();
        rows.clear();
        categories.clear();
        editors.clear();

        Map<String, List<ConfigDefinition>> grouped = new LinkedHashMap<String, List<ConfigDefinition>>();
        for (ConfigDefinition definition : configuration.registry().definitions()) {
            List<ConfigDefinition> list = grouped.get(definition.category());
            if (list == null) {
                list = new ArrayList<ConfigDefinition>();
                grouped.put(definition.category(), list);
            }
            list.add(definition);
        }

        GridBagConstraints outer = new GridBagConstraints();
        outer.gridx = 0;
        outer.weightx = 1;
        outer.fill = GridBagConstraints.HORIZONTAL;
        outer.anchor = GridBagConstraints.NORTH;
        outer.insets = new Insets(0, 0, 14, 0);
        int categoryIndex = 0;
        for (Map.Entry<String, List<ConfigDefinition>> entry : grouped.entrySet()) {
            RoundPanel card = Ui.card();
            card.setLayout(new BorderLayout(0, 10));
            card.add(Ui.title(entry.getKey()), BorderLayout.NORTH);
            JPanel list = new JPanel(new GridBagLayout());
            list.setOpaque(false);
            GridBagConstraints rowConstraints = new GridBagConstraints();
            rowConstraints.gridx = 0;
            rowConstraints.weightx = 1;
            rowConstraints.fill = GridBagConstraints.HORIZONTAL;
            rowConstraints.anchor = GridBagConstraints.NORTH;
            rowConstraints.insets = new Insets(0, 0, 4, 0);
            int rowIndex = 0;
            for (ConfigDefinition definition : entry.getValue()) {
                JComponent row = buildSettingRow(definition);
                rows.put(definition.key(), row);
                rowConstraints.gridy = rowIndex++;
                list.add(row, rowConstraints);
            }
            card.add(list, BorderLayout.CENTER);
            categories.put(entry.getKey(), card);
            outer.gridy = categoryIndex++;
            settingsList.add(card, outer);
        }
        GridBagConstraints filler = new GridBagConstraints();
        filler.gridx = 0;
        filler.gridy = categoryIndex;
        filler.weighty = 1;
        filler.fill = GridBagConstraints.BOTH;
        settingsList.add(new JPanel(), filler);
        settingsList.revalidate();
        settingsList.repaint();
    }

    private JComponent buildSettingRow(final ConfigDefinition definition) {
        JPanel row = new JPanel(new BorderLayout(16, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(6, 0, 6, 0));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(definition.title());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        JLabel description = Ui.subtitle(definition.description());
        JLabel key = Ui.muted(definition.key());
        key.setFont(key.getFont().deriveFont(11f));
        info.add(title);
        info.add(description);
        info.add(key);
        row.add(info, BorderLayout.CENTER);

        JPanel control = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        control.setOpaque(false);
        JComponent editor = createEditor(definition);
        editors.put(definition.key(), editor);
        JButton reset = Ui.ghost("Default", null);
        reset.setToolTipText("Reset this setting to its default value");
        reset.addActionListener(e -> {
            try {
                configuration.reset(definition.key());
                loadEditor(definition);
                showStatus(definition.title() + " reset to default", false);
            } catch (RuntimeException ex) {
                showStatus(message(ex), true);
            }
        });
        control.add(editor);
        control.add(reset);
        row.add(control, BorderLayout.EAST);
        return row;
    }

    private JComponent createEditor(final ConfigDefinition definition) {
        if (definition.type() == ConfigType.BOOLEAN) {
            JCheckBox box = new JCheckBox();
            box.setOpaque(false);
            box.addItemListener(e -> {
                if (!refreshing && e.getStateChange() == ItemEvent.SELECTED
                        || !refreshing && e.getStateChange() == ItemEvent.DESELECTED) {
                    commit(definition, Boolean.valueOf(box.isSelected()));
                }
            });
            return box;
        }
        if (definition.type() == ConfigType.ENUM) {
            JComboBox<String> combo = new JComboBox<String>(
                    definition.options().toArray(new String[definition.options().size()]));
            combo.addItemListener(e -> {
                if (!refreshing && e.getStateChange() == ItemEvent.SELECTED) {
                    commit(definition, String.valueOf(combo.getSelectedItem()));
                }
            });
            return combo;
        }
        if (definition.type() == ConfigType.INTEGER) {
            int min = definition.min() == null ? 0 : definition.min().intValue();
            int max = definition.max() == null ? 100000 : definition.max().intValue();
            int value = configuration.getInteger(definition.key(), min);
            JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, min, max, 1));
            spinner.addChangeListener(e -> {
                if (!refreshing) {
                    commit(definition, Integer.valueOf(((Number) spinner.getValue()).intValue()));
                }
            });
            return spinner;
        }
        final JTextField field = new JTextField(definition.type() == ConfigType.LIST ? 26 : 18);
        field.addActionListener(e -> commitText(definition, field));
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                commitText(definition, field);
            }
        });
        return field;
    }

    private void commitText(ConfigDefinition definition, JTextField field) {
        if (refreshing) {
            return;
        }
        if (definition.type() == ConfigType.LIST) {
            List<String> values = new ArrayList<String>();
            for (String item : field.getText().split(",")) {
                if (!item.trim().isEmpty()) {
                    values.add(item.trim());
                }
            }
            commit(definition, values);
        } else {
            commit(definition, field.getText().trim());
        }
    }

    private void commit(ConfigDefinition definition, Object value) {
        try {
            configuration.set(definition.key(), value);
            showStatus(definition.title() + " updated", false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void refreshSettings() {
        for (ConfigDefinition definition : configuration.registry().definitions()) {
            loadEditor(definition);
        }
        filterSettings();
        settingsList.revalidate();
        settingsList.repaint();
    }

    private void loadEditor(ConfigDefinition definition) {
        JComponent editor = editors.get(definition.key());
        if (editor == null) {
            return;
        }
        Object value = configuration.get(definition.key());
        if (editor instanceof JCheckBox) {
            ((JCheckBox) editor).setSelected(Boolean.TRUE.equals(value));
        } else if (editor instanceof JComboBox) {
            @SuppressWarnings("unchecked")
            JComboBox<String> combo = (JComboBox<String>) editor;
            combo.setSelectedItem(value == null ? "" : String.valueOf(value));
        } else if (editor instanceof JSpinner) {
            int intValue = value instanceof Number ? ((Number) value).intValue() : 0;
            ((JSpinner) editor).setValue(Integer.valueOf(intValue));
        } else if (editor instanceof JTextField) {
            String text;
            if (value instanceof List) {
                StringBuilder joined = new StringBuilder();
                for (Object item : (List<?>) value) {
                    if (joined.length() > 0) {
                        joined.append(", ");
                    }
                    joined.append(String.valueOf(item));
                }
                text = joined.toString();
            } else {
                text = value == null ? "" : String.valueOf(value);
            }
            ((JTextField) editor).setText(text);
        }
    }

    private void filterSettings() {
        String needle = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        for (ConfigDefinition definition : configuration.registry().definitions()) {
            JComponent row = rows.get(definition.key());
            if (row == null) {
                continue;
            }
            boolean visible = needle.isEmpty()
                    || definition.key().toLowerCase(Locale.ROOT).contains(needle)
                    || definition.title().toLowerCase(Locale.ROOT).contains(needle)
                    || definition.description().toLowerCase(Locale.ROOT).contains(needle)
                    || definition.category().toLowerCase(Locale.ROOT).contains(needle);
            row.setVisible(visible);
        }
        for (Map.Entry<String, RoundPanel> entry : categories.entrySet()) {
            boolean any = false;
            for (ConfigDefinition definition : configuration.registry().definitions()) {
                if (definition.category().equals(entry.getKey())) {
                    JComponent row = rows.get(definition.key());
                    if (row != null && row.isVisible()) {
                        any = true;
                        break;
                    }
                }
            }
            entry.getValue().setVisible(any);
        }
        settingsList.revalidate();
        settingsList.repaint();
    }

    private JComponent buildKeybindingsTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 10));
        tab.setOpaque(false);
        JPanel split = new JPanel(new BorderLayout(14, 0));
        split.setOpaque(false);

        commandList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        commandList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                Component component = super.getListCellRendererComponent(list, value, index, isSelected,
                        cellHasFocus);
                if (value instanceof Command && component instanceof JLabel) {
                    Command command = (Command) value;
                    String chord = keybindings.display(keybindings.chordFor(command.id()));
                    setText(command.title() + "  —  " + chord);
                }
                return component;
            }
        });
        commandList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showCommandDetails();
            }
        });
        split.add(new JScrollPane(commandList), BorderLayout.CENTER);

        RoundPanel detail = Ui.card();
        detail.setLayout(new BorderLayout(0, 10));
        detail.setPreferredSize(new Dimension(320, 0));
        JPanel detailBody = new JPanel();
        detailBody.setOpaque(false);
        detailBody.setLayout(new BoxLayout(detailBody, BoxLayout.Y_AXIS));
        detailBody.add(commandBinding);
        detailBody.add(commandDefault);
        detailBody.add(commandConflicts);
        detail.add(detailBody, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new GridBagLayout());
        buttons.setOpaque(false);
        JButton change = Ui.primary("Change", Icons.get("edit", 16));
        JButton unbind = Ui.ghost("Unbind", Icons.get("x", 14));
        JButton reset = Ui.ghost("Reset", Icons.get("download", 16));
        JButton resetAll = Ui.ghost("Reset all", Icons.get("x", 14));
        change.addActionListener(e -> changeBinding());
        unbind.addActionListener(e -> unbindSelected());
        reset.addActionListener(e -> resetSelectedBinding());
        resetAll.addActionListener(e -> resetAllBindings());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 8, 0);
        buttons.add(change, gbc);
        gbc.gridy++;
        buttons.add(unbind, gbc);
        gbc.gridy++;
        buttons.add(reset, gbc);
        gbc.gridy++;
        buttons.add(resetAll, gbc);
        gbc.gridy++;
        gbc.weighty = 1;
        gbc.fill = GridBagConstraints.BOTH;
        buttons.add(new JPanel(), gbc);
        detail.add(buttons, BorderLayout.CENTER);
        split.add(detail, BorderLayout.EAST);
        tab.add(split, BorderLayout.CENTER);
        return tab;
    }

    private void refreshKeybindings() {
        String selectedId = null;
        Command selected = commandList.getSelectedValue();
        if (selected != null) {
            selectedId = selected.id();
        }
        commandModel.clear();
        for (Command command : keybindings.commands().commands()) {
            commandModel.addElement(command);
        }
        if (selectedId != null) {
            for (int i = 0; i < commandModel.size(); i++) {
                if (selectedId.equals(commandModel.get(i).id())) {
                    commandList.setSelectedIndex(i);
                    break;
                }
            }
        }
        if (commandList.getSelectedValue() == null && !commandModel.isEmpty()) {
            commandList.setSelectedIndex(0);
        }
        commandList.repaint();
        showCommandDetails();
    }

    private void showCommandDetails() {
        Command command = commandList.getSelectedValue();
        if (command == null) {
            commandBinding.setText("No command selected");
            commandDefault.setText("");
            commandConflicts.setText("");
            return;
        }
        commandBinding.setText("Binding: " + keybindings.display(keybindings.chordFor(command.id())));
        commandDefault.setText("Default: " + keybindings.display(keybindings.defaultChord(command.id())));
        Map<String, List<String>> conflicts = keybindings.conflicts();
        if (conflicts.isEmpty()) {
            commandConflicts.setText("No conflicts");
            commandConflicts.setForeground(ThemeManager.muted());
        } else {
            List<String> all = new ArrayList<String>();
            for (Map.Entry<String, List<String>> entry : conflicts.entrySet()) {
                all.add(entry.getKey() + " → " + entry.getValue());
            }
            commandConflicts.setText("Conflicts: " + all);
            commandConflicts.setForeground(ThemeManager.danger());
        }
    }

    private void changeBinding() {
        Command command = commandList.getSelectedValue();
        if (command == null) {
            return;
        }
        String chord = KeyCaptureDialog.capture(this, "Shortcut for " + command.title(),
                keybindings.chordFor(command.id()), keybindings);
        if (chord == null) {
            return;
        }
        try {
            if (chord.trim().isEmpty()) {
                keybindings.unbind(command.id());
                showStatus(command.title() + " unbound", false);
            } else {
                String displaced = keybindings.bind(command.id(), chord);
                showStatus(displaced == null ? command.title() + " bound to " + chord
                        : command.title() + " bound to " + chord + " (replaced " + displaced + ")", false);
            }
            refreshKeybindings();
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void unbindSelected() {
        Command command = commandList.getSelectedValue();
        if (command == null) {
            return;
        }
        keybindings.unbind(command.id());
        refreshKeybindings();
        showStatus(command.title() + " unbound", false);
    }

    private void resetSelectedBinding() {
        Command command = commandList.getSelectedValue();
        if (command == null) {
            return;
        }
        keybindings.reset(command.id());
        refreshKeybindings();
        showStatus(command.title() + " restored to default", false);
    }

    private void resetAllBindings() {
        if (!Dialogs.confirm(this, "Reset keybindings", "Restore every shortcut to its default?")) {
            return;
        }
        keybindings.resetAll();
        refreshKeybindings();
        showStatus("Keybindings reset", false);
    }

    private JComponent buildProfilesTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 10));
        tab.setOpaque(false);
        profileList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        profileList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                Component component = super.getListCellRendererComponent(list, value, index, isSelected,
                        cellHasFocus);
                if (value instanceof ConfigurationProfileManager.ProfileInfo && component instanceof JLabel) {
                    ConfigurationProfileManager.ProfileInfo profile =
                            (ConfigurationProfileManager.ProfileInfo) value;
                    setText(profile.id() + (profile.active() ? "   (active)" : "")
                            + (profile.isDefault() ? "   · built-in" : ""));
                }
                return component;
            }
        });
        profileList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showProfileDetails();
            }
        });
        JPanel split = new JPanel(new BorderLayout(14, 0));
        split.setOpaque(false);
        split.add(new JScrollPane(profileList), BorderLayout.CENTER);

        RoundPanel detail = Ui.card();
        detail.setLayout(new BorderLayout(0, 10));
        detail.setPreferredSize(new Dimension(340, 0));
        detail.add(profileDetail, BorderLayout.NORTH);
        JPanel buttons = new JPanel(new GridBagLayout());
        buttons.setOpaque(false);
        JButton activate = Ui.primary("Activate", Icons.get("check", 16));
        JButton create = Ui.ghost("New", Icons.get("plus", 14));
        JButton duplicate = Ui.ghost("Duplicate", Icons.get("copy", 14));
        JButton rename = Ui.ghost("Rename", Icons.get("edit", 14));
        JButton delete = Ui.ghost("Delete", Icons.get("trash", 14));
        JButton export = Ui.ghost("Export profile", Icons.get("download", 14));
        JButton importButton = Ui.ghost("Import profile", Icons.get("upload", 14));
        JButton exportBundle = Ui.ghost("Export bundle", Icons.get("download", 14));
        JButton importBundle = Ui.ghost("Import bundle", Icons.get("upload", 14));
        activate.addActionListener(e -> activateProfile());
        create.addActionListener(e -> createProfile());
        duplicate.addActionListener(e -> duplicateProfile());
        rename.addActionListener(e -> renameProfile());
        delete.addActionListener(e -> deleteProfile());
        export.addActionListener(e -> exportProfile());
        importButton.addActionListener(e -> importProfile());
        exportBundle.addActionListener(e -> exportBundle());
        importBundle.addActionListener(e -> importBundle());
        JButton[] all = { activate, create, duplicate, rename, delete, export, importButton, exportBundle,
                importBundle };
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 6, 0);
        for (int i = 0; i < all.length; i++) {
            gbc.gridy = i;
            buttons.add(all[i], gbc);
        }
        gbc.gridy = all.length;
        gbc.weighty = 1;
        gbc.fill = GridBagConstraints.BOTH;
        buttons.add(new JPanel(), gbc);
        detail.add(buttons, BorderLayout.CENTER);
        split.add(detail, BorderLayout.EAST);
        tab.add(split, BorderLayout.CENTER);
        return tab;
    }

    private void refreshProfiles() {
        String selected = null;
        ConfigurationProfileManager.ProfileInfo info = profileList.getSelectedValue();
        if (info != null) {
            selected = info.id();
        }
        profileModel.clear();
        List<ConfigurationProfileManager.ProfileInfo> profiles = configuration.profiles().profiles();
        for (ConfigurationProfileManager.ProfileInfo profile : profiles) {
            profileModel.addElement(profile);
        }
        if (selected != null) {
            for (int i = 0; i < profileModel.size(); i++) {
                if (selected.equals(profileModel.get(i).id())) {
                    profileList.setSelectedIndex(i);
                    break;
                }
            }
        }
        if (profileList.getSelectedValue() == null && !profileModel.isEmpty()) {
            profileList.setSelectedIndex(0);
        }
        showProfileDetails();
    }

    private void showProfileDetails() {
        ConfigurationProfileManager.ProfileInfo info = profileList.getSelectedValue();
        if (info == null) {
            profileDetail.setText("Select a profile to manage it.");
            return;
        }
        profileDetail.setText("<html><b>" + escape(info.id()) + "</b>"
                + (info.active() ? " · active" : "") + "<br><small>" + escape(info.path().toString())
                + "</small></html>");
    }

    private void activateProfile() {
        ConfigurationProfileManager.ProfileInfo info = profileList.getSelectedValue();
        if (info == null || info.active()) {
            return;
        }
        try {
            configuration.profiles().switchTo(info.id());
            profileList.repaint();
            refresh();
            frame.applyConfiguration();
            showStatus("Profile activated: " + info.id(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void createProfile() {
        String id = JOptionPane.showInputDialog(this, "New profile name:", "");
        if (id == null || id.trim().isEmpty()) {
            return;
        }
        try {
            configuration.profiles().create(id.trim());
            refreshProfiles();
            showStatus("Profile created: " + id.trim(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void duplicateProfile() {
        ConfigurationProfileManager.ProfileInfo info = profileList.getSelectedValue();
        if (info == null) {
            return;
        }
        String id = JOptionPane.showInputDialog(this, "Duplicate as:", info.id() + "-copy");
        if (id == null || id.trim().isEmpty()) {
            return;
        }
        try {
            configuration.profiles().duplicate(info.id(), id.trim());
            refreshProfiles();
            showStatus("Profile duplicated: " + id.trim(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void renameProfile() {
        ConfigurationProfileManager.ProfileInfo info = profileList.getSelectedValue();
        if (info == null) {
            return;
        }
        String id = JOptionPane.showInputDialog(this, "Rename profile:", info.id());
        if (id == null || id.trim().isEmpty() || id.trim().equals(info.id())) {
            return;
        }
        try {
            configuration.profiles().rename(info.id(), id.trim());
            refreshProfiles();
            showStatus("Profile renamed: " + id.trim(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void deleteProfile() {
        ConfigurationProfileManager.ProfileInfo info = profileList.getSelectedValue();
        if (info == null) {
            return;
        }
        if (!Dialogs.confirm(this, "Delete profile", "Delete profile '" + info.id() + "'?")) {
            return;
        }
        try {
            configuration.profiles().delete(info.id());
            refreshProfiles();
            showStatus("Profile deleted: " + info.id(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void exportProfile() {
        ConfigurationProfileManager.ProfileInfo info = profileList.getSelectedValue();
        if (info == null) {
            return;
        }
        Path target = chooseSave("Export profile", info.id() + ".json");
        if (target == null) {
            return;
        }
        try {
            configuration.profiles().exportProfile(info.id(), target);
            showStatus("Profile exported: " + target.getFileName(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void importProfile() {
        Path source = chooseOpen("Import profile");
        if (source == null) {
            return;
        }
        String name = source.getFileName().toString();
        if (name.endsWith(".json")) {
            name = name.substring(0, name.length() - 5);
        }
        String id = JOptionPane.showInputDialog(this, "Profile name:", name);
        if (id == null || id.trim().isEmpty()) {
            return;
        }
        try {
            configuration.profiles().importProfile(source, id.trim());
            refreshProfiles();
            showStatus("Profile imported: " + id.trim(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void exportBundle() {
        Path target = chooseSave("Export configuration bundle", "studyspace-config.json");
        if (target == null) {
            return;
        }
        try {
            configuration.profiles().exportBundle(target);
            showStatus("Configuration exported: " + target.getFileName(), false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private void importBundle() {
        Path source = chooseOpen("Import configuration bundle");
        if (source == null) {
            return;
        }
        if (!Dialogs.confirm(this, "Import configuration",
                "Replace the current settings and keybindings with this bundle?")) {
            return;
        }
        try {
            configuration.profiles().importBundle(source);
            refresh();
            frame.applyConfiguration();
            showStatus("Configuration imported", false);
        } catch (RuntimeException e) {
            showStatus(message(e), true);
        }
    }

    private JComponent buildAdvancedTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 10));
        tab.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(filePath, BorderLayout.NORTH);
        JPanel files = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        files.setOpaque(false);
        JButton openFolder = Ui.ghost("Open config folder", Icons.get("folder", 16));
        JButton openFile = Ui.ghost("Open active file", Icons.get("file", 16));
        JButton load = Ui.ghost("Load file", Icons.get("download", 16));
        JButton save = Ui.primary("Save file", Icons.get("check", 16));
        JButton restore = Ui.ghost("Restore latest backup", Icons.get("database", 16));
        JButton saveNow = Ui.ghost("Save now", Icons.get("check", 16));
        JButton reload = Ui.ghost("Reload", Icons.get("download", 16));
        openFolder.addActionListener(e -> openConfigFolder());
        openFile.addActionListener(e -> openActiveFile());
        load.addActionListener(e -> loadActiveFile());
        save.addActionListener(e -> saveActiveFile());
        restore.addActionListener(e -> restoreLatestBackup());
        saveNow.addActionListener(e -> saveNow());
        reload.addActionListener(e -> reloadConfiguration());
        files.add(openFolder);
        files.add(openFile);
        files.add(load);
        files.add(save);
        files.add(restore);
        files.add(saveNow);
        files.add(reload);
        top.add(files, BorderLayout.CENTER);
        tab.add(top, BorderLayout.NORTH);

        fileEditor.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        fileEditor.setLineWrap(false);
        fileEditor.setTabSize(2);
        JScrollPane scroll = new JScrollPane(fileEditor);
        scroll.setBorder(javax.swing.BorderFactory.createLineBorder(ThemeManager.border(), 1));
        tab.add(scroll, BorderLayout.CENTER);
        return tab;
    }

    private void refreshFilePath() {
        filePath.setText("Active file: " + configuration.activeFilePath());
        filePath.setToolTipText(configuration.activeFilePath().toString());
    }

    private void openConfigFolder() {
        try {
            Files.createDirectories(configuration.configDir());
            Desktop.getDesktop().open(configuration.configDir().toFile());
        } catch (Exception e) {
            showStatus("Configuration folder: " + configuration.configDir(), false);
        }
    }

    private void openActiveFile() {
        Path path = configuration.activeFilePath();
        try {
            configuration.flush();
            if (!Files.isRegularFile(path)) {
                configuration.save();
            }
            Desktop.getDesktop().open(path.toFile());
        } catch (Exception e) {
            showStatus(message(e), true);
        }
    }

    private void loadActiveFile() {
        final Path path = configuration.activeFilePath();
        SwingWorker<String, Void> worker = new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                if (!Files.isRegularFile(path)) {
                    return "";
                }
                return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            }

            @Override protected void done() {
                try {
                    fileEditor.setText(get());
                    fileEditor.setCaretPosition(0);
                    showStatus("Loaded " + path.getFileName(), false);
                } catch (Exception e) {
                    showStatus(message(e), true);
                }
            }
        };
        worker.execute();
    }

    private void saveActiveFile() {
        final Path path = configuration.activeFilePath();
        final String text = fileEditor.getText();
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                Object parsed = Json.parse(text);
                if (!(parsed instanceof Map)) {
                    throw new IllegalArgumentException("The configuration root must be a JSON object.");
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> object = (Map<String, Object>) parsed;
                JsonFileProvider provider = new JsonFileProvider("editor", path);
                provider.backup();
                JsonFileProvider.writeJson(path, object);
                configuration.reload();
                return null;
            }

            @Override protected void done() {
                try {
                    get();
                    refresh();
                    frame.applyConfiguration();
                    showStatus("Configuration file saved", false);
                } catch (Exception e) {
                    showStatus(message(e), true);
                }
            }
        };
        worker.execute();
    }

    private void restoreLatestBackup() {
        if (!Dialogs.confirm(this, "Restore backup",
                "Restore the latest backup for the active configuration file?")) {
            return;
        }
        SwingWorker<Path, Void> worker = new SwingWorker<Path, Void>() {
            @Override protected Path doInBackground() {
                return configuration.restoreLatestBackup();
            }

            @Override protected void done() {
                try {
                    Path path = get();
                    refresh();
                    frame.applyConfiguration();
                    showStatus(path == null ? "No backup available" : "Restored " + path.getFileName(), path == null);
                } catch (Exception e) {
                    showStatus(message(e), true);
                }
            }
        };
        worker.execute();
    }

    private void saveNow() {
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() {
                configuration.flush();
                return null;
            }

            @Override protected void done() {
                try {
                    get();
                    showStatus("Configuration saved", false);
                } catch (Exception e) {
                    showStatus(message(e), true);
                }
            }
        };
        worker.execute();
    }

    private void reloadConfiguration() {
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() {
                configuration.reload();
                return null;
            }

            @Override protected void done() {
                try {
                    get();
                    refresh();
                    frame.applyConfiguration();
                    showStatus("Configuration reloaded", false);
                } catch (Exception e) {
                    showStatus(message(e), true);
                }
            }
        };
        worker.execute();
    }

    private void resetAll() {
        if (!Dialogs.confirm(this, "Reset configuration",
                "Reset every configuration setting to its default value?")) {
            return;
        }
        configuration.resetAll();
        refreshSettings();
        frame.applyConfiguration();
        showStatus("Configuration reset to defaults", false);
    }

    private Path chooseSave(String title, String defaultName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setSelectedFile(new File(defaultName));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile().toPath();
        }
        return null;
    }

    private Path chooseOpen(String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile().toPath();
        }
        return null;
    }

    private void showStatus(String message, boolean error) {
        status.setText(message == null ? "" : message);
        status.setForeground(error ? ThemeManager.danger() : ThemeManager.muted());
    }

    private String message(Exception e) {
        return e.getMessage() == null || e.getMessage().trim().isEmpty()
                ? "Unable to complete the operation." : e.getMessage();
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
