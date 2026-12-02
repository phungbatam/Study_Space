package com.studyworkspace.config;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ConfigurationMigration {
    public static final int CURRENT_VERSION = 1;

    public int version(Map<String, Object> root) {
        if (root == null) {
            return 0;
        }
        Object value = root.get("schemaVersion");
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    public Map<String, Object> migrate(Map<String, Object> flat, int fromVersion) {
        Map<String, Object> result = new LinkedHashMap<String, Object>(flat);
        if (fromVersion < 1) {
            migrateLegacyFlatKeys(result);
        }
        return result;
    }

    private void migrateLegacyFlatKeys(Map<String, Object> flat) {
        move(flat, "theme", "appearance.theme");
        move(flat, "accent", "appearance.accent");
        move(flat, "fontSize", "appearance.fontScale");
        move(flat, "fontFamily", "appearance.fontFamily");
        move(flat, "density", "appearance.density");
        move(flat, "sidebarVisible", "workspace.sidebarVisible");
        move(flat, "defaultPage", "workspace.defaultPage");
        move(flat, "navOrder", "workspace.navOrder");
        move(flat, "navHidden", "workspace.navHidden");
        move(flat, "autoSave", "behavior.autoSave");
        move(flat, "confirmBeforeExit", "behavior.confirmBeforeExit");
        move(flat, "hotReload", "behavior.hotReload");
    }

    private void move(Map<String, Object> flat, String legacyKey, String newKey) {
        if (flat.containsKey(legacyKey) && !flat.containsKey(newKey)) {
            flat.put(newKey, flat.remove(legacyKey));
        }
    }
}
