package com.studyworkspace.app;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import com.studyworkspace.config.AppConfig;
import com.studyworkspace.config.plugin.PluginInfo;
import com.studyworkspace.i18n.Localization;
import com.studyworkspace.service.SecurityService;
import com.studyworkspace.service.update.UpdateInstaller;
import com.studyworkspace.service.update.UpdateManager;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.dialogs.SecurityDialog;
import com.studyworkspace.view.dialogs.UpdateDialog;

public final class Application {
    private Application() {
    }

    public static void launch() {
        AppConfig.load();
        ThemeManager.detectSystemTheme();
        final UpdateInstaller.Status updateStatus = UpdateInstaller.consumeStatus();
        Localization.install();
        SwingUtilities.invokeLater(() -> {
            AppContext context = new AppContext();
            ThemeManager.apply(context.getConfigurationManager());
            SecurityService security = context.getSecurityService();
            if (security.isEnabled() && !SecurityDialog.unlock(null, security)) {
                System.exit(0);
                return;
            }
            MainFrame frame = new MainFrame(context);
            frame.setVisible(true);
            SwingWorker<Void, Void> pluginWorker = new SwingWorker<Void, Void>() {
                @Override protected Void doInBackground() {
                    context.getPluginManager().loadAll();
                    return null;
                }

                @Override protected void done() {
                    frame.refreshPlugins();
                    int failed = 0;
                    for (PluginInfo plugin : context.getPluginManager().plugins()) {
                        if (!plugin.active()) {
                            failed++;
                        }
                    }
                    if (failed > 0) {
                        frame.showNotification(failed + " plugin(s) failed to load", true);
                    }
                }
            };
            pluginWorker.execute();
            UpdateInstaller.cleanupOldBackups();
            if (updateStatus != null) {
                if (updateStatus.success()) {
                    frame.showNotification("StudySpace updated to V" + updateStatus.version()
                            + " successfully.", false);
                } else {
                    frame.showNotification("Update failed: " + updateStatus.message(), true);
                }
                UpdateInstaller.clearStatus();
            }
            final UpdateManager updateManager = context.getUpdateManager();
            if (updateManager.settings().autoCheck()
                    && System.currentTimeMillis() - updateManager.settings().lastCheck()
                            >= UpdateManager.CHECK_INTERVAL_MS) {
                updateManager.checkAsync((info, error) -> {
                    if (error == null && info != null
                            && !info.version().equals(updateManager.settings().snoozedVersion())) {
                        UpdateDialog.open(frame, updateManager, info);
                    }
                });
            }
        });
    }
}
