package com.studyworkspace.app;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

public final class AppEventBus {
    private final List<Consumer<String>> listeners = new CopyOnWriteArrayList<Consumer<String>>();

    public void subscribe(Consumer<String> listener) {
        listeners.add(listener);
    }

    public void unsubscribe(Consumer<String> listener) {
        listeners.remove(listener);
    }

    public void publish(String entity) {
        SwingUtilities.invokeLater(() -> {
            for (Consumer<String> listener : listeners) {
                listener.accept(entity);
            }
        });
    }
}
