package com.studyworkspace.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigurationRegistry {
    private final ConfigurationSchema core = new ConfigurationSchema("core");
    private final Map<String, ConfigurationSchema> pluginSchemas =
            new LinkedHashMap<String, ConfigurationSchema>();

    public static ConfigurationRegistry createDefault() {
        ConfigurationRegistry registry = new ConfigurationRegistry();
        registry.defineDefaults();
        return registry;
    }

    public ConfigurationSchema core() {
        return core;
    }

    public ConfigDefinition register(ConfigDefinition definition) {
        return core.add(definition);
    }

    public ConfigDefinition registerForPlugin(String pluginId, ConfigDefinition definition) {
        if (pluginId == null || pluginId.trim().isEmpty()) {
            throw new IllegalArgumentException("Plugin id is required.");
        }
        String expectedPrefix = "plugin." + pluginId + ".";
        if (!definition.key().startsWith(expectedPrefix)) {
            throw new IllegalArgumentException("Plugin '" + pluginId + "' may only define keys starting with '"
                    + expectedPrefix + "'.");
        }
        schemaForPlugin(pluginId).add(definition);
        return definition;
    }

    public ConfigurationSchema schemaForPlugin(String pluginId) {
        ConfigurationSchema schema = pluginSchemas.get(pluginId);
        if (schema == null) {
            schema = new ConfigurationSchema(pluginId);
            pluginSchemas.put(pluginId, schema);
        }
        return schema;
    }

    public ConfigDefinition get(String key) {
        ConfigDefinition definition = core.get(key);
        if (definition != null) {
            return definition;
        }
        for (ConfigurationSchema schema : pluginSchemas.values()) {
            definition = schema.get(key);
            if (definition != null) {
                return definition;
            }
        }
        return null;
    }

    public Collection<ConfigDefinition> definitions() {
        List<ConfigDefinition> all = new ArrayList<ConfigDefinition>(core.definitions());
        for (ConfigurationSchema schema : pluginSchemas.values()) {
            all.addAll(schema.definitions());
        }
        return all;
    }

    public List<String> categories() {
        List<String> categories = new ArrayList<String>(core.categories());
        for (ConfigurationSchema schema : pluginSchemas.values()) {
            for (String category : schema.categories()) {
                if (!categories.contains(category)) {
                    categories.add(category);
                }
            }
        }
        return categories;
    }

    private void defineDefaults() {
        core.enumeration("appearance.theme", "light", new String[] { "light", "dark", "system" },
                "Appearance", "Theme", "Light, dark or follow the operating system.", "appearance.theme");
        core.enumeration("appearance.accent", "Indigo",
                new String[] { "Indigo", "Ocean", "Emerald", "Violet", "Rose", "Amber" },
                "Appearance", "Accent color", "Named accent used across buttons and highlights.",
                "appearance.accent");
        core.color("appearance.accentColor", "", "Appearance", "Custom accent",
                "Optional #RRGGBB color that overrides the named accent.", "appearance.accentColor");
        core.enumeration("appearance.density", "Comfortable",
                new String[] { "Compact", "Comfortable", "Spacious" },
                "Appearance", "Density", "Controls row heights and spacing.", "appearance.density");
        core.integer("appearance.fontScale", 100, 80, 160, "Appearance", "Font scale",
                "Text size as a percentage.", "appearance.fontScale");
        core.string("appearance.fontFamily", "", "Appearance", "Font family",
                "Leave empty to use the platform default font.", "appearance.fontFamily");
        core.integer("appearance.sidebarWidth", 232, 180, 360, "Appearance", "Sidebar width",
                "Preferred width of the navigation sidebar in pixels.", null);

        core.bool("workspace.sidebarVisible", true, "Workspace", "Show sidebar",
                "Toggle the navigation sidebar.", "workspace.sidebarVisible");
        core.enumeration("workspace.defaultPage", "home",
                new String[] { "home", "calendar", "timetable", "study", "focus", "insights", "music", "settings" },
                "Workspace", "Default page", "Page shown when StudySpace starts.", "general.startupPage");
        core.list("workspace.navOrder", Arrays.asList("home", "calendar", "timetable", "study", "focus", "insights",
                "music", "settings"), "Workspace", "Navigation order",
                "Comma separated page ids in sidebar order.", null);
        core.list("workspace.navHidden", new ArrayList<String>(), "Workspace", "Hidden navigation items",
                "Comma separated page ids hidden from the sidebar.", null);
        core.bool("workspace.restoreLastPage", false, "Workspace", "Restore last page",
                "Reopen the last visited page instead of the default page.", null);

        core.bool("behavior.autoSave", true, "Behavior", "Auto save",
                "Persist configuration changes automatically.", "behavior.autoSave");
        core.bool("behavior.confirmBeforeExit", false, "Behavior", "Confirm before exit",
                "Ask before closing the main window.", "behavior.confirmBeforeExit");
        core.bool("behavior.hotReload", true, "Behavior", "Watch configuration files",
                "Reload configuration automatically when files change on disk.", "behavior.hotReload");
    }

}
