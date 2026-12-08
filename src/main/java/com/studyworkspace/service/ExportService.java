package com.studyworkspace.service;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

import com.studyworkspace.config.AppConfig;
import com.studyworkspace.service.update.VersionInfo;

public class ExportService {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final AppContextExports exports;

    public ExportService(AppContextExports exports) {
        this.exports = exports;
    }

    public Path exportWorkspaceJson() throws IOException {
        Path directory = AppConfig.getExportsDir();
        Files.createDirectories(directory);
        Path target = directory.resolve("studyspace-" + STAMP.format(LocalDateTime.now()) + ".json");
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"app\": \"").append(escape(AppConfig.APP_NAME)).append("\",\n");
        json.append("  \"version\": \"").append(escape(VersionInfo.version())).append("\",\n");
        json.append("  \"exportedAt\": \"").append(escape(LocalDateTime.now().toString())).append("\",\n");
        appendSection(json, "subjects", exports.subjects(), 4);
        appendSection(json, "schedules", exports.schedules(), 4);
        appendSection(json, "tasks", exports.tasks(), 4);
        appendSection(json, "goals", exports.goals(), 4);
        appendSection(json, "folders", exports.folders(), 4);
        appendSection(json, "documents", exports.documents(), 4);
        appendSection(json, "tags", exports.tags(), 4);
        appendSection(json, "reminders", exports.reminders(), 4);
        appendSection(json, "focusSessions", exports.focusSessions(), 4);
        appendSection(json, "notes", exports.notes(), 4);
        appendSection(json, "habits", exports.habits(), 4);
        if (json.charAt(json.length() - 2) == ',') {
            json.deleteCharAt(json.length() - 2);
        }
        json.append("}\n");
        Files.write(target, json.toString().getBytes(StandardCharsets.UTF_8));
        return target;
    }

    private void appendSection(StringBuilder json, String name, Iterable<?> values, int indent) {
        spaces(json, indent);
        json.append('"').append(escape(name)).append("\": ");
        if (values == null) {
            json.append("[]");
        } else {
            json.append('[');
            boolean first = true;
            for (Object value : values) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append('\n');
                spaces(json, indent + 2);
                json.append(toJson(value));
            }
            if (!first) {
                json.append('\n');
                spaces(json, indent);
            }
            json.append(']');
        }
        json.append(',');
        json.append('\n');
    }

    private String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String || value instanceof Character || value instanceof Enum
                || value instanceof LocalDate || value instanceof LocalDateTime || value instanceof Path) {
            return quote(value.toString());
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Map) {
            StringBuilder json = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append(quote(String.valueOf(entry.getKey()))).append(':').append(toJson(entry.getValue()));
            }
            return json.append('}').toString();
        }
        if (value instanceof Collection) {
            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            for (Object item : (Collection<?>) value) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append(toJson(item));
            }
            return json.append(']').toString();
        }
        if (value.getClass().isArray()) {
            StringBuilder json = new StringBuilder("[");
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                if (i > 0) {
                    json.append(',');
                }
                json.append(toJson(Array.get(value, i)));
            }
            return json.append(']').toString();
        }
        Map<String, Object> properties = new TreeMap<String, Object>();
        Method[] methods = value.getClass().getMethods();
        for (Method method : methods) {
            String name = method.getName();
            boolean getter = name.startsWith("get") && name.length() > 3
                    || name.startsWith("is") && name.length() > 2;
            if (!getter || method.getParameterTypes().length != 0 || method.getReturnType() == void.class) {
                continue;
            }
            String property = name.startsWith("is")
                    ? Character.toLowerCase(name.charAt(2)) + name.substring(3)
                    : Character.toLowerCase(name.charAt(3)) + name.substring(4);
            if ("class".equals(property) || "empty".equals(property)) {
                continue;
            }
            try {
                properties.put(property, method.invoke(value, new Object[0]));
            } catch (Exception e) {
                properties.put(property, null);
            }
        }
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : properties.entrySet()) {
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append(quote(entry.getKey())).append(':').append(toJson(entry.getValue()));
        }
        return json.append('}').toString();
    }

    private String quote(String value) {
        return '"' + escape(value) + '"';
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"': result.append("\\\""); break;
                case '\\': result.append("\\\\"); break;
                case '\b': result.append("\\b"); break;
                case '\f': result.append("\\f"); break;
                case '\n': result.append("\\n"); break;
                case '\r': result.append("\\r"); break;
                case '\t': result.append("\\t"); break;
                default:
                    if (ch < 0x20) {
                        result.append(String.format("\\u%04x", Integer.valueOf(ch)));
                    } else {
                        result.append(ch);
                    }
            }
        }
        return result.toString();
    }

    private void spaces(StringBuilder json, int count) {
        for (int i = 0; i < count; i++) {
            json.append(' ');
        }
    }

    public interface AppContextExports {
        Iterable<?> subjects();
        Iterable<?> schedules();
        Iterable<?> tasks();
        Iterable<?> goals();
        Iterable<?> folders();
        Iterable<?> documents();
        Iterable<?> tags();
        Iterable<?> reminders();
        Iterable<?> focusSessions();
        Iterable<?> notes();
        Iterable<?> habits();
    }
}
