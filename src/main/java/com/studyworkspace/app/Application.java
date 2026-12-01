package com.studyworkspace.app;

import javax.swing.SwingUtilities;

import com.studyworkspace.config.AppConfig;
import com.studyworkspace.i18n.Localization;
import com.studyworkspace.service.SecurityService;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.dialogs.SecurityDialog;

public final class Application {
    private Application() {
    }

    public static void launch() {
        AppConfig.load();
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
        });
    }
}
