package com.studyworkspace.config;

import java.nio.file.Path;

public final class ConfigError {
    private final String key;
    private final String message;
    private final Path path;
    private final int line;
    private final int column;

    public ConfigError(String key, String message, Path path) {
        this(key, message, path, 0, 0);
    }

    public ConfigError(String key, String message, Path path, int line, int column) {
        this.key = key;
        this.message = message;
        this.path = path;
        this.line = line;
        this.column = column;
    }

    public String key() {
        return key;
    }

    public String message() {
        return message;
    }

    public Path path() {
        return path;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    public String location() {
        if (path == null) {
            return "";
        }
        if (line > 0) {
            return path + ":" + line + (column > 0 ? ":" + column : "");
        }
        return path.toString();
    }

    @Override
    public String toString() {
        StringBuilder result = new StringBuilder();
        if (key != null && !key.isEmpty()) {
            result.append(key).append(": ");
        }
        result.append(message);
        String location = location();
        if (!location.isEmpty()) {
            result.append(" (").append(location).append(')');
        }
        return result.toString();
    }
}
