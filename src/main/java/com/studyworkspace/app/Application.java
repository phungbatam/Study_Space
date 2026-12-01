package com.studyworkspace.app;

import javax.swing.SwingUtilities;

import com.studyworkspace.config.AppConfig;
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
        final UpdateInstaller.Status updateStatus = UpdateInstaller.consumeStatus();
        Localization.install();
        ThemeManager.apply(AppConfig.getTheme());
        SwingUtilities.invokeLater(() -> {
            AppContext context = new AppContext();
            SecurityService security = context.getSecurityService();
            if (security.isEnabled() && !SecurityDialog.unlock(null, security)) {
                System.exit(0);
                return;
            }
            MainFrame frame = new MainFrame(context);
            frame.setVisible(true);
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
