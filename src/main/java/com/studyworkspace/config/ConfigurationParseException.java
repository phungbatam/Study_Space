package com.studyworkspace.config;

import java.io.IOException;
import java.nio.file.Path;

public final class ConfigurationParseException extends IOException {
    private final Path path;
    private final int line;
    private final int column;

    public ConfigurationParseException(Path path, String message, int line, int column) {
        super(message);
        this.path = path;
        this.line = line;
        this.column = column;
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

    public ConfigError toError() {
        return new ConfigError(null, getMessage(), path, line, column);
    }
}
