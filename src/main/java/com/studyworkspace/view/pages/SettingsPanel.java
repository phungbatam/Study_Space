package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ItemEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.database.DatabaseInitializer;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.i18n.Localization;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.service.MusicService;
import com.studyworkspace.service.SecurityService;
import com.studyworkspace.service.update.UpdateInfo;
import com.studyworkspace.service.update.UpdateInstaller;
import com.studyworkspace.service.update.UpdateManager;
import com.studyworkspace.service.update.UpdateSignature;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.utils.FileUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.SecurityDialog;
import com.studyworkspace.view.dialogs.UpdateDialog;

public class SettingsPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter RELEASE_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy")
            .withZone(ZoneId.systemDefault());

    private final AppContext context;
    private final MainFrame frame;
    private final JTabbedPane tabs = new JTabbedPane();
    private final ConfigurationCenterPanel configurationPanel;

    private final JRadioButton lightTheme = new JRadioButton("Light");
    private final JRadioButton darkTheme = new JRadioButton("Dark");
    private final JComboBox<String> accentCombo = new JComboBox<String>(ThemeManager.accentNames());
    private final JComboBox<String> densityCombo = new JComboBox<String>(ThemeManager.densities());
    private final JSpinner fontScale = new JSpinner(new SpinnerNumberModel(100, 80, 160, 5));

    private final JTextField userNameField = new JTextField(24);
    private final JComboBox<String> languageCombo = new JComboBox<String>(new String[] { "Vietnamese", "English" });
    private final JComboBox<String> dateFormatCombo = new JComboBox<String>(
            new String[] { "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd" });
    private final JComboBox<StartupOption> startupCombo = new JComboBox<StartupOption>(new StartupOption[] {
            new StartupOption("Home", AppConfig.PAGE_HOME),
            new StartupOption("Calendar", AppConfig.PAGE_CALENDAR),
            new StartupOption("Timetable", AppConfig.PAGE_TIMETABLE),
            new StartupOption("Study Manager", AppConfig.PAGE_STUDY),
            new StartupOption("Focus", AppConfig.PAGE_FOCUS),
            new StartupOption("Insights", AppConfig.PAGE_INSIGHTS),
            new StartupOption("Music", AppConfig.PAGE_MUSIC),
            new StartupOption("Settings", AppConfig.PAGE_SETTINGS)
    });

    private final JSpinner focusMinutes = new JSpinner(new SpinnerNumberModel(25, 1, 180, 1));
    private final JSpinner shortBreakMinutes = new JSpinner(new SpinnerNumberModel(5, 1, 60, 1));
    private final JSpinner longBreakMinutes = new JSpinner(new SpinnerNumberModel(15, 1, 90, 1));
    private final JSpinner longBreakEvery = new JSpinner(new SpinnerNumberModel(4, 2, 12, 1));
    private final JSpinner dailyGoalMinutes = new JSpinner(new SpinnerNumberModel(120, 10, 960, 10));
    private final JSpinner countdownMinutes = new JSpinner(new SpinnerNumberModel(10, 1, 240, 1));
    private final JCheckBox remindersEnabled = new JCheckBox("Enable deadline reminders");
    private final JSpinner reminderLead = new JSpinner(new SpinnerNumberModel(60, 0, 10080, 5));
    private final JComboBox<String> focusSoundCombo = new JComboBox<String>(MusicService.ambientNames());
    private final JCheckBox autoStartFocusSound = new JCheckBox("Auto-start focus sound with Pomodoro");

    private final JTextField dbPathField = readOnlyField();
    private final JTextField storagePathField = readOnlyField();
    private final JTextField backupPathField = readOnlyField();
    private final JLabel dbSizeValue = valueLabel();
    private final JLabel librarySizeValue = valueLabel();
    private final JLabel missingDocsValue = valueLabel();
    private String lastLinkCheck = "Not checked";
    private final JLabel schemaVersionValue = valueLabel();
    private final JButton checkLinksButton = Ui.ghost("Check links", Icons.get("link", 16));
    private final JButton exportJsonButton = Ui.ghost("Export workspace JSON", Icons.get("download", 16));

    private final JLabel lastBackupValue = valueLabel();
    private final JCheckBox autoBackup = new JCheckBox("Backup automatically when exiting");
    private final JSpinner retentionCount = new JSpinner(new SpinnerNumberModel(5, 1, 50, 1));
    private final DefaultListModel<Path> backupModel = new DefaultListModel<Path>();
    private final JList<Path> backupList = new JList<Path>(backupModel);
    private final JButton restoreButton = Ui.ghost("Restore selected", Icons.get("database", 16));
    private final JButton verifyBackupButton = Ui.ghost("Verify selected", Icons.get("check", 16));
    private final JButton deleteBackupButton = Ui.ghost("Delete selected", Icons.get("trash", 16));

    private final JLabel pinStatusValue = valueLabel();
    private final JLabel pinIterationsValue = valueLabel();
    private final JButton enablePinButton = Ui.primary("Set PIN", Icons.get("settings", 16, Color.WHITE));
    private final JButton changePinButton = Ui.ghost("Change PIN", Icons.get("edit", 16));
    private final JButton disablePinButton = Ui.ghost("Disable PIN", Icons.get("trash", 16));
    private final JButton lockNowButton = Ui.ghost("Lock now", Icons.get("check", 16));

    private final JLabel updateVersionValue = valueLabel();
    private final JLabel updateBuildValue = valueLabel();
    private final JLabel updateBuildDateValue = valueLabel();
    private final JLabel updateChannelValue = valueLabel();
    private final JLabel updateLastCheckValue = valueLabel();
    private final JLabel updateLatestValue = valueLabel();
    private final JLabel updateReleaseDateValue = valueLabel();
    private final JLabel updateSignatureValue = valueLabel();
    private final JLabel updateStatusValue = valueLabel();
    private final JTextArea updateNotesValue = new JTextArea("Check for updates to see release notes.");
    private final JProgressBar updateProgress = new JProgressBar(0, 100);
    private final JCheckBox autoUpdateCheck = new JCheckBox("Automatically check for updates");
    private final JCheckBox betaUpdates = new JCheckBox("Beta update channel");
    private final JButton checkUpdatesButton = Ui.primary("Check for updates", Icons.get("search", 16, Color.WHITE));
    private final JButton downloadUpdateButton = Ui.ghost("Download update", Icons.get("download", 16));
    private UpdateInfo pendingUpdate;

    private boolean refreshing;
    private boolean appearanceInitialized;

    public SettingsPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        this.configurationPanel = new ConfigurationCenterPanel(context, frame);
        setLayout(new BorderLayout());
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 28, 28));

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(false);
        header.add(Ui.heading("Settings"), BorderLayout.NORTH);
        header.add(Ui.subtitle("Personalize StudySpace and manage your local data."), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        tabs.setOpaque(false);
        tabs.putClientProperty("JTabbedPane.tabInsets", new java.awt.Insets(12, 18, 12, 18));
        Ui.styleTabs(tabs);
        tabs.addTab("Appearance", buildAppearanceTab());
        tabs.addTab("General", buildGeneralTab());
        tabs.addTab("Storage", buildStorageTab());
        tabs.addTab("Backup & Restore", buildBackupTab());
        tabs.addTab("Security", buildSecurityTab());
        tabs.addTab("Configuration", configurationPanel);
        tabs.addTab("About", buildAboutTab());
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == 1) {
                loadGeneralSettings();
            }
        });

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(new EmptyBorder(16, 0, 0, 0));
        wrap.add(tabs, BorderLayout.CENTER);
        add(wrap, BorderLayout.CENTER);

        context.getEventBus().subscribe(entity -> {
            if (DataEvents.SETTINGS.equals(entity) || DataEvents.UPDATES.equals(entity)) {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        });
        refresh();
    }

    @Override
    public void refresh() {
        refreshing = true;
        try {
            loadAppearanceSettings();
            if (tabs.getSelectedIndex() != 1 || !hasGeneralFocus()) {
                loadGeneralSettings();
            }
            loadStorageSettings();
            loadBackupSettings();
            loadSecuritySettings();
            loadUpdateSettings();
            configurationPanel.refresh();
        } finally {
            refreshing = false;
        }
    }

    private JComponent buildAppearanceTab() {
        JPanel content = tabContent();
        RoundPanel card = sectionCard("Theme", "Choose how StudySpace looks.");
        JPanel body = sectionBody(card);

        ButtonGroup group = new ButtonGroup();
        group.add(lightTheme);
        group.add(darkTheme);
        configureThemeOption(lightTheme, "sun");
        configureThemeOption(darkTheme, "moon");

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 0, 0, 24);
        body.add(lightTheme, gbc);
        gbc.gridx = 1;
        gbc.insets = new Insets(0, 0, 0, 0);
        body.add(darkTheme, gbc);
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(16, 0, 0, 0);
        body.add(Ui.subtitle("Theme is persisted across restarts."), gbc);

        lightTheme.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                applyThemeFromUi("light");
            }
        });
        darkTheme.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                applyThemeFromUi("dark");
            }
        });

        RoundPanel interfaceCard = sectionCard("Interface", "Tune accents, spacing and text size for your workspace.");
        JPanel interfaceBody = sectionBody(interfaceCard);
        int row = 0;
        addFormRow(interfaceBody, row++, "Accent color", accentCombo);
        addFormRow(interfaceBody, row++, "Density", densityCombo);
        addFormRow(interfaceBody, row++, "Text size", fontScale);
        addFullWidthRow(interfaceBody, row++, Ui.subtitle("Text size is a percentage from 80% to 160%."));

        accentCombo.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                applyAppearanceFromUi();
            }
        });
        densityCombo.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                applyAppearanceFromUi();
            }
        });
        fontScale.addChangeListener(e -> applyAppearanceFromUi());

        addSection(content, card, 0);
        addSection(content, interfaceCard, 1);
        addSpacer(content, 2);
        return wrapTab(content);
    }

    private JComponent buildGeneralTab() {
        JPanel content = tabContent();
        RoundPanel card = sectionCard("General preferences", "Update your profile and default app behavior.");
        JPanel body = sectionBody(card);

        int row = 0;
        addFormRow(body, row++, "Username", userNameField);
        addFormRow(body, row++, "Language", languageCombo);
        addFormRow(body, row++, "Date format", dateFormatCombo);
        addFormRow(body, row++, "Startup page", startupCombo);
        addFormRow(body, row++, "Focus minutes", focusMinutes);
        addFormRow(body, row++, "Short break (min)", shortBreakMinutes);
        addFormRow(body, row++, "Long break (min)", longBreakMinutes);
        addFormRow(body, row++, "Long break every", longBreakEvery);
        addFormRow(body, row++, "Daily focus goal (min)", dailyGoalMinutes);
        addFormRow(body, row++, "Countdown default (min)", countdownMinutes);
        addFormRow(body, row++, "Deadline reminders", remindersEnabled);
        addFormRow(body, row++, "Default lead (min)", reminderLead);
        addFormRow(body, row++, "Focus sound", focusSoundCombo);
        addFormRow(body, row++, "Auto-start focus sound", autoStartFocusSound);

        JButton save = Ui.primary("Save", Icons.get("check", 16, Color.WHITE));
        save.addActionListener(e -> saveGeneralSettings());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = row;
        gbc.anchor = GridBagConstraints.EAST;
        gbc.insets = new Insets(8, 0, 0, 0);
        body.add(save, gbc);

        addSection(content, card, 0);
        addSpacer(content, 1);
        return wrapTab(content);
    }

    private JComponent buildStorageTab() {
        JPanel content = tabContent();
        RoundPanel pathsCard = sectionCard("Storage locations",
                "Paths are read-only; use Browse to change storage and backup folders. The database path is fixed.");
        JPanel pathsBody = sectionBody(pathsCard);
        int row = 0;
        addPathRow(pathsBody, row++, "Database path", dbPathField, "database.path", false);
        addPathRow(pathsBody, row++, "Storage folder", storagePathField, "storage.path", true);
        addPathRow(pathsBody, row++, "Backup folder", backupPathField, "backup.path", true);
        addSection(content, pathsCard, 0);

        RoundPanel statsCard = sectionCard("Storage status", "Live information from local files and library records.");
        JPanel statsBody = sectionBody(statsCard);
        addStatRow(statsBody, 0, "Database size", dbSizeValue);
        addStatRow(statsBody, 1, "Library size", librarySizeValue);
        addStatRow(statsBody, 2, "Missing documents", missingDocsValue);
        addStatRow(statsBody, 3, "Schema version", schemaVersionValue);

        checkLinksButton.addActionListener(e -> checkLinks());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = 4;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(12, 0, 0, 0);
        statsBody.add(checkLinksButton, gbc);
        exportJsonButton.addActionListener(e -> exportWorkspaceJson());
        gbc.gridy = 5;
        gbc.insets = new Insets(8, 0, 0, 0);
        statsBody.add(exportJsonButton, gbc);
        addSection(content, statsCard, 1);

        addSpacer(content, 2);
        return wrapTab(content);
    }

    private JComponent buildBackupTab() {
        JPanel content = tabContent();
        RoundPanel actionsCard = sectionCard("Backup", "Create or restore local database backups.");
        JPanel actionsBody = sectionBody(actionsCard);

        JButton backupNow = Ui.primary("Backup now", Icons.get("database", 16, Color.WHITE));
        backupNow.addActionListener(e -> backupNow());
        restoreButton.addActionListener(e -> restoreSelectedBackup());
        verifyBackupButton.addActionListener(e -> verifySelectedBackup());
        deleteBackupButton.addActionListener(e -> deleteSelectedBackup());
        deleteBackupButton.setToolTipText("Permanently delete the selected backup file");
        autoBackup.addItemListener(e -> {
            if (!refreshing) {
                context.getSettingsService().set("backup.autoOnExit", String.valueOf(autoBackup.isSelected()));
            }
        });
        retentionCount.addChangeListener(e -> {
            if (!refreshing) {
                context.getSettingsService().set("backup.retentionCount",
                        String.valueOf(((Number) retentionCount.getValue()).intValue()));
            }
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.add(backupNow);
        actions.add(restoreButton);
        actions.add(verifyBackupButton);
        actions.add(deleteBackupButton);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 0, 8, 0);
        actionsBody.add(actions, gbc);

        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 0, 0);
        JPanel lastRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        lastRow.setOpaque(false);
        lastRow.add(Ui.muted("Last backup:"));
        lastRow.add(lastBackupValue);
        actionsBody.add(lastRow, gbc);

        gbc.gridy = 2;
        JPanel autoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        autoRow.setOpaque(false);
        autoRow.add(autoBackup);
        autoRow.add(Ui.muted("Keep last"));
        autoRow.add(retentionCount);
        autoRow.add(Ui.muted("backups"));
        actionsBody.add(autoRow, gbc);
        addSection(content, actionsCard, 0);

        RoundPanel listCard = sectionCard("Existing backups", "Select a backup to restore or delete.");
        JPanel listBody = sectionBody(listCard);
        listBody.setLayout(new BorderLayout(0, 8));
        backupList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        backupList.setCellRenderer(new BackupCellRenderer());
        backupList.setVisibleRowCount(8);
        backupList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateBackupButtons();
            }
        });
        backupList.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0),
                "deleteBackup");
        backupList.getActionMap().put("deleteBackup", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelectedBackup();
            }
        });
        listBody.add(Ui.scroll(backupList), BorderLayout.CENTER);
        addSection(content, listCard, 1);

        addSpacer(content, 2);
        return wrapTab(content);
    }

    private JComponent buildSecurityTab() {
        JPanel content = tabContent();
        RoundPanel card = sectionCard("App lock",
                "Require a PIN when StudySpace starts. The PIN is stored as a salted PBKDF2 hash.");
        JPanel body = sectionBody(card);
        addStatRow(body, 0, "Status", pinStatusValue);
        addStatRow(body, 1, "Key derivation", pinIterationsValue);
        addFullWidthRow(body, 2, text(
                "Use <b>Ctrl+L</b> to lock the window instantly. A 4 to 16 digit PIN is recommended."));

        enablePinButton.addActionListener(e -> {
            if (SecurityDialog.setPin(this, context.getSecurityService())) {
                frame.showNotification("PIN lock enabled", false);
            }
        });
        changePinButton.addActionListener(e -> {
            if (SecurityDialog.changePin(this, context.getSecurityService())) {
                frame.showNotification("PIN changed", false);
            }
        });
        disablePinButton.addActionListener(e -> {
            if (SecurityDialog.disable(this, context.getSecurityService())) {
                frame.showNotification("PIN lock disabled", false);
            }
        });
        lockNowButton.addActionListener(e -> frame.lock());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.add(enablePinButton);
        actions.add(changePinButton);
        actions.add(disablePinButton);
        actions.add(lockNowButton);
        addFullWidthRow(body, 3, actions);
        addSection(content, card, 0);

        addSpacer(content, 1);
        return wrapTab(content);
    }

    private JComponent buildAboutTab() {
        JPanel content = tabContent();

        RoundPanel card = sectionCard(AppConfig.APP_NAME, "Personal study workspace for organizing learning.");
        JPanel body = sectionBody(card);
        int row = 0;
        addInfoRow(body, row++, "Version", VersionInfo.display());
        addInfoRow(body, row++, "Technologies", "Java 8 compatible, Swing, FlatLaf, SQLite/JDBC, Maven");
        addInfoRow(body, row++, "V4 highlights",
                "Music library, generated focus sounds, sleep timer, focus autoplay and 7-page navigation.");
        addInfoRow(body, row++, "Description",
                "Manage schedules, tasks, subjects, goals, and documents in one local desktop app.");
        addInfoRow(body, row++, "Build", VersionInfo.buildMetadata());
        addInfoRow(body, row++, "Installation", VersionInfo.installType());
        addInfoRow(body, row++, "Git commit", VersionInfo.gitCommit());
        addSection(content, card, 0);

        addSection(content, buildUpdateCard(), 1);

        RoundPanel introCard = sectionCard("Giới thiệu",
                "StudySpace là không gian học tập cá nhân, chạy hoàn toàn trên thiết bị của bạn.");
        JPanel introBody = sectionBody(introCard);
        row = 0;
        addFullWidthRow(introBody, row++, text(
                "StudySpace giúp bạn gom lịch học, công việc, môn học, mục tiêu và tài liệu vào một nơi.<br>"
                        + "Ứng dụng ưu tiên quyền riêng tư: dữ liệu được lưu trong SQLite ngay trên máy, không cần tài khoản."));
        addFullWidthRow(introBody, row++, text(
                "Bạn có thể sao lưu cơ sở dữ liệu, khôi phục khi cần và giữ tài liệu gốc nguyên vẹn.<br>"
                        + "Giao diện hỗ trợ sáng/tối và tự làm mới khi dữ liệu thay đổi."));
        addSection(content, introCard, 2);

        RoundPanel termsCard = sectionCard("Điều khoản sử dụng", "Vui lòng đọc trước khi lưu trữ dữ liệu quan trọng.");
        JPanel termsBody = sectionBody(termsCard);
        row = 0;
        addFullWidthRow(termsBody, row++, text(
                "1. Ứng dụng được dùng cho mục đích học tập và quản lý cá nhân.<br>"
                        + "2. Dữ liệu nằm trên thiết bị của bạn; StudySpace không đồng bộ lên đám mây."));
        addFullWidthRow(termsBody, row++, text(
                "3. Người dùng tự chịu trách nhiệm sao lưu và bảo mật tệp của mình.<br>"
                        + "4. Không sử dụng ứng dụng để lưu trữ nội dung trái phép hoặc vi phạm bản quyền."));
        addFullWidthRow(termsBody, row++, text(
                "5. Ứng dụng được cung cấp “như hiện tại”, không kèm bảo đảm tuyệt đối.<br>"
                        + "6. Tác giả không chịu trách nhiệm với tổn thất dữ liệu do thiết bị hoặc người dùng gây ra."));
        addSection(content, termsCard, 3);

        RoundPanel founderCard = sectionCard("Người sáng lập", "Người đứng sau ý tưởng và phát triển StudySpace.");
        JPanel founderBody = sectionBody(founderCard);
        row = 0;
        addInfoRow(founderBody, row++, "Founder", "Phùng Bá Tâm");
        addInfoRow(founderBody, row++, "Vai trò", "Người sáng lập và phát triển");
        addFullWidthRow(founderBody, row++, text(
                "Phùng Bá Tâm khởi tạo StudySpace với mục tiêu mang đến một công cụ học tập gọn nhẹ,<br>"
                        + "dễ dùng và tôn trọng quyền riêng tư của mỗi người học."));
        addSection(content, founderCard, 4);

        addSpacer(content, 5);
        return wrapTab(content);
    }

    private RoundPanel buildUpdateCard() {
        RoundPanel card = sectionCard("Updates", "Receive new versions directly inside StudySpace.");
        JPanel body = sectionBody(card);
        int row = 0;
        addStatRow(body, row++, "Current version", updateVersionValue);
        addStatRow(body, row++, "Latest version", updateLatestValue);
        addStatRow(body, row++, "Update channel", updateChannelValue);
        addStatRow(body, row++, "Release date", updateReleaseDateValue);
        addStatRow(body, row++, "Last checked", updateLastCheckValue);
        addStatRow(body, row++, "Signature", updateSignatureValue);
        addStatRow(body, row++, "Build number", updateBuildValue);
        addStatRow(body, row++, "Build date", updateBuildDateValue);

        updateNotesValue.setEditable(false);
        updateNotesValue.setLineWrap(true);
        updateNotesValue.setWrapStyleWord(true);
        updateNotesValue.setRows(3);
        updateNotesValue.setBackground(ThemeManager.cardBackground());
        updateNotesValue.setForeground(ThemeManager.text());
        updateNotesValue.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane notesScroll = new JScrollPane(updateNotesValue);
        notesScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.border(), 1));
        notesScroll.setPreferredSize(new Dimension(480, 96));
        addFullWidthRow(body, row++, notesScroll);

        addFormRow(body, row++, "", autoUpdateCheck);
        addFormRow(body, row++, "", betaUpdates);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);
        actions.add(checkUpdatesButton);
        actions.add(downloadUpdateButton);
        addFullWidthRow(body, row++, actions);

        updateProgress.setStringPainted(true);
        updateProgress.setValue(0);
        updateProgress.setVisible(false);
        updateStatusValue.setText(" ");
        addFullWidthRow(body, row++, updateProgress);
        addFullWidthRow(body, row++, updateStatusValue);

        autoUpdateCheck.addActionListener(e -> {
            if (!refreshing) {
                context.getUpdateManager().settings().setAutoCheck(autoUpdateCheck.isSelected());
                frame.showNotification("Automatic update checks " + (autoUpdateCheck.isSelected() ? "enabled" : "disabled"),
                        false);
            }
        });
        betaUpdates.addActionListener(e -> {
            if (!refreshing) {
                context.getUpdateManager().settings().setBeta(betaUpdates.isSelected());
                frame.showNotification("Update channel: " + (betaUpdates.isSelected() ? "Beta" : "Stable"), false);
                pendingUpdate = null;
                loadUpdateSettings();
            }
        });
        checkUpdatesButton.addActionListener(e -> checkForUpdates());
        downloadUpdateButton.addActionListener(e -> downloadUpdate());
        return card;
    }

    private void loadUpdateSettings() {
        UpdateManager manager = context.getUpdateManager();
        updateVersionValue.setText(VersionInfo.display());
        updateBuildValue.setText(VersionInfo.buildNumber());
        updateBuildDateValue.setText(VersionInfo.buildDate());
        updateChannelValue.setText(manager.settings().beta() ? "Beta" : "Stable");
        long checked = manager.settings().lastCheck();
        updateLastCheckValue.setText(checked <= 0 ? "Not checked"
                : java.time.Instant.ofEpochMilli(checked).atZone(ZoneId.systemDefault())
                        .format(BACKUP_TIME));
        autoUpdateCheck.setSelected(manager.settings().autoCheck());
        betaUpdates.setSelected(manager.settings().beta());

        UpdateInfo available = pendingUpdate != null ? pendingUpdate : manager.available();
        if (available != null) {
            pendingUpdate = available;
            updateLatestValue.setText(VersionInfo.display(available.version()));
            updateReleaseDateValue.setText(formatReleaseDate(available.publishedAt()));
            UpdateSignature.Result signature = manager.signature(available);
            updateSignatureValue.setText(UpdateSignature.statusLabel(signature));
            updateNotesValue.setText(available.notes().isEmpty() ? "No release notes were provided." : available.notes());
            updateNotesValue.setCaretPosition(0);
            boolean canDownload = available.hasUpdatePackage() && signature.verified() && !manager.busy();
            downloadUpdateButton.setEnabled(canDownload);
            if (!signature.verified() && !manager.busy()) {
                updateStatusValue.setText(signature.message());
            } else if (!available.hasUpdatePackage() && !manager.busy()) {
                updateStatusValue.setText("Release metadata does not contain a verified update package.");
            }
        } else {
            updateLatestValue.setText("Not checked");
            updateReleaseDateValue.setText("-");
            updateSignatureValue.setText("-");
            downloadUpdateButton.setEnabled(false);
        }
        checkUpdatesButton.setEnabled(!manager.busy());
    }

    private void checkForUpdates() {
        final UpdateManager manager = context.getUpdateManager();
        checkUpdatesButton.setEnabled(false);
        frame.showNotification("Checking for updates...", false);
        manager.checkAsync((info, error) -> {
            checkUpdatesButton.setEnabled(true);
            if (error != null) {
                frame.showNotification(error, true);
                updateStatusValue.setText(error);
                return;
            }
            if (info == null) {
                pendingUpdate = null;
                frame.showNotification("You are already on the latest version.", false);
                updateStatusValue.setText("You are already on the latest version.");
                loadUpdateSettings();
                return;
            }
            pendingUpdate = info;
            loadUpdateSettings();
            if (info.version().equals(manager.settings().snoozedVersion())) {
                frame.showNotification("Update to " + info.version() + " postponed.", false);
                return;
            }
            UpdateDialog.open(frame, manager, info);
        });
    }

    private void downloadUpdate() {
        final UpdateManager manager = context.getUpdateManager();
        final UpdateInfo info = pendingUpdate != null ? pendingUpdate : manager.available();
        if (info == null) {
            return;
        }
        checkUpdatesButton.setEnabled(false);
        downloadUpdateButton.setEnabled(false);
        updateProgress.setVisible(true);
        updateProgress.setIndeterminate(true);
        updateStatusValue.setText("Downloading update package...");
        manager.downloadAsync(info, (downloaded, total) -> SwingUtilities.invokeLater(() -> {
            updateProgress.setIndeterminate(false);
            int percent = total > 0 ? (int) Math.min(100, downloaded * 100L / total) : 0;
            updateProgress.setValue(percent);
            updateProgress.setString(UpdateManager.formatSize(downloaded) + " / "
                    + UpdateManager.formatSize(total));
        }), (file, error) -> {
            updateProgress.setIndeterminate(false);
            checkUpdatesButton.setEnabled(true);
            if (error != null) {
                updateProgress.setVisible(false);
                updateProgress.setValue(0);
                updateStatusValue.setText(error);
                downloadUpdateButton.setEnabled(true);
                frame.showNotification(error, true);
                return;
            }
            updateProgress.setValue(100);
            updateStatusValue.setText("Package downloaded and SHA-256 verified.");
            installDownloaded(info, file);
        });
    }

    private void installDownloaded(UpdateInfo info, Path file) {
        boolean confirmed = Dialogs.confirm(this, "INSTALL UPDATE",
                "Save your work and close StudySpace? The update will be installed automatically and the app will restart.");
        if (!confirmed) {
            updateStatusValue.setText("Update prepared. Use Download update to install it again.");
            downloadUpdateButton.setEnabled(true);
            checkUpdatesButton.setEnabled(true);
            return;
        }
        try {
            updateStatusValue.setText("Verifying signature and preparing installation...");
            context.getUpdateManager().install(info, file);
            frame.showNotification("Installing update " + info.version(), false);
            AppConfig.save();
            frame.dispose();
            System.exit(0);
        } catch (Exception e) {
            String message = e.getMessage() == null ? "Unable to prepare the update." : e.getMessage();
            updateStatusValue.setText(message);
            downloadUpdateButton.setEnabled(true);
            checkUpdatesButton.setEnabled(true);
            Dialogs.error(this, message);
        }
    }

    private static String formatReleaseDate(String publishedAt) {
        if (publishedAt == null || publishedAt.trim().isEmpty()) {
            return "Unknown";
        }
        try {
            return RELEASE_DATE.format(Instant.parse(publishedAt.trim()));
        } catch (RuntimeException e) {
            return publishedAt.trim();
        }
    }

    private void configureThemeOption(JRadioButton button, String icon) {
        button.setOpaque(false);
        button.setIcon(Icons.get(icon, 18, ThemeManager.muted()));
        button.setFont(button.getFont().deriveFont(Font.PLAIN, 14f));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void applyThemeFromUi(String theme) {
        if (refreshing) {
            return;
        }
        try {
            context.getConfigurationManager().set("appearance.theme", theme);
        } catch (Exception e) {
            Dialogs.error(this, message(e, "Unable to apply theme."));
        }
    }

    private void applyAppearanceFromUi() {
        if (refreshing) {
            return;
        }
        try {
            java.util.Map<String, Object> updates = new java.util.LinkedHashMap<String, Object>();
            updates.put("appearance.accent", String.valueOf(accentCombo.getSelectedItem()));
            updates.put("appearance.density", String.valueOf(densityCombo.getSelectedItem()));
            updates.put("appearance.fontScale", Integer.valueOf(((Number) fontScale.getValue()).intValue()));
            context.getConfigurationManager().setMany(updates);
        } catch (Exception e) {
            Dialogs.error(this, message(e, "Unable to apply appearance settings."));
        }
    }

    private void saveGeneralSettings() {
        try {
            String userName = userNameField.getText() == null ? "" : userNameField.getText().trim();
            if (userName.isEmpty()) {
                userName = System.getProperty("user.name", "Student");
            }
            context.getSettingsService().set("general.userName", userName);
            context.getSettingsService().set("general.language", String.valueOf(languageCombo.getSelectedItem()));
            context.getSettingsService().set("general.dateFormat", String.valueOf(dateFormatCombo.getSelectedItem()));
            StartupOption startup = (StartupOption) startupCombo.getSelectedItem();
            String startupPage = startup == null ? AppConfig.PAGE_HOME : startup.value;
            context.getSettingsService().set("general.startupPage", startupPage);
            context.getConfigurationManager().set("workspace.defaultPage", startupPage);
            context.getSettingsService().set("focus.minutes", String.valueOf(spinnerValue(focusMinutes)));
            context.getSettingsService().set("focus.shortBreakMinutes",
                    String.valueOf(spinnerValue(shortBreakMinutes)));
            context.getSettingsService().set("focus.longBreakMinutes", String.valueOf(spinnerValue(longBreakMinutes)));
            context.getSettingsService().set("focus.longBreakEvery", String.valueOf(spinnerValue(longBreakEvery)));
            context.getSettingsService().set("focus.dailyGoalMinutes", String.valueOf(spinnerValue(dailyGoalMinutes)));
            context.getSettingsService().set("focus.countdownMinutes", String.valueOf(spinnerValue(countdownMinutes)));
            context.getSettingsService().set("reminders.enabled", String.valueOf(remindersEnabled.isSelected()));
            context.getSettingsService().set("reminders.leadMinutes", String.valueOf(spinnerValue(reminderLead)));
            context.getSettingsService().set("music.focusSound", String.valueOf(focusSoundCombo.getSelectedItem()));
            context.getSettingsService().set("music.autoStartOnFocus", String.valueOf(autoStartFocusSound.isSelected()));
            SwingUtilities.updateComponentTreeUI(frame);
            Localization.applyWindow(frame);
            frame.showNotification("Settings saved", false);
        } catch (Exception e) {
            Dialogs.error(this, message(e, "Unable to save settings."));
        }
    }

    private void loadAppearanceSettings() {
        String theme = context.getConfigurationManager().getString("appearance.theme", AppConfig.getTheme());
        boolean dark = "dark".equalsIgnoreCase(theme)
                || ("system".equalsIgnoreCase(theme) && ThemeManager.isDark());
        darkTheme.setSelected(dark);
        lightTheme.setSelected(!dark);
        lightTheme.setIcon(Icons.get("sun", 18, !dark ? ThemeManager.accent() : ThemeManager.muted()));
        darkTheme.setIcon(Icons.get("moon", 18, dark ? ThemeManager.accent() : ThemeManager.muted()));
        selectComboItem(accentCombo,
                context.getConfigurationManager().getString("appearance.accent", ThemeManager.accentName()));
        selectComboItem(densityCombo,
                context.getConfigurationManager().getString("appearance.density", ThemeManager.densityName()));
        int scale = context.getConfigurationManager().getInteger("appearance.fontScale", AppConfig.getFontScale());
        if (!fontScale.getValue().equals(Integer.valueOf(scale))) {
            fontScale.setValue(Integer.valueOf(scale));
        }
        appearanceInitialized = true;
    }

    public void showConfigurationTab() {
        for (int i = 0; i < tabs.getTabCount(); i++) {
            if ("Configuration".equals(tabs.getTitleAt(i))) {
                tabs.setSelectedIndex(i);
                return;
            }
        }
    }

    private void loadGeneralSettings() {
        userNameField.setText(context.getSettingsService().get("general.userName", AppConfig.getUserName()));
        selectComboItem(languageCombo, context.getSettingsService().get("general.language", AppConfig.getLanguage()));
        selectComboItem(dateFormatCombo,
                context.getSettingsService().get("general.dateFormat", AppConfig.getDateFormat()));
        String startup = context.getConfigurationManager().getString("workspace.defaultPage",
                context.getSettingsService().get("general.startupPage", AppConfig.getStartupPage()));
        for (int i = 0; i < startupCombo.getItemCount(); i++) {
            StartupOption option = startupCombo.getItemAt(i);
            if (option.value.equals(startup)) {
                startupCombo.setSelectedIndex(i);
                break;
            }
        }
        setSpinnerValue(focusMinutes, context.getSettingsService().get("focus.minutes", "25"), 25);
        setSpinnerValue(shortBreakMinutes, context.getSettingsService().get("focus.shortBreakMinutes", "5"), 5);
        setSpinnerValue(longBreakMinutes, context.getSettingsService().get("focus.longBreakMinutes", "15"), 15);
        setSpinnerValue(longBreakEvery, context.getSettingsService().get("focus.longBreakEvery", "4"), 4);
        setSpinnerValue(dailyGoalMinutes, context.getSettingsService().get("focus.dailyGoalMinutes", "120"), 120);
        setSpinnerValue(countdownMinutes, context.getSettingsService().get("focus.countdownMinutes", "10"), 10);
        remindersEnabled.setSelected(
                Boolean.parseBoolean(context.getSettingsService().get("reminders.enabled", "true")));
        setSpinnerValue(reminderLead, context.getSettingsService().get("reminders.leadMinutes", "60"), 60);
        selectComboItem(focusSoundCombo,
                context.getSettingsService().get("music.focusSound", AppConfig.getFocusSound()));
        autoStartFocusSound.setSelected(
                Boolean.parseBoolean(context.getSettingsService().get("music.autoStartOnFocus", "false")));
    }

    private void loadStorageSettings() {
        dbPathField.setText(AppConfig.getDatabasePath().toAbsolutePath().toString());
        storagePathField.setText(AppConfig.getStorageDir().toAbsolutePath().toString());
        backupPathField.setText(AppConfig.getBackupDir().toAbsolutePath().toString());
        dbPathField.setCaretPosition(0);
        storagePathField.setCaretPosition(0);
        backupPathField.setCaretPosition(0);

        dbSizeValue.setText(fileSize(AppConfig.getDatabasePath()));
        try {
            librarySizeValue.setText(FileUtils.humanSize(FileUtils.directorySize(AppConfig.getStorageDir())));
        } catch (Exception e) {
            librarySizeValue.setText("Unavailable");
        }
        missingDocsValue.setText(lastLinkCheck);
        schemaVersionValue.setText(String.valueOf(readSchemaVersion()));
    }

    private void loadBackupSettings() {
        lastBackupValue.setText(formatLastBackup(context.getSettingsService().get("backup.lastAt", "Never")));
        autoBackup.setSelected(Boolean.parseBoolean(context.getSettingsService().get("backup.autoOnExit", "false")));
        setSpinnerValue(retentionCount, context.getSettingsService().get("backup.retentionCount", "5"), 5);
        Path selected = backupList.getSelectedValue();
        backupModel.clear();
        List<Path> backups = context.getSettingsService().backups();
        int selectedIndex = -1;
        for (int i = 0; i < backups.size(); i++) {
            Path backup = backups.get(i);
            backupModel.addElement(backup);
            if (selected != null && selected.equals(backup)) {
                selectedIndex = i;
            }
        }
        if (selectedIndex >= 0) {
            backupList.setSelectedIndex(selectedIndex);
        } else if (!backupModel.isEmpty()) {
            backupList.setSelectedIndex(0);
        }
        updateBackupButtons();
    }

    private void loadSecuritySettings() {
        SecurityService security = context.getSecurityService();
        boolean enabled = security.isEnabled();
        pinStatusValue.setText(enabled ? "Enabled" : "Disabled");
        pinIterationsValue.setText(enabled
                ? security.iterations() + " PBKDF2 iterations"
                : "Not configured");
        enablePinButton.setEnabled(!enabled);
        changePinButton.setEnabled(enabled);
        disablePinButton.setEnabled(enabled);
        lockNowButton.setEnabled(enabled);
    }

    private void updateBackupButtons() {
        boolean selected = backupList.getSelectedValue() != null;
        restoreButton.setEnabled(selected);
        verifyBackupButton.setEnabled(selected);
        deleteBackupButton.setEnabled(selected);
    }

    private void checkLinks() {
        checkLinksButton.setEnabled(false);
        missingDocsValue.setText("Checking...");
        SwingWorker<Integer, Void> worker = new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                int missing = 0;
                List<com.studyworkspace.model.Document> docs = context.getDocumentService().findAll();
                for (com.studyworkspace.model.Document doc : docs) {
                    if (doc.isMissing()) {
                        missing++;
                    }
                }
                return Integer.valueOf(missing);
            }

            @Override
            protected void done() {
                checkLinksButton.setEnabled(true);
                try {
                    Integer missing = get();
                    lastLinkCheck = missing + " missing";
                    missingDocsValue.setText(lastLinkCheck);
                } catch (Exception e) {
                    lastLinkCheck = "Unavailable";
                    missingDocsValue.setText(lastLinkCheck);
                    Dialogs.error(SettingsPanel.this, message(e, "Unable to check document links."));
                }
            }
        };
        worker.execute();
    }

    private void exportWorkspaceJson() {
        SwingWorker<Path, Void> worker = new SwingWorker<Path, Void>() {
            @Override
            protected Path doInBackground() throws Exception {
                return context.getExportService().exportWorkspaceJson();
            }
        };
        Dialogs.runWithProgress(this, "Exporting workspace...", worker, new java.util.function.Consumer<Path>() {
            @Override
            public void accept(Path path) {
                frame.showNotification("Workspace exported: " + path.getFileName(), false);
            }
        });
    }

    private void backupNow() {
        SwingWorker<Path, Void> worker = new SwingWorker<Path, Void>() {
            @Override
            protected Path doInBackground() throws Exception {
                return context.getSettingsService().backup();
            }
        };
        Dialogs.runWithProgress(this, "Creating backup...", worker, new java.util.function.Consumer<Path>() {
            @Override
            public void accept(Path path) {
                loadBackupSettings();
                loadStorageSettings();
                frame.showNotification("Backup created: " + path.getFileName(), false);
            }
        });
    }

    private void verifySelectedBackup() {
        final Path selected = backupList.getSelectedValue();
        if (selected == null) {
            Dialogs.error(this, "Select a backup to verify.");
            return;
        }
        SwingWorker<String, Void> worker = new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return context.getSettingsService().verifyBackup(selected);
            }
        };
        Dialogs.runWithProgress(this, "Verifying backup...", worker, new java.util.function.Consumer<String>() {
            @Override
            public void accept(String result) {
                frame.showNotification(result, false);
            }
        });
    }

    private void restoreSelectedBackup() {
        final Path selected = backupList.getSelectedValue();
        if (selected == null) {
            Dialogs.error(this, "Select a backup to restore.");
            return;
        }
        if (!Dialogs.confirm(this, "Restore backup", "Restore from backup '" + selected.getFileName() + "'?")) {
            return;
        }
        if (!Dialogs.confirm(this, "Confirm restore",
                "This will overwrite the current database with the selected backup. Continue?")) {
            return;
        }
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                context.getSettingsService().restore(selected);
                return null;
            }
        };
        Dialogs.runWithProgress(this, "Restoring backup...", worker, new java.util.function.Consumer<Void>() {
            @Override
            public void accept(Void value) {
                String theme = context.getSettingsService().get("appearance.theme", "light");
                ThemeManager.apply(theme);
                SwingUtilities.updateComponentTreeUI(frame);
                frame.revalidate();
                frame.repaint();
                refresh();
                frame.refreshAll();
                frame.showNotification("Backup restored", false);
            }
        });
    }

    private void deleteSelectedBackup() {
        final Path selected = backupList.getSelectedValue();
        if (selected == null) {
            Dialogs.error(this, "Select a backup to delete.");
            return;
        }
        if (!Dialogs.confirm(this, "Delete backup",
                "Permanently delete backup '" + selected.getFileName() + "'?\nThis cannot be undone.")) {
            return;
        }
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                context.getSettingsService().deleteBackup(selected);
                return null;
            }
        };
        Dialogs.runWithProgress(this, "Deleting backup...", worker, new java.util.function.Consumer<Void>() {
            @Override
            public void accept(Void value) {
                loadBackupSettings();
                loadStorageSettings();
                frame.showNotification("Backup deleted", false);
            }
        });
    }

    private void browseDirectory(String settingsKey, JTextField field) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select folder");
        String current = field.getText();
        if (current != null && !current.trim().isEmpty()) {
            File currentFile = new File(current.trim());
            if (currentFile.exists()) {
                chooser.setSelectedFile(currentFile);
            }
        }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File selected = chooser.getSelectedFile();
        if (selected == null) {
            return;
        }
        try {
            context.getSettingsService().set(settingsKey, selected.getAbsolutePath());
            loadStorageSettings();
            loadBackupSettings();
            frame.showNotification("Storage path updated", false);
        } catch (Exception e) {
            Dialogs.error(this, message(e, "Unable to update path."));
        }
    }

    private int readSchemaVersion() {
        try (Connection connection = DatabaseManager.get().newConnection()) {
            return DatabaseInitializer.currentVersion(connection);
        } catch (Exception e) {
            return 0;
        }
    }

    private void addPathRow(JPanel panel, int row, String label, final JTextField field, final String key,
            boolean browseEnabled) {
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridx = 0;
        labelGbc.gridy = row;
        labelGbc.anchor = GridBagConstraints.WEST;
        labelGbc.insets = new Insets(0, 0, 10, 12);
        panel.add(Ui.muted(label), labelGbc);

        GridBagConstraints fieldGbc = new GridBagConstraints();
        fieldGbc.gridx = 1;
        fieldGbc.gridy = row;
        fieldGbc.gridwidth = browseEnabled ? 1 : 2;
        fieldGbc.weightx = 1;
        fieldGbc.fill = GridBagConstraints.HORIZONTAL;
        fieldGbc.insets = new Insets(0, 0, 10, 8);
        panel.add(field, fieldGbc);

        if (browseEnabled) {
            JButton browse = Ui.ghost("Browse", Icons.get("folder", 16));
            browse.addActionListener(e -> browseDirectory(key, field));
            GridBagConstraints btnGbc = new GridBagConstraints();
            btnGbc.gridx = 2;
            btnGbc.gridy = row;
            btnGbc.insets = new Insets(0, 0, 10, 0);
            panel.add(browse, btnGbc);
        }
    }

    private void addStatRow(JPanel panel, int row, String label, JLabel value) {
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridx = 0;
        labelGbc.gridy = row;
        labelGbc.anchor = GridBagConstraints.WEST;
        labelGbc.insets = new Insets(0, 0, 8, 12);
        panel.add(Ui.muted(label), labelGbc);

        GridBagConstraints valueGbc = new GridBagConstraints();
        valueGbc.gridx = 1;
        valueGbc.gridy = row;
        valueGbc.weightx = 1;
        valueGbc.anchor = GridBagConstraints.WEST;
        valueGbc.insets = new Insets(0, 0, 8, 0);
        panel.add(value, valueGbc);
    }

    private void addFormRow(JPanel panel, int row, String label, JComponent field) {
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridx = 0;
        labelGbc.gridy = row;
        labelGbc.anchor = GridBagConstraints.WEST;
        labelGbc.insets = new Insets(0, 0, 10, 12);
        panel.add(Ui.muted(label), labelGbc);

        GridBagConstraints fieldGbc = new GridBagConstraints();
        fieldGbc.gridx = 1;
        fieldGbc.gridy = row;
        fieldGbc.weightx = 1;
        fieldGbc.fill = GridBagConstraints.HORIZONTAL;
        fieldGbc.insets = new Insets(0, 0, 10, 0);
        panel.add(field, fieldGbc);
    }

    private void addInfoRow(JPanel panel, int row, String label, String value) {
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridx = 0;
        labelGbc.gridy = row;
        labelGbc.anchor = GridBagConstraints.NORTHWEST;
        labelGbc.insets = new Insets(0, 0, 8, 12);
        panel.add(Ui.muted(label), labelGbc);

        GridBagConstraints valueGbc = new GridBagConstraints();
        valueGbc.gridx = 1;
        valueGbc.gridy = row;
        valueGbc.weightx = 1;
        valueGbc.fill = GridBagConstraints.HORIZONTAL;
        valueGbc.anchor = GridBagConstraints.WEST;
        valueGbc.insets = new Insets(0, 0, 8, 0);
        JLabel valueLabel = new JLabel("<html>" + escapeHtml(value) + "</html>");
        panel.add(valueLabel, valueGbc);
    }

    private JLabel text(String html) {
        JLabel label = new JLabel("<html>" + html + "</html>");
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 13f));
        label.setVerticalAlignment(SwingConstants.TOP);
        return label;
    }

    private void addFullWidthRow(JPanel panel, int row, JComponent component) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(0, 0, 10, 0);
        panel.add(component, gbc);
    }

    private JPanel tabContent() {
        JPanel panel = new ScrollablePanel(new GridBagLayout());
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(12, 12, 12, 12));
        return panel;
    }

    private RoundPanel sectionCard(String title, String subtitle) {
        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 12));
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        JLabel titleLabel = Ui.title(title);
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        heading.add(titleLabel);
        if (subtitle != null && !subtitle.isEmpty()) {
            JTextArea sub = new WrappedText(subtitle);
            sub.setAlignmentX(Component.LEFT_ALIGNMENT);
            heading.add(Box.createVerticalStrut(2));
            heading.add(sub);
        }
        card.add(heading, BorderLayout.NORTH);
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        card.add(body, BorderLayout.CENTER);
        card.putClientProperty("sectionBody", body);
        return card;
    }

    private JPanel sectionBody(RoundPanel card) {
        return (JPanel) card.getClientProperty("sectionBody");
    }

    private void addSection(JPanel content, JComponent component, int row) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(row == 0 ? 0 : 12, 0, 0, 0);
        content.add(component, gbc);
    }

    private void addSpacer(JPanel content, int row) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weighty = 1;
        gbc.fill = GridBagConstraints.VERTICAL;
        content.add(Box.createVerticalGlue(), gbc);
    }

    private JScrollPane wrapTab(JComponent content) {
        JScrollPane scroll = Ui.scroll(content);
        scroll.getVerticalScrollBar().setUnitIncrement(40);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        return scroll;
    }

    private static JTextField readOnlyField() {
        JTextField field = new JTextField();
        field.setEditable(false);
        field.setFocusable(false);
        return field;
    }

    private static JLabel valueLabel() {
        JLabel label = new JLabel();
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 13f));
        return label;
    }

    private boolean hasGeneralFocus() {
        if (userNameField.isFocusOwner()) {
            return true;
        }
        if (languageCombo.isPopupVisible() || dateFormatCombo.isPopupVisible() || startupCombo.isPopupVisible()) {
            return true;
        }
        return focusMinutes.isFocusOwner() || shortBreakMinutes.isFocusOwner() || longBreakMinutes.isFocusOwner()
                || longBreakEvery.isFocusOwner() || dailyGoalMinutes.isFocusOwner()
                || countdownMinutes.isFocusOwner() || reminderLead.isFocusOwner();
    }

    private static int spinnerValue(JSpinner spinner) {
        Object value = spinner.getValue();
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private static void setSpinnerValue(JSpinner spinner, String value, int fallback) {
        try {
            spinner.setValue(Integer.valueOf(value.trim()));
        } catch (RuntimeException e) {
            spinner.setValue(Integer.valueOf(fallback));
        }
    }

    private static void selectComboItem(JComboBox<String> combo, String value) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (String.valueOf(combo.getItemAt(i)).equalsIgnoreCase(value)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private static String fileSize(Path path) {
        try {
            if (path != null && Files.exists(path)) {
                return FileUtils.humanSize(Files.size(path));
            }
        } catch (IOException ignored) {
        }
        return "Unavailable";
    }

    private static String formatLastBackup(String value) {
        if (value == null || value.trim().isEmpty() || "Never".equalsIgnoreCase(value.trim())) {
            return "Never";
        }
        try {
            return BACKUP_TIME.format(Instant.parse(value.trim()));
        } catch (Exception e) {
            return value;
        }
    }

    private static String message(Exception e, String fallback) {
        String msg = e.getMessage();
        return msg == null || msg.trim().isEmpty() ? fallback : msg;
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static final class WrappedText extends JTextArea {
        private WrappedText(String text) {
            super(text == null ? "" : text);
            setEditable(false);
            setFocusable(false);
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(false);
            setBorder(null);
            updateAppearance();
        }

        @Override
        public void updateUI() {
            super.updateUI();
            updateAppearance();
        }

        private void updateAppearance() {
            setFont(getFont().deriveFont(Font.PLAIN, 13f));
            setForeground(ThemeManager.muted());
        }
    }

    private static final class ScrollablePanel extends JPanel implements Scrollable {
        private ScrollablePanel(LayoutManager layout) {
            super(layout);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return orientation == SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private static final class StartupOption {
        final String label;
        final String value;

        StartupOption(String label, String value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final class BackupCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
                boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof Path) {
                Path path = (Path) value;
                String size = "Unavailable";
                String time = "Unknown time";
                try {
                    if (Files.exists(path)) {
                        size = FileUtils.humanSize(Files.size(path));
                        time = BACKUP_TIME.format(Files.getLastModifiedTime(path).toInstant());
                    }
                } catch (IOException ignored) {
                }
                setText(path.getFileName() + "  •  " + size + "  •  " + time);
                setToolTipText(path.toAbsolutePath().toString());
            }
            setBorder(new EmptyBorder(8, 10, 8, 10));
            return this;
        }
    }
}
