package com.studyworkspace.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ConfigurationValidator {
    public ValidationResult validate(Map<String, Object> input, ConfigurationRegistry registry) {
        Map<String, Object> values = new LinkedHashMap<String, Object>();
        List<ConfigError> errors = new ArrayList<ConfigError>();
        List<String> known = new ArrayList<String>();
        for (ConfigDefinition definition : registry.definitions()) {
            known.add(definition.key());
            if (!input.containsKey(definition.key())) {
                continue;
            }
            try {
                values.put(definition.key(), coerce(definition, input.get(definition.key())));
            } catch (ConfigurationException e) {
                errors.add(new ConfigError(definition.key(), e.getMessage(), null));
            }
        }
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            if (!known.contains(entry.getKey())) {
                values.put(entry.getKey(), ConfigTree.copy(entry.getValue()));
            }
        }
        return new ValidationResult(values, errors);
    }

    public Object coerce(ConfigDefinition definition, Object raw) {
        if (raw == null) {
            return definition.copyDefault();
        }
        switch (definition.type()) {
            case STRING:
                return coerceString(definition, raw);
            case BOOLEAN:
                return coerceBoolean(definition, raw);
            case INTEGER:
                return coerceInteger(definition, raw);
            case ENUM:
                return coerceEnum(definition, raw);
            case COLOR:
                return coerceColor(definition, raw);
            case LIST:
                return coerceList(definition, raw);
            default:
                throw new ConfigurationException("Unsupported configuration type for " + definition.key());
        }
    }

    private String coerceString(ConfigDefinition definition, Object raw) {
        if (raw instanceof Map || raw instanceof List) {
            throw new ConfigurationException("Expected a text value for " + definition.key() + ".");
        }
        return String.valueOf(raw);
    }

    private Boolean coerceBoolean(ConfigDefinition definition, Object raw) {
        if (raw instanceof Boolean) {
            return (Boolean) raw;
        }
        if (raw instanceof Number) {
            return Boolean.valueOf(((Number) raw).intValue() != 0);
        }
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(text) || "1".equals(text) || "yes".equals(text) || "on".equals(text)) {
            return Boolean.TRUE;
        }
        if ("false".equals(text) || "0".equals(text) || "no".equals(text) || "off".equals(text)) {
            return Boolean.FALSE;
        }
        throw new ConfigurationException("Expected true or false for " + definition.key() + ".");
    }

    private Integer coerceInteger(ConfigDefinition definition, Object raw) {
        int value;
        if (raw instanceof Number) {
            value = ((Number) raw).intValue();
        } else {
            try {
                value = Integer.parseInt(String.valueOf(raw).trim());
            } catch (RuntimeException e) {
                throw new ConfigurationException("Expected a whole number for " + definition.key() + ".");
            }
        }
        if (definition.min() != null && value < definition.min().intValue()) {
            throw new ConfigurationException(definition.key() + " must be at least " + definition.min() + ".");
        }
        if (definition.max() != null && value > definition.max().intValue()) {
            throw new ConfigurationException(definition.key() + " must be at most " + definition.max() + ".");
        }
        return Integer.valueOf(value);
    }

    private String coerceEnum(ConfigDefinition definition, Object raw) {
        String text = String.valueOf(raw).trim();
        for (String option : definition.options()) {
            if (option.equalsIgnoreCase(text)) {
                return option;
            }
        }
        throw new ConfigurationException("Expected one of " + definition.options() + " for "
                + definition.key() + ".");
    }

    private String coerceColor(ConfigDefinition definition, Object raw) {
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return "";
        }
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        if (text.length() != 6 || !text.matches("[0-9a-fA-F]{6}")) {
            throw new ConfigurationException("Expected a #RRGGBB color for " + definition.key() + ".");
        }
        return "#" + text.toUpperCase(Locale.ROOT);
    }

    private List<String> coerceList(ConfigDefinition definition, Object raw) {
        List<String> result = new ArrayList<String>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item instanceof Map || item instanceof List) {
                    throw new ConfigurationException("Expected a list of text values for " + definition.key() + ".");
                }
                addListItem(result, String.valueOf(item));
            }
            return result;
        }
        if (raw instanceof String) {
            for (String item : ((String) raw).split(",")) {
                addListItem(result, item);
            }
            return result;
        }
        throw new ConfigurationException("Expected a list for " + definition.key() + ".");
    }

    private void addListItem(List<String> result, String item) {
        String trimmed = item == null ? "" : item.trim();
        if (!trimmed.isEmpty()) {
            result.add(trimmed);
        }
    }
}
