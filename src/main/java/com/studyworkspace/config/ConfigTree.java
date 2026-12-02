package com.studyworkspace.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigTree {
    private ConfigTree() {
    }

    public static Map<String, Object> flatten(Map<String, Object> nested) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        flattenInto(nested, "", result);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void flattenInto(Map<String, Object> nested, String prefix, Map<String, Object> result) {
        for (Map.Entry<String, Object> entry : nested.entrySet()) {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            Object value = entry.getValue();
            if (value instanceof Map) {
                flattenInto((Map<String, Object>) value, key, result);
            } else {
                result.put(key, value);
            }
        }
    }

    public static Map<String, Object> unflatten(Map<String, Object> flat) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, Object> entry : flat.entrySet()) {
            String[] parts = entry.getKey().split("\\.");
            Map<String, Object> current = result;
            for (int i = 0; i < parts.length - 1; i++) {
                Object existing = current.get(parts[i]);
                if (!(existing instanceof Map)) {
                    existing = new LinkedHashMap<String, Object>();
                    current.put(parts[i], existing);
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> next = (Map<String, Object>) existing;
                current = next;
            }
            current.put(parts[parts.length - 1], entry.getValue());
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    public static Object copy(Object value) {
        if (value instanceof List) {
            List<Object> copy = new ArrayList<Object>();
            for (Object item : (List<Object>) value) {
                copy.add(copy(item));
            }
            return copy;
        }
        if (value instanceof Map) {
            Map<String, Object> copy = new LinkedHashMap<String, Object>();
            for (Map.Entry<String, Object> entry : ((Map<String, Object>) value).entrySet()) {
                copy.put(entry.getKey(), copy(entry.getValue()));
            }
            return copy;
        }
        return value;
    }
}
