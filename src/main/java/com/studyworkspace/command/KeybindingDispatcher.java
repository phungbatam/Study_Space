package com.studyworkspace.command;

import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.KeyEvent;

import javax.swing.SwingUtilities;

public final class KeybindingDispatcher implements KeyEventDispatcher {
    private final Window owner;
    private final KeybindingManager keybindings;
    private final CommandRegistry commands;
    private boolean installed;

    public KeybindingDispatcher(Window owner, KeybindingManager keybindings, CommandRegistry commands) {
        this.owner = owner;
        this.keybindings = keybindings;
        this.commands = commands;
    }

    public void install() {
        if (!installed) {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this);
            installed = true;
        }
    }

    public void uninstall() {
        if (installed) {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this);
            installed = false;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getID() != KeyEvent.KEY_PRESSED) {
            return false;
        }
        if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() != owner) {
            return false;
        }
        String chord = keybindings.parse(event);
        if (chord.isEmpty()) {
            return false;
        }
        final String commandId = keybindings.commandForChord(chord);
        if (commandId == null) {
            return false;
        }
        Command command = commands.get(commandId);
        if (command == null || !command.isEnabled()) {
            return false;
        }
        event.consume();
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                commands.execute(commandId);
            }
        });
        return true;
    }
}
