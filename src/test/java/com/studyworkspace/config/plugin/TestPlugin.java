package com.studyworkspace.config.plugin;

import java.awt.Color;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JPanel;

public final class TestPlugin implements StudySpacePlugin {
    public static int activations;
    public static int deactivations;
    public static int executions;

    public static void reset() {
        activations = 0;
        deactivations = 0;
        executions = 0;
    }

    @Override
    public String id() {
        return "test";
    }

    @Override
    public String name() {
        return "Test Plugin";
    }

    @Override
    public String version() {
        return "1.0.0";
    }

    @Override
    public void activate(final PluginContext context) {
        activations++;
        context.config().defineString("greeting", "hello", "Greeting", "Test greeting.");
        context.config().set("greeting", "bonjour");
        context.registerCommand("hello", "Plugin Hello", "Plugins", "Runs the test plugin.", "hello",
                "Ctrl+Alt+H", new Runnable() {
                    @Override
                    public void run() {
                        executions++;
                    }
                });
        context.themes().registerAccent("Test Teal", new Color(0x14, 0xB8, 0xA6));
        context.workspace().addPage("panel", "Test Panel", "grid", new Supplier<JComponent>() {
            @Override
            public JComponent get() {
                return new JPanel();
            }
        });
    }

    @Override
    public void deactivate() {
        deactivations++;
    }
}
