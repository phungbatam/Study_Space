package com.studyworkspace.service.update;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class UpdateVerifier {
    private static final int MAX_ENTRIES = 2000;
    private static final long MAX_UNCOMPRESSED = 600L * 1024L * 1024L;
    private static final int BUFFER_SIZE = 8192;

    private UpdateVerifier() {
    }

    public static String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[BUFFER_SIZE];
            try (InputStream input = Files.newInputStream(file)) {
                int read;
                while ((read = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }
            StringBuilder result = new StringBuilder();
            for (byte value : digest.digest()) {
                result.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xFF));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 is unavailable", e);
        }
    }

    public static void verify(Path file, String expected) throws IOException {
        if (expected == null || !expected.trim().matches("[a-fA-F0-9]{64}")) {
            throw new IOException("Hash mismatch: release metadata does not contain a valid SHA-256 checksum");
        }
        String actual = sha256(file);
        if (!actual.equalsIgnoreCase(expected.trim())) {
            throw new IOException("Hash mismatch: expected " + expected.trim().toLowerCase(java.util.Locale.ROOT)
                    + " but got " + actual + ". The update package may have been modified or corrupted.");
        }
    }

    public static void validateArchive(Path file) throws IOException {
        int entries = 0;
        long total = 0;
        try (ZipInputStream input = new ZipInputStream(Files.newInputStream(file))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                entries++;
                if (entries > MAX_ENTRIES) {
                    throw new IOException("Update archive contains too many files");
                }
                validateEntryName(entry.getName());
                if (entry.isDirectory()) {
                    continue;
                }
                byte[] buffer = new byte[BUFFER_SIZE];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_UNCOMPRESSED) {
                        throw new IOException("Update archive exceeds the allowed size");
                    }
                }
            }
        }
        if (entries == 0) {
            throw new IOException("Update archive is empty or corrupted");
        }
    }

    public static void validateEntryName(String rawName) throws IOException {
        if (rawName == null || rawName.trim().isEmpty()) {
            throw new IOException("Update archive has an invalid entry name");
        }
        String name = rawName.replace('\\', '/');
        if (name.startsWith("/") || name.startsWith("//") || name.matches("^[A-Za-z]:.*")) {
            throw new IOException("Update archive contains an absolute path");
        }
        if (name.indexOf('\0') >= 0) {
            throw new IOException("Update archive contains an invalid path");
        }
        String normalized = name.startsWith("./") ? name.substring(2) : name;
        String[] parts = normalized.split("/");
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                throw new IOException("Update archive contains a path traversal entry");
            }
        }
        if (normalized.isEmpty() || normalized.endsWith("/")) {
            return;
        }
        String lower = normalized.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("runtime/") || lower.endsWith("/updater.jar")
                || lower.contains("/.studyspace/") || lower.contains("app.properties")
                || lower.contains("studyspace.db")) {
            throw new IOException("Update archive contains a restricted application path");
        }
    }
}
