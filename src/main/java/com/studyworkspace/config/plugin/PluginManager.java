package com.studyworkspace.config.plugin;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;

import com.studyworkspace.command.CommandRegistry;

public final class PluginManager implements AutoCloseable {
    private final Path pluginsDir;
    private final CommandRegistry commands;
    private final List<PluginInfo> plugins = new ArrayList<PluginInfo>();
    private final Map<String, PluginConfigStore> stores = new LinkedHashMap<String, PluginConfigStore>();
    private final Map<String, WorkspaceRegistry> workspaces = new LinkedHashMap<String, WorkspaceRegistry>();
    private final Map<String, ThemeRegistry> themes = new LinkedHashMap<String, ThemeRegistry>();
    private final List<StudySpacePlugin> activePlugins = new ArrayList<StudySpacePlugin>();
    private final Object lock = new Object();

    private URLClassLoader loader;
    private volatile boolean loaded;

    public PluginManager(Path pluginsDir, CommandRegistry commands) {
        this.pluginsDir = pluginsDir.toAbsolutePath().normalize();
        this.commands = commands;
    }

    public Path pluginsDir() {
        return pluginsDir;
    }

    public boolean isLoaded() {
        return loaded;
    }

    public List<PluginInfo> plugins() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<PluginInfo>(plugins));
        }
    }

    public List<WorkspaceRegistry.WorkspaceItem> workspaceItems() {
        List<WorkspaceRegistry.WorkspaceItem> items = new ArrayList<WorkspaceRegistry.WorkspaceItem>();
        synchronized (lock) {
            for (WorkspaceRegistry registry : workspaces.values()) {
                items.addAll(registry.items());
            }
        }
        return Collections.unmodifiableList(items);
    }

    public List<ThemeRegistry> themeRegistries() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<ThemeRegistry>(themes.values()));
        }
    }

    public void loadAll() {
        synchronized (lock) {
            if (loaded) {
                return;
            }
            loaded = true;
        }
        List<URL> urls = new ArrayList<URL>();
        try {
            Files.createDirectories(pluginsDir);
            if (Files.isDirectory(pluginsDir)) {
                try (java.util.stream.Stream<Path> stream = Files.list(pluginsDir)) {
                    stream.filter(Files::isRegularFile)
                            .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".jar"))
                            .sorted()
                            .forEach(path -> {
                                try {
                                    urls.add(path.toUri().toURL());
                                } catch (IOException e) {
                                    addError("(classpath)", path.toString(),
                                            "Unable to read plugin jar: " + e.getMessage());
                                }
                            });
                }
            }
        } catch (IOException e) {
            addError("(plugins)", pluginsDir.toString(), "Unable to read plugin directory: " + e.getMessage());
            return;
        }

        URLClassLoader classLoader = new URLClassLoader(urls.toArray(new URL[urls.size()]),
                PluginManager.class.getClassLoader());
        synchronized (lock) {
            loader = classLoader;
        }
        ServiceLoader<StudySpacePlugin> service;
        try {
            service = ServiceLoader.load(StudySpacePlugin.class, classLoader);
        } catch (RuntimeException | ServiceConfigurationError e) {
            addError("(service)", pluginsDir.toString(), "Unable to load plugins: " + e.getMessage());
            return;
        }
        Iterator<StudySpacePlugin> iterator = service.iterator();
        while (true) {
            StudySpacePlugin plugin;
            try {
                if (!iterator.hasNext()) {
                    break;
                }
                plugin = iterator.next();
            } catch (ServiceConfigurationError e) {
                addError("(service)", pluginsDir.toString(), "Invalid plugin: " + e.getMessage());
                break;
            }
            activate(plugin);
        }
    }

    private void activate(StudySpacePlugin plugin) {
        String id;
        String name;
        String version;
        try {
            id = plugin.id() == null ? "" : plugin.id().trim();
            name = plugin.name() == null ? id : plugin.name();
            version = plugin.version() == null ? "" : plugin.version();
        } catch (RuntimeException e) {
            addError("(unknown)", pluginsDir.toString(), "Plugin metadata failed: " + e.getMessage());
            return;
        }
        if (!id.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
            addError(id, pluginsDir.toString(), "Invalid plugin id.");
            return;
        }
        synchronized (lock) {
            for (PluginInfo existing : plugins) {
                if (existing.id().equals(id)) {
                    addError(id, pluginsDir.toString(), "Duplicate plugin id.");
                    return;
                }
            }
        }
        List<String> existingCommands = new ArrayList<String>();
        for (com.studyworkspace.command.Command command : commands.commands()) {
            existingCommands.add(command.id());
        }
        PluginConfigStore store = new PluginConfigStore(id, pluginsDir.resolve(id + ".json"));
        ThemeRegistry themeRegistry = new ThemeRegistry(id);
        WorkspaceRegistry workspace = new WorkspaceRegistry(id);
        PluginContext context = new PluginContext(id, commands, store, themeRegistry, workspace, pluginsDir);
        try {
            plugin.activate(context);
            synchronized (lock) {
                activePlugins.add(plugin);
                stores.put(id, store);
                workspaces.put(id, workspace);
                themes.put(id, themeRegistry);
                plugins.add(new PluginInfo(id, name, version, pluginsDir.toString(), null));
            }
        } catch (Throwable e) {
            store.close();
            String prefix = "plugin." + id + ".";
            for (com.studyworkspace.command.Command command : commands.commands()) {
                if (!existingCommands.contains(command.id()) && command.id().startsWith(prefix)) {
                    commands.unregister(command.id());
                }
            }
            addError(id, pluginsDir.toString(), "Activation failed: " + describe(e));
        }
    }

    private void addError(String id, String location, String message) {
        synchronized (lock) {
            plugins.add(new PluginInfo(id, id, "", location, message));
        }
    }

    private String describe(Throwable error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty() ? error.getClass().getSimpleName() : message;
    }

    @Override
    public void close() {
        List<StudySpacePlugin> active;
        synchronized (lock) {
            active = new ArrayList<StudySpacePlugin>(activePlugins);
            activePlugins.clear();
        }
        Collections.reverse(active);
        for (StudySpacePlugin plugin : active) {
            try {
                plugin.deactivate();
            } catch (Exception e) {
                System.err.println("Plugin deactivate failed: " + describe(e));
            }
        }
        synchronized (lock) {
            for (PluginConfigStore store : stores.values()) {
                store.close();
            }
            stores.clear();
            URLClassLoader classLoader = loader;
            loader = null;
            if (classLoader != null) {
                try {
                    classLoader.close();
                } catch (IOException ignored) {
                }
            }
        }
    }
}
