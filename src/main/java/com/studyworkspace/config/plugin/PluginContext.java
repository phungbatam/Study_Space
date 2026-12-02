package com.studyworkspace.config.plugin;

import java.nio.file.Path;

import com.studyworkspace.command.Command;
import com.studyworkspace.command.CommandRegistry;

public final class PluginContext {
    private final String pluginId;
    private final CommandRegistry commands;
    private final PluginConfigStore configuration;
    private final ThemeRegistry themes;
    private final WorkspaceRegistry workspace;
    private final Path pluginDirectory;

    PluginContext(String pluginId, CommandRegistry commands, PluginConfigStore configuration,
            ThemeRegistry themes, WorkspaceRegistry workspace, Path pluginDirectory) {
        this.pluginId = pluginId;
        this.commands = commands;
        this.configuration = configuration;
        this.themes = themes;
        this.workspace = workspace;
        this.pluginDirectory = pluginDirectory;
    }

    public String pluginId() {
        return pluginId;
    }

    public CommandRegistry commands() {
        return commands;
    }

    public PluginConfigStore config() {
        return configuration;
    }

    public PluginConfigStore configuration() {
        return configuration;
    }

    public ThemeRegistry theme() {
        return themes;
    }

    public ThemeRegistry themes() {
        return themes;
    }

    public WorkspaceRegistry workspace() {
        return workspace;
    }

    public Path pluginDirectory() {
        return pluginDirectory;
    }

    public void registerCommand(String id, String title, String category, String description, String keywords,
            String defaultChord, Runnable action) {
        String value = id == null ? "" : id.trim();
        String prefix = "plugin." + pluginId + ".";
        String commandId = value.startsWith(prefix) ? value : prefix + value;
        commands.register(new Command(commandId, title, category, description, keywords, defaultChord, action));
    }

    public void log(String message) {
        System.out.println("[plugin:" + pluginId + "] " + message);
    }
}
