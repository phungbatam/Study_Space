package com.studyworkspace.config.plugin;

public final class PluginInfo {
    private final String id;
    private final String name;
    private final String version;
    private final String location;
    private final String error;

    public PluginInfo(String id, String name, String version, String location, String error) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.location = location;
        this.error = error;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String version() {
        return version;
    }

    public String location() {
        return location;
    }

    public String error() {
        return error;
    }

    public boolean active() {
        return error == null;
    }

    @Override
    public String toString() {
        return name + " " + version + (error == null ? "" : " — " + error);
    }
}
