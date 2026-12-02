package com.studyworkspace.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ConfigurationException extends RuntimeException {
    private final List<ConfigError> errors;

    public ConfigurationException(String message) {
        super(message);
        this.errors = Collections.emptyList();
    }

    public ConfigurationException(String message, Throwable cause) {
        super(message, cause);
        this.errors = Collections.emptyList();
    }

    public ConfigurationException(List<ConfigError> errors) {
        super(errors.isEmpty() ? "Invalid configuration" : errors.get(0).toString());
        this.errors = Collections.unmodifiableList(new ArrayList<ConfigError>(errors));
    }

    public List<ConfigError> errors() {
        return errors;
    }
}
