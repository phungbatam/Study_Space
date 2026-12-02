# Configuration System

StudySpace stores user configuration as readable JSON files under:

```
~/.studyspace/config/
  settings.json
  keybindings.json
  active-profile.txt
  profiles/
    <profile-id>.json
  plugins/
    <plugin-id>.jar
    <plugin-id>.json
  .backup/
```

`~` can be overridden with the `studyspace.config` system property. The legacy
`AppConfig` and `SettingsService` values are used only as fallbacks and are kept
in sync when configuration is saved.

## Loading and saving

Resolution order for every setting:

1. Schema default from `ConfigurationRegistry`.
2. Legacy value (`AppConfig` / `SettingsService`) when the file has no value.
3. JSON value from the active settings or profile file.

Values are validated and coerced by type. A malformed file never prevents the
application from starting: invalid entries are replaced with the last good or
default value and reported through `ConfigurationManager.errors()`. Parse
failures keep the previously loaded snapshot when one exists.

Changes through `set`, `setMany`, `reset`, keybindings and profile operations
update the in-memory snapshot immediately, notify listeners, and are persisted
asynchronously after a short debounce. `flush()` and `save()` write
synchronously. `reload()` re-reads the active files; file watching is enabled by
`behavior.hotReload`.

Settings are written as nested JSON with a top-level `schemaVersion`. The
current schema version is `1`; `ConfigurationMigration` upgrades older files.
The default profile writes `settings.json` plus `keybindings.json`. Custom
profiles keep both values in `profiles/<id>.json`.

## Default settings

| Key | Default | Notes |
| --- | --- | --- |
| `appearance.theme` | `light` | `light`, `dark` or `system` |
| `appearance.accent` | `Indigo` | Named accent |
| `appearance.accentColor` | empty | `#RRGGBB`, overrides named accent |
| `appearance.density` | `Comfortable` | `Compact`, `Comfortable`, `Spacious` |
| `appearance.fontScale` | `100` | 80–160 percent |
| `appearance.fontFamily` | empty | Platform default when empty |
| `appearance.sidebarWidth` | `232` | 180–360 pixels |
| `workspace.sidebarVisible` | `true` | |
| `workspace.defaultPage` | `home` | |
| `workspace.navOrder` | home, calendar, study, focus, insights, music, settings | |
| `workspace.navHidden` | empty | Hidden navigation ids |
| `workspace.restoreLastPage` | `false` | |
| `behavior.autoSave` | `true` | |
| `behavior.confirmBeforeExit` | `false` | |
| `behavior.hotReload` | `true` | Watch configuration files |

`system` theme detection uses the `STUDYSPACE_SYSTEM_DARK` environment variable,
the `studyspace.systemDark` system property, the Windows registry, or the macOS
appearance setting.

## Profiles

Profiles isolate settings and keybindings. The built-in `default` profile always
exists and cannot be renamed or deleted. New installations also receive the
`study`, `research` and `minimal` presets.

Operations available from `ConfigurationManager` and the Configuration Center:

- switch, create, duplicate, rename and delete;
- export and import a single profile;
- export and import a complete configuration bundle.

Imported data is validated before it replaces live settings. Writes create
backups in `.backup/`; `restoreLatestBackup()` restores the newest backup for the
active file.

## Commands and keybindings

Commands are registered in `CommandRegistry` with a stable id, title, category,
description, search keywords, optional default chord and action. The Command
Palette (`Ctrl+Shift+P`) searches commands and shows their active chords.

Default bindings include:

| Shortcut | Command |
| --- | --- |
| `Ctrl+Shift+P` | Command palette |
| `Ctrl+K` | Quick find |
| `Ctrl+L` | Lock application |
| `Ctrl+1` … `Ctrl+7` | Navigate to pages |
| `Ctrl+Shift+C` | Calendar |
| `Ctrl+Shift+T` | Tasks |
| `Ctrl+B` | Toggle sidebar |
| `Ctrl+Shift+D` | Toggle theme |
| `Ctrl+Alt+R` | Reload configuration |
| `Ctrl+Alt+P` | Next profile |

Overrides are stored per command id. The value `none` explicitly unbinds a
command. Binding a chord that is already in use displaces the previous owner:
if the old owner was using its default chord it is stored as `none`, otherwise
its override is removed. `conflicts()` reports remaining duplicates.

## Plugins

Plugins are jars in `plugins/` that implement
`com.studyworkspace.config.plugin.StudySpacePlugin` and are registered through
`META-INF/services/com.studyworkspace.config.plugin.StudySpacePlugin`.

```java
public final class ExamplePlugin implements StudySpacePlugin {
    public String id() { return "example"; }
    public String name() { return "Example"; }
    public String version() { return "1.0.0"; }

    public void activate(PluginContext context) {
        String greeting = context.config().defineString(
                "greeting", "hello", "Greeting", "Message shown by the plugin.");

        context.registerCommand("greet", "Say hello", "Plugins", "", "greeting",
                "Ctrl+Alt+G", () -> System.out.println(greeting));

        context.themes().registerAccent("Example Teal", new Color(0x14, 0xB8, 0xA6));
        context.workspace().addPage("panel", "Example", "grid",
                () -> new ExamplePanel(context));
    }

    public void deactivate() {
    }
}
```

Plugin command ids and configuration keys are namespaced automatically under
`plugin.<plugin-id>.`. Plugin settings live in `plugins/<plugin-id>.json` and use
the same schema, defaults, validation and asynchronous persistence as core
settings. A plugin may only define keys inside its own namespace.

Plugins are discovered on a background worker after the main window opens.
Workspace page factories are invoked on the Event Dispatch Thread. Activation
failures are isolated, plugin commands registered by a failed activation are
removed, and the failure is shown as a notification without stopping startup.
Plugin pages appear in the sidebar and can be reordered or hidden with
`workspace.navOrder` and `workspace.navHidden`.

## Configuration Center

`ConfigurationCenterPanel` provides:

- a searchable settings editor with per-setting reset;
- keybinding capture, conflict display, reset and unbind;
- profile management and import/export;
- raw JSON editing with validation, backup and restore;
- shortcut buttons to open the configuration folder/files;
- save, reload and reset-all actions.

## Tests

`ConfigurationSystemTest` covers defaults and file creation, persistence,
validation fallback, legacy bridges, profile isolation, bundle and profile
round-trips, keybinding conflict handling, plugin configuration validation and
ServiceLoader plugin activation/deactivation. The update system test suite
remains independent and must stay green.
