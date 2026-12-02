package com.studyworkspace.view.dialogs;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.nio.file.Path;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.service.update.UpdateDownloader;
import com.studyworkspace.service.update.UpdateInfo;
import com.studyworkspace.service.update.UpdateInstaller;
import com.studyworkspace.service.update.UpdateManager;
import com.studyworkspace.service.update.UpdateSignature;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;

public final class UpdateDialog extends JDialog {
    private final UpdateManager manager;
    private final UpdateInfo info;
    private final MainFrame frame;
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel status = Ui.subtitle("Ready to download.");
    private final JButton updateButton = Ui.primary("Update now", Icons.get("download", 16, java.awt.Color.WHITE));
    private final JButton laterButton = Ui.ghost("Remind me later", Icons.get("clock", 16));

    private UpdateDialog(Frame owner, MainFrame frame, UpdateManager manager, UpdateInfo info) {
        super(owner, "STUDYSPACE UPDATE AVAILABLE", true);
        this.manager = manager;
        this.info = info;
        this.frame = frame;
        setBackground(ThemeManager.surface());
        setSize(640, 560);
        setMinimumSize(new Dimension(560, 480));
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeUpdate");
        getRootPane().getActionMap().put("closeUpdate", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dispose();
            }
        });
        setContentPane(buildContent());
    }

    public static void open(MainFrame frame, UpdateManager manager, UpdateInfo info) {
        Frame owner = SwingUtilities.getWindowAncestor(frame) instanceof Frame
                ? (Frame) SwingUtilities.getWindowAncestor(frame) : null;
        UpdateDialog dialog = new UpdateDialog(owner, frame, manager, info);
        dialog.setVisible(true);
    }

    private JPanel buildContent() {
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(ThemeManager.surface());
        root.setBorder(new EmptyBorder(24, 26, 22, 26));

        JLabel heading = new JLabel("STUDYSPACE UPDATE AVAILABLE");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 20f));
        heading.setForeground(ThemeManager.text());
        root.add(heading, BorderLayout.NORTH);

        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 12));
        JPanel details = new JPanel(new GridBagLayout());
        details.setOpaque(false);
        int row = 0;
        addRow(details, row++, "Current version", VersionInfo.display());
        addRow(details, row++, "New version", VersionInfo.display(info.version()));
        addRow(details, row++, "Channel", info.channel());
        addRow(details, row++, "Release date", formatDate(info.publishedAt()));
        addRow(details, row++, "Download size", info.updateAsset() == null
                ? "Unavailable" : UpdateManager.formatSize(info.updateAsset().size()));
        addRow(details, row++, "Signature", UpdateSignature.statusLabel(manager.signature(info)));
        card.add(details, BorderLayout.NORTH);

        JTextArea notes = new JTextArea(info.notes().isEmpty() ? "No release notes were provided." : info.notes());
        notes.setEditable(false);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        notes.setBackground(ThemeManager.cardBackground());
        notes.setForeground(ThemeManager.text());
        notes.setBorder(new EmptyBorder(12, 12, 12, 12));
        JScrollPane notesScroll = new JScrollPane(notes);
        notesScroll.setBorder(null);
        notesScroll.setPreferredSize(new Dimension(560, 190));
        card.add(notesScroll, BorderLayout.CENTER);

        JPanel progressArea = new JPanel(new BorderLayout(0, 8));
        progressArea.setOpaque(false);
        progress.setStringPainted(true);
        progress.setValue(0);
        progressArea.add(progress, BorderLayout.NORTH);
        progressArea.add(status, BorderLayout.SOUTH);
        card.add(progressArea, BorderLayout.SOUTH);
        root.add(card, BorderLayout.CENTER);

        JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        actions.add(laterButton);
        actions.add(updateButton);
        root.add(actions, BorderLayout.SOUTH);

        if (!UpdateInstaller.supported() || !info.hasUpdatePackage()) {
            updateButton.setEnabled(false);
            status.setText(UpdateInstaller.supported()
                    ? "Release metadata does not contain a verified update package."
                    : "In-place updates are available in the installed version only.");
        } else {
            UpdateSignature.Result signature = manager.signature(info);
            if (!signature.verified()) {
                updateButton.setEnabled(false);
                status.setText(signature.message());
            }
        }
        laterButton.addActionListener(e -> {
            manager.snooze(info);
            dispose();
        });
        updateButton.addActionListener(e -> beginDownload());
        return root;
    }

    private static String formatDate(String publishedAt) {
        if (publishedAt == null || publishedAt.trim().isEmpty()) {
            return "Unknown";
        }
        try {
            return java.time.Instant.parse(publishedAt.trim())
                    .atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy"));
        } catch (RuntimeException e) {
            return publishedAt.trim();
        }
    }

    private void addRow(JPanel panel, int row, String label, String value) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(0, 12, 8, 12);
        panel.add(Ui.muted(label), constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        JLabel valueLabel = new JLabel(value);
        valueLabel.setForeground(ThemeManager.text());
        panel.add(valueLabel, constraints);
    }

    private void beginDownload() {
        updateButton.setEnabled(false);
        laterButton.setEnabled(false);
        status.setText("Downloading update package...");
        progress.setIndeterminate(true);
        manager.downloadAsync(info, (downloaded, total) -> SwingUtilities.invokeLater(() -> {
            progress.setIndeterminate(false);
            int percent = total > 0 ? (int) Math.min(100, downloaded * 100L / total) : 0;
            progress.setValue(percent);
            progress.setString(UpdateManager.formatSize(downloaded) + " / " + UpdateManager.formatSize(total));
        }), (file, error) -> {
            progress.setIndeterminate(false);
            if (error != null) {
                progress.setValue(0);
                progress.setString("");
                status.setText(error);
                updateButton.setEnabled(true);
                laterButton.setEnabled(true);
                frame.showNotification(error, true);
                return;
            }
            install(file);
        });
    }

    private void install(Path file) {
        status.setText("Verifying package...");
        progress.setValue(100);
        boolean confirmed = Dialogs.confirm(this, "INSTALL UPDATE",
                "Save your work and close StudySpace? The update will be installed automatically and the app will restart.");
        if (!confirmed) {
            status.setText("Update prepared. Use Update now to install it.");
            updateButton.setEnabled(true);
            laterButton.setEnabled(true);
            return;
        }
        try {
            manager.install(info, file);
            status.setText("Update prepared. StudySpace will now restart.");
            frame.showNotification("Installing update " + info.version(), false);
            AppConfig.save();
            frame.dispose();
            System.exit(0);
        } catch (Exception e) {
            status.setText(e.getMessage() == null ? "Unable to prepare the update." : e.getMessage());
            updateButton.setEnabled(true);
            laterButton.setEnabled(true);
            Dialogs.error(this, status.getText());
        }
    }
}
