package com.studyworkspace.config.plugin;

public interface StudySpacePlugin {
    String id();

    String name();

    String version();

    void activate(PluginContext context) throws Exception;

    default void deactivate() throws Exception {
    }
}
