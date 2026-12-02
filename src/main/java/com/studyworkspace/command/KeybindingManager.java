package com.studyworkspace.command;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.studyworkspace.config.ConfigurationManager;

public final class KeybindingManager {
    public static final String UNBOUND = "none";

    private final ConfigurationManager configuration;
    private final CommandRegistry commands;

    public KeybindingManager(ConfigurationManager configuration, CommandRegistry commands) {
        this.configuration = configuration;
        this.commands = commands;
    }

    public CommandRegistry commands() {
        return commands;
    }

    public String chordFor(String commandId) {
        Command command = commands.get(commandId);
        if (command == null) {
            return "";
        }
        String override = configuration.keybindings().get(commandId);
        if (override != null) {
            if (override.trim().isEmpty() || UNBOUND.equalsIgnoreCase(override.trim())) {
                return "";
            }
            return normalize(override);
        }
        return normalize(command.defaultChord());
    }

    public String defaultChord(String commandId) {
        Command command = commands.get(commandId);
        return command == null ? "" : normalize(command.defaultChord());
    }

    public boolean isCustomized(String commandId) {
        return configuration.keybindings().containsKey(commandId);
    }

    public boolean isUnbound(String commandId) {
        String value = configuration.keybindings().get(commandId);
        return value != null && UNBOUND.equalsIgnoreCase(value.trim());
    }

    public Map<String, String> activeBindings() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        for (Command command : commands.commands()) {
            String chord = chordFor(command.id());
            if (!chord.isEmpty()) {
                result.put(command.id(), chord);
            }
        }
        return result;
    }

    public Map<String, String> chordMap() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : activeBindings().entrySet()) {
            result.put(entry.getValue(), entry.getKey());
        }
        return result;
    }

    public String commandForChord(String chord) {
        return chordMap().get(normalize(chord));
    }

    public Map<String, List<String>> conflicts() {
        Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
        for (Map.Entry<String, String> entry : activeBindings().entrySet()) {
            List<String> ids = result.get(entry.getValue());
            if (ids == null) {
                ids = new ArrayList<String>();
                result.put(entry.getValue(), ids);
            }
            ids.add(entry.getKey());
        }
        Map<String, List<String>> filtered = new LinkedHashMap<String, List<String>>();
        for (Map.Entry<String, List<String>> entry : result.entrySet()) {
            if (entry.getValue().size() > 1) {
                filtered.put(entry.getKey(), entry.getValue());
            }
        }
        return filtered;
    }

    public String bind(String commandId, String chord) {
        if (!commands.contains(commandId)) {
            throw new IllegalArgumentException("Unknown command: " + commandId);
        }
        String normalized = normalize(chord);
        Map<String, String> overrides = new LinkedHashMap<String, String>(configuration.keybindings());
        if (normalized.isEmpty()) {
            overrides.remove(commandId);
            configuration.setKeybindings(overrides);
            return null;
        }
        String displaced = null;
        for (Map.Entry<String, String> entry : activeBindings().entrySet()) {
            if (entry.getKey().equals(commandId) || !entry.getValue().equals(normalized)) {
                continue;
            }
            if (displaced == null) {
                displaced = entry.getKey();
            }
            if (normalize(defaultChord(entry.getKey())).equals(normalized)) {
                overrides.put(entry.getKey(), UNBOUND);
            } else {
                overrides.remove(entry.getKey());
            }
        }
        overrides.put(commandId, normalized);
        configuration.setKeybindings(overrides);
        return displaced;
    }

    public void unbind(String commandId) {
        if (!commands.contains(commandId)) {
            throw new IllegalArgumentException("Unknown command: " + commandId);
        }
        Map<String, String> overrides = new LinkedHashMap<String, String>(configuration.keybindings());
        overrides.put(commandId, UNBOUND);
        configuration.setKeybindings(overrides);
    }

    public void reset(String commandId) {
        Map<String, String> overrides = new LinkedHashMap<String, String>(configuration.keybindings());
        overrides.remove(commandId);
        configuration.setKeybindings(overrides);
    }

    public void resetAll() {
        configuration.setKeybindings(new LinkedHashMap<String, String>());
    }

    public Map<String, String> overrides() {
        return Collections.unmodifiableMap(new LinkedHashMap<String, String>(configuration.keybindings()));
    }

    public String parse(KeyEvent event) {
        if (event == null || event.getID() != KeyEvent.KEY_PRESSED) {
            return "";
        }
        int code = event.getKeyCode();
        if (isModifier(code)) {
            return "";
        }
        String key = canonicalKey(KeyEvent.getKeyText(code));
        if (key.isEmpty()) {
            return "";
        }
        String modifiers = modifiersOf(event.getModifiersEx());
        return modifiers.isEmpty() ? key : modifiers + "+" + key;
    }

    public String normalize(String chord) {
        if (chord == null) {
            return "";
        }
        String value = chord.trim();
        if (value.isEmpty()) {
            return "";
        }
        String[] parts = value.split("\\+");
        boolean ctrl = false;
        boolean alt = false;
        boolean shift = false;
        boolean meta = false;
        String key = "";
        for (String raw : parts) {
            String token = raw.trim();
            if (token.isEmpty()) {
                continue;
            }
            String upper = token.toUpperCase(Locale.ROOT);
            if ("CTRL".equals(upper) || "CONTROL".equals(upper)) {
                ctrl = true;
            } else if ("ALT".equals(upper) || "OPTION".equals(upper)) {
                alt = true;
            } else if ("SHIFT".equals(upper)) {
                shift = true;
            } else if ("META".equals(upper) || "CMD".equals(upper) || "COMMAND".equals(upper)
                    || "WIN".equals(upper) || "SUPER".equals(upper)) {
                meta = true;
            } else {
                key = canonicalKey(token);
            }
        }
        if (key.isEmpty()) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        if (ctrl) {
            result.append("Ctrl+");
        }
        if (alt) {
            result.append("Alt+");
        }
        if (shift) {
            result.append("Shift+");
        }
        if (meta) {
            result.append("Meta+");
        }
        result.append(key);
        return result.toString();
    }

    public String display(String chord) {
        String normalized = normalize(chord);
        if (normalized.isEmpty()) {
            return "Unbound";
        }
        return normalized;
    }

    public static boolean isControlDown(KeyEvent event) {
        return (event.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) != 0;
    }

    public static boolean isAltDown(KeyEvent event) {
        return (event.getModifiersEx() & InputEvent.ALT_DOWN_MASK) != 0;
    }

    public static boolean isShiftDown(KeyEvent event) {
        return (event.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
    }

    public static boolean isMetaDown(KeyEvent event) {
        return (event.getModifiersEx() & InputEvent.META_DOWN_MASK) != 0;
    }

    private String modifiersOf(int modifiers) {
        StringBuilder result = new StringBuilder();
        if ((modifiers & InputEvent.CTRL_DOWN_MASK) != 0) {
            result.append("Ctrl");
        }
        if ((modifiers & InputEvent.ALT_DOWN_MASK) != 0) {
            append(result, "Alt");
        }
        if ((modifiers & InputEvent.SHIFT_DOWN_MASK) != 0) {
            append(result, "Shift");
        }
        if ((modifiers & InputEvent.META_DOWN_MASK) != 0) {
            append(result, "Meta");
        }
        return result.toString();
    }

    private void append(StringBuilder builder, String token) {
        if (builder.length() > 0) {
            builder.append('+');
        }
        builder.append(token);
    }

    private boolean isModifier(int code) {
        return code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_CONTROL || code == KeyEvent.VK_ALT
                || code == KeyEvent.VK_META || code == KeyEvent.VK_ALT_GRAPH || code == KeyEvent.VK_WINDOWS;
    }

    private String canonicalKey(String key) {
        if (key == null) {
            return "";
        }
        String value = key.trim().toUpperCase(Locale.ROOT).replace(" ", "");
        if (value.isEmpty() || "UNDEFINED".equals(value)) {
            return "";
        }
        if ("ESCAPE".equals(value)) {
            return "ESC";
        }
        if ("RETURN".equals(value)) {
            return "ENTER";
        }
        if ("DEL".equals(value)) {
            return "DELETE";
        }
        if ("BACKSPACE".equals(value)) {
            return "BACKSPACE";
        }
        return value;
    }
}
