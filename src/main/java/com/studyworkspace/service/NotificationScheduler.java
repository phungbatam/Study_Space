package com.studyworkspace.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.studyworkspace.model.NotificationJob;

public class NotificationScheduler {
    private final NotificationService notificationService;
    private final ScheduledExecutorService executor;
    private volatile Consumer<NotificationJob> listener;
    private volatile boolean running;

    public NotificationScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "studyspace-notifications");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void setListener(Consumer<NotificationJob> listener) {
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public void start() {
        start(30);
    }

    public synchronized void start(long periodSeconds) {
        if (running) {
            return;
        }
        running = true;
        executor.scheduleWithFixedDelay(this::tickSafely, 0, Math.max(5, periodSeconds), TimeUnit.SECONDS);
    }

    public synchronized void stop() {
        running = false;
        executor.shutdownNow();
    }

    public List<NotificationJob> tick(LocalDateTime now) {
        List<NotificationJob> delivered = notificationService.deliverDue(now);
        Consumer<NotificationJob> current = listener;
        if (current != null) {
            for (NotificationJob job : delivered) {
                current.accept(job);
            }
        }
        return delivered;
    }

    public void tick() {
        tick(LocalDateTime.now());
    }

    private void tickSafely() {
        try {
            tick();
        } catch (RuntimeException ignored) {
            // A failing tick must not stop the scheduler thread.
        }
    }
}
