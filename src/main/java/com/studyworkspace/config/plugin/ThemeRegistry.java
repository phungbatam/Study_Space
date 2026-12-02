package com.studyworkspace.config.plugin;

import java.awt.Color;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.studyworkspace.app.ThemeManager;

public final class ThemeRegistry {
    private final String pluginId;
    private final Map<String, Color> accents = new LinkedHashMap<String, Color>();

    ThemeRegistry(String pluginId) {
        this.pluginId = pluginId;
    }

    public String pluginId() {
        return pluginId;
    }

    public void registerAccent(String name, Color color) {
        if (name == null || name.trim().isEmpty() || color == null) {
            return;
        }
        accents.put(name.trim(), color);
        ThemeManager.registerAccent(name.trim(), color);
    }

    public Map<String, Color> accents() {
        return Collections.unmodifiableMap(new LinkedHashMap<String, Color>(accents));
    }
}
