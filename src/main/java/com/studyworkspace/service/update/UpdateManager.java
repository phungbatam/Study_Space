package com.studyworkspace.service.update;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import javax.swing.SwingUtilities;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.service.SettingsService;

public final class UpdateManager {
    public static final long CHECK_INTERVAL_MS = UpdateSettings.CHECK_INTERVAL_MS;

    public interface CheckCallback {
        void done(UpdateInfo info, String error);
    }

    public interface DownloadCallback {
        void done(Path file, String error);
    }

    private final UpdateSettings settings;
    private final AppEventBus eventBus;
    private final UpdateChecker checker;
    private final UpdateDownloader downloader;
    private final ExecutorService executor;
    private volatile UpdateInfo available;
    private volatile UpdateSignature.Result availableSignature;
    private volatile boolean busy;

    public UpdateManager(SettingsService settingsService, AppEventBus eventBus) {
        this(settingsService, eventBus, new UpdateChecker(), new UpdateDownloader());
    }

    public UpdateManager(SettingsService settingsService, AppEventBus eventBus,
                         UpdateChecker checker, UpdateDownloader downloader) {
        this.settings = new UpdateSettings(settingsService);
        this.eventBus = eventBus;
        this.checker = checker;
        this.downloader = downloader;
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "StudySpace-Update");
            thread.setDaemon(true);
            return thread;
        };
        this.executor = Executors.newSingleThreadExecutor(factory);
    }

    public UpdateSettings settings() {
        return settings;
    }

    public boolean busy() {
        return busy;
    }

    public UpdateInfo available() {
        return available;
    }

    public void checkAsync(final CheckCallback callback) {
        if (busy) {
            return;
        }
        busy = true;
        executor.submit(() -> {
            UpdateInfo result = null;
            String error = null;
            try {
                result = checker.check(settings.beta());
                if (result != null && !VersionInfo.isNewer(result.version(), VersionInfo.version())) {
                    result = null;
                }
                available = result;
                availableSignature = result == null ? null : UpdateSignature.verify(result);
                settings.setLastCheck(System.currentTimeMillis());
                publish();
            } catch (IOException e) {
                error = message(e, "Unable to check for updates.");
            } catch (RuntimeException e) {
                error = message(e, "Unable to check for updates.");
            } finally {
                busy = false;
            }
            final UpdateInfo finalResult = result;
            final String finalError = error;
            SwingUtilities.invokeLater(() -> {
                if (callback != null) {
                    callback.done(finalResult, finalError);
                }
            });
        });
    }

    public void downloadAsync(final UpdateInfo info, final UpdateDownloader.Progress progress,
                              final DownloadCallback callback) {
        if (busy || info == null || !info.hasUpdatePackage()) {
            if (callback != null) {
                SwingUtilities.invokeLater(() -> callback.done(null,
                        "Release metadata does not contain a verified update package."));
            }
            return;
        }
        final UpdateSignature.Result signature = UpdateSignature.verify(info);
        if (!signature.verified()) {
            if (callback != null) {
                SwingUtilities.invokeLater(() -> callback.done(null, signature.message()));
            }
            return;
        }
        busy = true;
        executor.submit(() -> {
            Path result = null;
            String error = null;
            try {
                result = downloader.download(info.updateAsset(), UpdateInstaller.downloadDir(), progress);
                UpdateVerifier.verify(result, info.updateAsset().sha256());
                UpdateVerifier.validateArchive(result);
            } catch (IOException e) {
                error = message(e, "Unable to download the update.");
            } catch (RuntimeException e) {
                error = message(e, "Unable to download the update.");
            } finally {
                busy = false;
            }
            final Path finalResult = result;
            final String finalError = error;
            SwingUtilities.invokeLater(() -> {
                if (callback != null) {
                    callback.done(finalResult, finalError);
                }
            });
        });
    }

    public void cancelDownload() {
        downloader.cancel();
    }

    public void install(UpdateInfo info, Path packageFile) throws IOException {
        if (info == null) {
            throw new IOException("No update metadata was provided");
        }
        if (!info.isNewerThan(VersionInfo.version())) {
            throw new IOException("This update is not newer than the installed version (downgrade rejected)");
        }
        UpdateSignature.Result signature = UpdateSignature.verify(info);
        if (!signature.verified()) {
            throw new IOException(signature.message());
        }
        UpdateInstaller.prepare(info, packageFile);
    }

    public UpdateSignature.Result signature(UpdateInfo info) {
        UpdateInfo cachedInfo = available;
        UpdateSignature.Result cached = availableSignature;
        if (info != null && info == cachedInfo && cached != null) {
            return cached;
        }
        return UpdateSignature.verify(info);
    }

    public void snooze(UpdateInfo info) {
        if (info != null) {
            settings.snooze(info.version());
            publish();
        }
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private void publish() {
        if (eventBus != null) {
            eventBus.publish(DataEvents.UPDATES);
        }
    }

    private static String message(Exception e, String fallback) {
        return e.getMessage() == null || e.getMessage().trim().isEmpty() ? fallback : e.getMessage();
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }
}
