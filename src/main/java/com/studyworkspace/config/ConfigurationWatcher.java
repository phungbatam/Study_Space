package com.studyworkspace.config;

import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.concurrent.TimeUnit;

public final class ConfigurationWatcher implements AutoCloseable {
    public interface Listener {
        void onConfigurationChanged();
    }

    private final Path baseDir;
    private final Listener listener;
    private final long debounceMillis;
    private final Object signal = new Object();

    private volatile boolean running;
    private volatile boolean pending;
    private volatile long pendingSince;
    private WatchService watchService;
    private Thread thread;

    public ConfigurationWatcher(Path baseDir, Listener listener) {
        this(baseDir, listener, 350L);
    }

    public ConfigurationWatcher(Path baseDir, Listener listener, long debounceMillis) {
        this.baseDir = baseDir.toAbsolutePath().normalize();
        this.listener = listener;
        this.debounceMillis = Math.max(50L, debounceMillis);
    }

    public synchronized void start() throws IOException {
        if (running) {
            return;
        }
        watchService = FileSystems.getDefault().newWatchService();
        register(baseDir);
        register(baseDir.resolve("profiles"));
        register(baseDir.resolve("plugins"));
        running = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "studyspace-config-watch");
        thread.setDaemon(true);
        thread.start();
    }

    private void register(Path directory) throws IOException {
        if (Files.isDirectory(directory)) {
            directory.register(watchService, StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE);
        }
    }

    private void loop() {
        while (running) {
            WatchKey key;
            try {
                key = watchService.poll(200L, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                break;
            } catch (ClosedWatchServiceException e) {
                break;
            }
            if (key != null) {
                if (isRelevant(key)) {
                    synchronized (signal) {
                        pending = true;
                        pendingSince = System.currentTimeMillis();
                    }
                }
                key.reset();
            }
            boolean fire = false;
            synchronized (signal) {
                if (pending && System.currentTimeMillis() - pendingSince >= debounceMillis) {
                    pending = false;
                    fire = true;
                }
            }
            if (fire) {
                try {
                    listener.onConfigurationChanged();
                } catch (RuntimeException e) {
                    System.err.println("Configuration watcher listener failed: " + e.getMessage());
                }
            }
        }
    }

    private boolean isRelevant(WatchKey key) {
        for (WatchEvent<?> event : key.pollEvents()) {
            if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                return true;
            }
            Object context = event.context();
            if (!(context instanceof Path)) {
                continue;
            }
            String name = ((Path) context).getFileName().toString();
            if (name.endsWith(".json") || "active-profile.txt".equals(name)) {
                return true;
            }
        }
        return false;
    }

    public boolean isRunning() {
        return running;
    }

    @Override
    public void close() {
        running = false;
        WatchService service = watchService;
        if (service != null) {
            try {
                service.close();
            } catch (IOException ignored) {
            }
        }
        watchService = null;
        Thread worker = thread;
        if (worker != null) {
            worker.interrupt();
            try {
                worker.join(500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        thread = null;
    }
}
