package com.studyworkspace.utils;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class FileUtils {
    private FileUtils() {
    }

    public static String humanSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format("%.1f MB", bytes / (1024.0 * 1024));
        }
        return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }

    public static String extension(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "FILE";
        }
        return filename.substring(dot + 1).toUpperCase();
    }

    public static String safeName(String name) {
        String cleaned = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return cleaned.isEmpty() ? "untitled" : cleaned;
    }

    public static Path copyToDirectory(Path source, Path directory) throws IOException {
        Files.createDirectories(directory);
        String base = safeName(source.getFileName().toString());
        int dot = base.lastIndexOf('.');
        String stem = dot > 0 ? base.substring(0, dot) : base;
        String ext = dot > 0 ? base.substring(dot) : "";
        Path target = directory.resolve(base);
        int counter = 1;
        while (Files.exists(target)) {
            target = directory.resolve(stem + " (" + counter + ")" + ext);
            counter++;
        }
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }

    public static void open(Path path) throws IOException {
        if (!Files.exists(path)) {
            throw new IOException("File does not exist: " + path);
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            throw new IOException("Opening files is not supported on this system");
        }
        Desktop.getDesktop().open(path.toFile());
    }

    public static void reveal(Path path) throws IOException {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            throw new IOException("Revealing files is not supported on this system");
        }
        Path target = Files.exists(path) ? path : path.getParent();
        if (target != null) {
            Desktop.getDesktop().browse(target.toUri());
        }
    }

    public static void openWeb(URI uri) throws IOException {
        if (uri == null) {
            throw new IOException("Link does not exist");
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            throw new IOException("Opening links is not supported on this system");
        }
        Desktop.getDesktop().browse(uri);
    }

    public static long directorySize(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return 0;
        }
        try (java.util.stream.Stream<Path> stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile).mapToLong(p -> {
                try {
                    return Files.size(p);
                } catch (IOException e) {
                    return 0;
                }
            }).sum();
        }
    }
}
