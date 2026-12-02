package com.studyworkspace.service.update;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Json {
    private Json() {
    }

    public static Object parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("JSON is empty");
        }
        Parser parser = new Parser(text);
        Object value = parser.readValue();
        parser.skipWhitespace();
        if (!parser.atEnd()) {
            throw new IllegalArgumentException("Unexpected JSON content at position " + parser.position());
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> object(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : new LinkedHashMap<String, Object>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> array(Object value) {
        return value instanceof List ? (List<Object>) value : new ArrayList<Object>();
    }

    public static String string(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    public static long number(Object value, long fallback) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public static boolean bool(Object value, boolean fallback) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value == null) {
            return fallback;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }

    public static String quote(String value) {
        StringBuilder result = new StringBuilder("\"");
        if (value != null) {
            for (int i = 0; i < value.length(); i++) {
                char current = value.charAt(i);
                switch (current) {
                    case '"': result.append("\\\""); break;
                    case '\\': result.append("\\\\"); break;
                    case '\n': result.append("\\n"); break;
                    case '\r': result.append("\\r"); break;
                    case '\t': result.append("\\t"); break;
                    case '\b': result.append("\\b"); break;
                    case '\f': result.append("\\f"); break;
                    default:
                        if (current < 0x20) {
                            result.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) current));
                        } else {
                            result.append(current);
                        }
                        break;
                }
            }
        }
        return result.append('"').toString();
    }

    public static String write(Object value) {
        StringBuilder result = new StringBuilder();
        writeValue(result, value, -1, 0);
        return result.toString();
    }

    public static String writePretty(Object value) {
        return writePretty(value, 2);
    }

    public static String writePretty(Object value, int indent) {
        StringBuilder result = new StringBuilder();
        writeValue(result, value, indent, 0);
        return result.append('\n').toString();
    }

    private static void writeValue(StringBuilder out, Object value, int indent, int depth) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof String) {
            out.append(quote((String) value));
        } else if (value instanceof Boolean || value instanceof Number) {
            out.append(String.valueOf(value));
        } else if (value instanceof Map) {
            writeObject(out, (Map<?, ?>) value, indent, depth);
        } else if (value instanceof List) {
            writeArray(out, (List<?>) value, indent, depth);
        } else {
            out.append(quote(String.valueOf(value)));
        }
    }

    private static void writeObject(StringBuilder out, Map<?, ?> map, int indent, int depth) {
        if (map.isEmpty()) {
            out.append("{}");
            return;
        }
        out.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) {
                out.append(',');
            }
            first = false;
            newLine(out, indent, depth + 1);
            out.append(quote(String.valueOf(entry.getKey()))).append(':');
            if (indent >= 0) {
                out.append(' ');
            }
            writeValue(out, entry.getValue(), indent, depth + 1);
        }
        newLine(out, indent, depth);
        out.append('}');
    }

    private static void writeArray(StringBuilder out, List<?> list, int indent, int depth) {
        if (list.isEmpty()) {
            out.append("[]");
            return;
        }
        out.append('[');
        boolean first = true;
        for (Object item : list) {
            if (!first) {
                out.append(',');
            }
            first = false;
            newLine(out, indent, depth + 1);
            writeValue(out, item, indent, depth + 1);
        }
        newLine(out, indent, depth);
        out.append(']');
    }

    private static void newLine(StringBuilder out, int indent, int depth) {
        if (indent < 0) {
            return;
        }
        out.append('\n');
        for (int i = 0; i < indent * depth; i++) {
            out.append(' ');
        }
    }

    private static final class Parser {
        private final String text;
        private int index;

        private Parser(String text) {
            this.text = text;
        }

        private int position() {
            return index;
        }

        private boolean atEnd() {
            return index >= text.length();
        }

        private void skipWhitespace() {
            while (!atEnd()) {
                char current = text.charAt(index);
                if (current == ' ' || current == '\n' || current == '\r' || current == '\t') {
                    index++;
                } else {
                    break;
                }
            }
        }

        private Object readValue() {
            skipWhitespace();
            if (atEnd()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char current = text.charAt(index);
            if (current == '{') {
                return readObject();
            }
            if (current == '[') {
                return readArray();
            }
            if (current == '"') {
                return readString();
            }
            if (current == 't') {
                readLiteral("true");
                return Boolean.TRUE;
            }
            if (current == 'f') {
                readLiteral("false");
                return Boolean.FALSE;
            }
            if (current == 'n') {
                readLiteral("null");
                return null;
            }
            return readNumber();
        }

        private void readLiteral(String literal) {
            if (!text.startsWith(literal, index)) {
                throw new IllegalArgumentException("Invalid JSON literal at position " + index);
            }
            index += literal.length();
        }

        private Map<String, Object> readObject() {
            Map<String, Object> result = new LinkedHashMap<String, Object>();
            index++;
            skipWhitespace();
            if (!atEnd() && text.charAt(index) == '}') {
                index++;
                return result;
            }
            while (true) {
                skipWhitespace();
                if (atEnd() || text.charAt(index) != '"') {
                    throw new IllegalArgumentException("Expected JSON key at position " + index);
                }
                String key = readString();
                skipWhitespace();
                if (atEnd() || text.charAt(index) != ':') {
                    throw new IllegalArgumentException("Expected ':' at position " + index);
                }
                index++;
                result.put(key, readValue());
                skipWhitespace();
                if (atEnd()) {
                    throw new IllegalArgumentException("Unclosed JSON object");
                }
                char current = text.charAt(index++);
                if (current == '}') {
                    return result;
                }
                if (current != ',') {
                    throw new IllegalArgumentException("Expected ',' or '}' at position " + (index - 1));
                }
            }
        }

        private List<Object> readArray() {
            List<Object> result = new ArrayList<Object>();
            index++;
            skipWhitespace();
            if (!atEnd() && text.charAt(index) == ']') {
                index++;
                return result;
            }
            while (true) {
                result.add(readValue());
                skipWhitespace();
                if (atEnd()) {
                    throw new IllegalArgumentException("Unclosed JSON array");
                }
                char current = text.charAt(index++);
                if (current == ']') {
                    return result;
                }
                if (current != ',') {
                    throw new IllegalArgumentException("Expected ',' or ']' at position " + (index - 1));
                }
            }
        }

        private String readString() {
            index++;
            StringBuilder result = new StringBuilder();
            while (!atEnd()) {
                char current = text.charAt(index++);
                if (current == '"') {
                    return result.toString();
                }
                if (current != '\\') {
                    result.append(current);
                    continue;
                }
                if (atEnd()) {
                    break;
                }
                char escaped = text.charAt(index++);
                if (escaped == 'u') {
                    if (index + 4 > text.length()) {
                        throw new IllegalArgumentException("Invalid unicode escape");
                    }
                    try {
                        result.append((char) Integer.parseInt(text.substring(index, index + 4), 16));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Invalid unicode escape", e);
                    }
                    index += 4;
                    continue;
                }
                switch (escaped) {
                    case 'n': result.append('\n'); break;
                    case 'r': result.append('\r'); break;
                    case 't': result.append('\t'); break;
                    case 'b': result.append('\b'); break;
                    case 'f': result.append('\f'); break;
                    default: result.append(escaped); break;
                }
            }
            throw new IllegalArgumentException("Unclosed JSON string");
        }

        private Number readNumber() {
            int start = index;
            while (!atEnd()) {
                char current = text.charAt(index);
                if ((current >= '0' && current <= '9') || current == '-' || current == '+'
                        || current == '.' || current == 'e' || current == 'E') {
                    index++;
                } else {
                    break;
                }
            }
            if (start == index) {
                throw new IllegalArgumentException("Invalid JSON value at position " + index);
            }
            String raw = text.substring(start, index);
            try {
                if (raw.indexOf('.') < 0 && raw.indexOf('e') < 0 && raw.indexOf('E') < 0) {
                    return Long.valueOf(raw);
                }
                return Double.valueOf(raw);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid JSON number: " + raw, e);
            }
        }
    }
}
