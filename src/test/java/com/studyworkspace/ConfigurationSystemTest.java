package com.studyworkspace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.command.Command;
import com.studyworkspace.command.CommandRegistry;
import com.studyworkspace.command.KeybindingManager;
import com.studyworkspace.config.ConfigError;
import com.studyworkspace.config.ConfigurationException;
import com.studyworkspace.config.ConfigurationLegacyBridge;
import com.studyworkspace.config.ConfigurationManager;
import com.studyworkspace.config.ConfigurationRegistry;
import com.studyworkspace.config.JsonFileProvider;
import com.studyworkspace.config.plugin.PluginConfigStore;
import com.studyworkspace.config.plugin.PluginInfo;
import com.studyworkspace.config.plugin.PluginManager;
import com.studyworkspace.config.plugin.TestPlugin;

class ConfigurationSystemTest {
    @Test
    void loadsDefaultsAndCreatesConfigurationFiles(@TempDir Path temp) {
        ConfigurationManager manager = new ConfigurationManager(temp.resolve("config"));
        manager.load();
        try {
            assertTrue(Files.isRegularFile(manager.settingsPath()));
            assertTrue(Files.isRegularFile(manager.keybindingsPath()));
            assertEquals("light", manager.getString("appearance.theme", ""));
            assertEquals(100, manager.getInteger("appearance.fontScale", 0));
            assertEquals("home", manager.getString("workspace.defaultPage", ""));
            assertTrue(manager.errors().isEmpty());
        } finally {
            manager.close();
        }
    }

    @Test
    void persistsSettingsAndKeybindingsAcrossReloads(@TempDir Path temp) {
        Path base = temp.resolve("config");
        ConfigurationManager manager = new ConfigurationManager(base);
        manager.load();
        manager.set("appearance.theme", "dark");
        manager.set("appearance.fontScale", 125);
        manager.setKeybinding("view.quickFind", "Ctrl+Shift+F");
        manager.flush();
        manager.close();

        ConfigurationManager reloaded = new ConfigurationManager(base);
        reloaded.load();
        try {
            assertEquals("dark", reloaded.getString("appearance.theme", ""));
            assertEquals(125, reloaded.getInteger("appearance.fontScale", 0));
            assertEquals("Ctrl+Shift+F", reloaded.keybindings().get("view.quickFind"));
        } finally {
            reloaded.close();
        }
    }

    @Test
    void invalidValuesFallBackAndReportErrors(@TempDir Path temp) throws Exception {
        Path base = temp.resolve("config");
        Files.createDirectories(base);
        Files.write(base.resolve("settings.json"),
                "{\"appearance\":{\"theme\":\"neon\",\"fontScale\":999},\"workspace\":{\"navOrder\":{\"bad\":true}}}"
                        .getBytes(StandardCharsets.UTF_8));

        ConfigurationManager manager = new ConfigurationManager(base);
        manager.load();
        try {
            assertEquals("light", manager.getString("appearance.theme", ""));
            assertEquals(100, manager.getInteger("appearance.fontScale", 0));
            assertEquals(java.util.Arrays.asList("home", "calendar", "timetable", "study", "focus", "insights",
                    "music", "settings"), manager.getList("workspace.navOrder"));
            assertFalse(manager.errors().isEmpty());
            for (ConfigError error : manager.errors()) {
                assertNotNull(error.message());
            }
        } finally {
            manager.close();
        }
    }

    @Test
    void legacyValuesSeedMissingConfigurationAndReceiveSaves(@TempDir Path temp) {
        final Map<String, String> legacy = new LinkedHashMap<String, String>();
        legacy.put("appearance.theme", "dark");
        legacy.put("appearance.fontScale", "110");

        ConfigurationManager manager = new ConfigurationManager(temp.resolve("config"));
        manager.addLegacyBridge(new ConfigurationLegacyBridge() {
            @Override
            public String get(String key, String fallback) {
                String value = legacy.get(key);
                return value == null ? fallback : value;
            }

            @Override
            public void set(String key, String value) {
                legacy.put(key, value);
            }
        });
        manager.load();
        try {
            assertEquals("dark", manager.getString("appearance.theme", ""));
            assertEquals(110, manager.getInteger("appearance.fontScale", 0));
            manager.set("appearance.theme", "light");
            manager.flush();
            assertEquals("light", legacy.get("appearance.theme"));
        } finally {
            manager.close();
        }
    }

    @Test
    void profilesKeepSettingsAndKeybindingsIsolated(@TempDir Path temp) {
        ConfigurationManager manager = new ConfigurationManager(temp.resolve("config"));
        manager.load();
        try {
            manager.set("workspace.defaultPage", "calendar");
            manager.setKeybinding("app.go", "Ctrl+Alt+G");
            manager.flush();
            manager.createProfile("custom");
            assertTrue(manager.listProfiles().contains("custom"));

            manager.switchProfile("custom");
            assertEquals("calendar", manager.getString("workspace.defaultPage", ""));
            assertEquals("Ctrl+Alt+G", manager.keybindings().get("app.go"));
            manager.set("workspace.defaultPage", "focus");
            manager.setKeybinding("app.go", "Ctrl+Alt+F");
            manager.flush();

            manager.switchProfile("default");
            assertEquals("calendar", manager.getString("workspace.defaultPage", ""));
            assertEquals("Ctrl+Alt+G", manager.keybindings().get("app.go"));

            manager.switchProfile("custom");
            assertEquals("focus", manager.getString("workspace.defaultPage", ""));
            assertEquals("Ctrl+Alt+F", manager.keybindings().get("app.go"));

            manager.renameProfile("custom", "renamed");
            assertTrue(manager.profileExists("renamed"));
            assertFalse(manager.profileExists("custom"));
            manager.deleteProfile("renamed");
            assertFalse(manager.profileExists("renamed"));
        } finally {
            manager.close();
        }
    }

    @Test
    void bundlesRoundTripSettingsAndKeybindings(@TempDir Path temp) {
        ConfigurationManager manager = new ConfigurationManager(temp.resolve("config"));
        manager.load();
        try {
            manager.set("appearance.theme", "dark");
            manager.setKeybinding("app.quick", "Ctrl+Alt+Q");
            manager.flush();
            Path bundle = temp.resolve("bundle.json");
            manager.exportBundle(bundle);
            assertTrue(Files.isRegularFile(bundle));

            manager.set("appearance.theme", "light");
            manager.setKeybinding("app.quick", "Ctrl+Alt+L");
            manager.flush();
            manager.importBundle(bundle);

            assertEquals("dark", manager.getString("appearance.theme", ""));
            assertEquals("Ctrl+Alt+Q", manager.keybindings().get("app.quick"));
        } finally {
            manager.close();
        }
    }

    @Test
    void profileExportCanBeImportedAsNewProfile(@TempDir Path temp) throws IOException {
        ConfigurationManager manager = new ConfigurationManager(temp.resolve("config"));
        manager.load();
        try {
            manager.set("appearance.density", "Compact");
            manager.setKeybinding("app.quick", "Ctrl+Alt+Q");
            manager.flush();
            Path exported = temp.resolve("profile.json");
            manager.exportProfile("default", exported);

            manager.importProfile(exported, "imported");
            assertTrue(manager.profileExists("imported"));
            manager.switchProfile("imported");
            assertEquals("Compact", manager.getString("appearance.density", ""));
            assertEquals("Ctrl+Alt+Q", manager.keybindings().get("app.quick"));
        } finally {
            manager.close();
        }
    }

    @Test
    void keybindingsResolveConflictsAndCanBeReset(@TempDir Path temp) {
        ConfigurationManager manager = new ConfigurationManager(temp.resolve("config"));
        manager.load();
        CommandRegistry commands = new CommandRegistry();
        commands.register(command("alpha", "Ctrl+K"));
        commands.register(command("beta", "Ctrl+Shift+B"));
        KeybindingManager bindings = new KeybindingManager(manager, commands);
        try {
            assertEquals("Ctrl+K", bindings.chordFor("alpha"));
            assertEquals("alpha", bindings.bind("beta", "ctrl+k"));
            assertTrue(bindings.isUnbound("alpha"));
            assertEquals("", bindings.chordFor("alpha"));
            assertEquals("Ctrl+K", bindings.chordFor("beta"));
            assertTrue(bindings.conflicts().isEmpty());

            bindings.reset("alpha");
            assertEquals("Ctrl+K", bindings.chordFor("alpha"));
            assertEquals("Ctrl+K", bindings.chordFor("beta"));
            assertEquals(1, bindings.conflicts().size());

            bindings.unbind("beta");
            assertTrue(bindings.isUnbound("beta"));
            assertEquals("", bindings.chordFor("beta"));
            bindings.resetAll();
            assertEquals("Ctrl+Shift+B", bindings.chordFor("beta"));
        } finally {
            manager.close();
        }
    }

    @Test
    void pluginConfigStoreValidatesAndPersists(@TempDir Path temp) throws IOException {
        Path file = temp.resolve("plugins").resolve("demo.json");
        PluginConfigStore store = new PluginConfigStore("demo", file);
        store.defineString("name", "default", "Name", "");
        store.defineInteger("limit", 5, 1, 10, "Limit", "");
        store.defineEnum("mode", "fast", new String[] { "fast", "slow" }, "Mode", "");
        try {
            store.set("name", "custom");
            store.set("limit", 7);
            store.set("mode", "slow");
            assertEquals("custom", store.getString("name", ""));
            assertEquals(7, store.getInteger("limit", 0));
            assertThrows(ConfigurationException.class, () -> store.set("limit", 50));
            assertThrows(ConfigurationException.class, () -> store.set("mode", "other"));
            assertThrows(ConfigurationException.class,
                    () -> store.set("nested", new LinkedHashMap<String, Object>()));
            store.flush();

            assertTrue(Files.isRegularFile(file));
            Map<String, Object> root = new JsonFileProvider("demo", file).read();
            assertNotNull(root);
            assertTrue(file.toFile().length() > 0);
        } finally {
            store.close();
        }

        PluginConfigStore reloaded = new PluginConfigStore("demo", file);
        reloaded.defineString("name", "default", "Name", "");
        reloaded.defineInteger("limit", 5, 1, 10, "Limit", "");
        reloaded.defineEnum("mode", "fast", new String[] { "fast", "slow" }, "Mode", "");
        try {
            assertEquals("custom", reloaded.getString("name", ""));
            assertEquals(7, reloaded.getInteger("limit", 0));
            assertEquals("slow", reloaded.getString("mode", ""));
        } finally {
            reloaded.close();
        }
    }

    @Test
    void pluginManagerLoadsAndClosesServiceProviders(@TempDir Path temp) throws IOException {
        TestPlugin.reset();
        Path pluginsDir = temp.resolve("plugins");
        CommandRegistry commands = new CommandRegistry();
        ConfigurationRegistry registry = ConfigurationRegistry.createDefault();
        PluginManager manager = new PluginManager(pluginsDir, commands);
        try {
            manager.loadAll();
            assertTrue(manager.isLoaded());
            assertEquals(1, TestPlugin.activations);
            List<PluginInfo> plugins = manager.plugins();
            assertEquals(1, plugins.size());
            assertTrue(plugins.get(0).active());
            assertEquals("test", plugins.get(0).id());
            assertTrue(commands.contains("plugin.test.hello"));
            assertEquals(1, manager.workspaceItems().size());
            assertEquals("plugin.test.panel", manager.workspaceItems().get(0).id());

            commands.execute("plugin.test.hello");
            assertEquals(1, TestPlugin.executions);
        } finally {
            manager.close();
        }
        assertEquals(1, TestPlugin.deactivations);
        assertTrue(Files.isRegularFile(pluginsDir.resolve("test.json")));
        Map<String, Object> saved = new JsonFileProvider("test", pluginsDir.resolve("test.json")).read();
        assertNotNull(saved);
    }

    private static Command command(String id, String chord) {
        return new Command(id, id, "Test", "", "", chord, new Runnable() {
            @Override
            public void run() {
            }
        });
    }
}
