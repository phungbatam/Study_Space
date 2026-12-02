package com.studyworkspace.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.studyworkspace.service.update.Json;

public final class JsonFileProvider implements ConfigurationProvider {
    private static final int MAX_BACKUPS = 20;

    private final String name;
    private final Path path;
    private final Path backupDir;

    public JsonFileProvider(String name, Path path) {
        this.name = name;
        this.path = path.toAbsolutePath().normalize();
        Path parent = this.path.getParent();
        this.backupDir = parent == null ? this.path.resolveSibling(".backup")
                : parent.resolve(".backup");
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public Path path() {
        return path;
    }

    @Override
    public Map<String, Object> read() throws IOException {
        if (!Files.exists(path)) {
            return null;
        }
        String text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        Object parsed;
        try {
            parsed = Json.parse(text);
        } catch (IllegalArgumentException e) {
            throw parseError(text, e.getMessage());
        }
        if (!(parsed instanceof Map)) {
            throw new ConfigurationParseException(path, "The configuration root must be a JSON object.", 1, 1);
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> object = (Map<String, Object>) parsed;
        return object;
    }

    @Override
    public void write(Map<String, Object> data) throws IOException {
        writeJson(path, data);
        pruneBackups();
    }

    @Override
    public void delete() throws IOException {
        Files.deleteIfExists(path);
    }

    public void backup() throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        Files.createDirectories(backupDir);
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS").format(new Date());
        Path target = backupDir.resolve(path.getFileName().toString() + "." + stamp + ".bak");
        Files.copy(path, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public List<Path> backups() {
        List<Path> result = new ArrayList<Path>();
        if (!Files.isDirectory(backupDir)) {
            return result;
        }
        String prefix = path.getFileName().toString() + ".";
        try (java.util.stream.Stream<Path> stream = Files.list(backupDir)) {
            stream.filter(Files::isRegularFile)
                    .filter(item -> item.getFileName().toString().startsWith(prefix))
                    .filter(item -> item.getFileName().toString().endsWith(".bak"))
                    .forEach(result::add);
        } catch (IOException e) {
            return result;
        }
        Collections.sort(result, new Comparator<Path>() {
            @Override
            public int compare(Path first, Path second) {
                return second.getFileName().toString().compareTo(first.getFileName().toString());
            }
        });
        return result;
    }

    public Path latestBackup() {
        List<Path> backups = backups();
        return backups.isEmpty() ? null : backups.get(0);
    }

    public void restoreLatest() throws IOException {
        Path latest = latestBackup();
        if (latest == null) {
            throw new IOException("No backup exists for " + path.getFileName() + ".");
        }
        restore(latest);
    }

    public void restore(Path backup) throws IOException {
        if (backup == null || !Files.isRegularFile(backup)) {
            throw new IOException("Backup file does not exist.");
        }
        Files.createDirectories(path.getParent());
        Files.copy(backup, path, StandardCopyOption.REPLACE_EXISTING);
    }

    public static void writeJson(Path target, Map<String, Object> data) throws IOException {
        Path parent = target.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        String text = Json.writePretty(data);
        Path temp = Files.createTempFile(parent, target.getFileName().toString(), ".tmp");
        try {
            Files.write(temp, text.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void pruneBackups() {
        List<Path> backups = backups();
        for (int i = MAX_BACKUPS; i < backups.size(); i++) {
            try {
                Files.deleteIfExists(backups.get(i));
            } catch (IOException ignored) {
            }
        }
    }

    private ConfigurationParseException parseError(String text, String message) {
        int position = -1;
        String marker = "position ";
        int index = message == null ? -1 : message.indexOf(marker);
        if (index >= 0) {
            int start = index + marker.length();
            int end = start;
            while (end < message.length() && Character.isDigit(message.charAt(end))) {
                end++;
            }
            try {
                position = Integer.parseInt(message.substring(start, end));
            } catch (RuntimeException ignored) {
                position = -1;
            }
        }
        if (position < 0) {
            return new ConfigurationParseException(path, message, 1, 1);
        }
        int line = 1;
        int column = 1;
        int limit = Math.min(position, text.length());
        for (int i = 0; i < limit; i++) {
            if (text.charAt(i) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new ConfigurationParseException(path, message, line, column);
    }
}
