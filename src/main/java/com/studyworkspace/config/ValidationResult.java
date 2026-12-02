package com.studyworkspace.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ValidationResult {
    private final Map<String, Object> values;
    private final List<ConfigError> errors;

    public ValidationResult(Map<String, Object> values, List<ConfigError> errors) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<String, Object>(values));
        this.errors = Collections.unmodifiableList(new ArrayList<ConfigError>(errors));
    }

    public Map<String, Object> values() {
        return values;
    }

    public List<ConfigError> errors() {
        return errors;
    }

    public boolean valid() {
        return errors.isEmpty();
    }
}
