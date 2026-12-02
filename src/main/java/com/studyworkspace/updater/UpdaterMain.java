package com.studyworkspace.updater;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import com.studyworkspace.service.update.Json;
import com.studyworkspace.service.update.UpdateVerifier;

public final class UpdaterMain {
    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";
    private static final int RETRY_COUNT = 8;
    private static final long RETRY_DELAY_MS = 500L;

    public static final class Result {
        private final boolean success;
        private final String message;
        private final Path backup;

        public Result(boolean success, String message, Path backup) {
            this.success = success;
            this.message = message == null ? "" : message;
            this.backup = backup;
        }

        public boolean success() { return success; }
        public String message() { return message; }
        public Path backup() { return backup; }
    }

    private UpdaterMain() {
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: UpdaterMain <update-request.json>");
            System.exit(2);
            return;
        }
        Result result;
        try {
            result = run(Paths.get(args[0]));
        } catch (Exception e) {
            result = new Result(false, e.getMessage() == null ? "Updater failed" : e.getMessage(), null);
        }
        System.exit(result.success() ? 0 : 1);
    }

    public static Result run(Path requestFile) throws IOException {
        Map<String, Object> request = Json.object(Json.parse(new String(
                com.studyworkspace.utils.StreamUtils.readAllBytes(Files.newInputStream(requestFile)),
                StandardCharsets.UTF_8)));
        Path zip = Paths.get(Json.string(request.get("zip")));
        Path installDir = Paths.get(Json.string(request.get("installDir")));
        Path statusFile = Paths.get(Json.string(request.get("statusFile")));
        Path logFile = Json.string(request.get("logFile")).isEmpty() ? null
                : Paths.get(Json.string(request.get("logFile")));
        String version = Json.string(request.get("version"));
        boolean waitForParent = Json.bool(request.get("waitForParent"), true);
        boolean launch = Json.bool(request.get("launch"), true);
        int parentPid = (int) Json.number(request.get("parentPid"), 0);
        Path workDir = installDir.resolveSibling(".studyspace-updater");
        Path staging = workDir.resolve("staging").resolve(String.valueOf(System.currentTimeMillis()));
        Path backup = workDir.resolve("backup").resolve(String.valueOf(System.currentTimeMillis()));
        List<Path> replaced = new ArrayList<Path>();
        Result result;
        try {
            log(logFile, "Starting update to " + version);
            if (waitForParent && parentPid > 0) {
                waitForExit(parentPid, logFile);
            }
            if (!Files.isRegularFile(zip)) {
                throw new IOException("Update package is missing: " + zip);
            }
            UpdateVerifier.verify(zip, Json.string(request.get("sha256")));
            UpdateVerifier.validateArchive(zip);
            Files.createDirectories(staging);
            extract(zip, staging);
            Files.createDirectories(backup);
            backupApplication(installDir, backup, logFile);
            replaceFiles(staging, installDir, replaced, logFile);
            verifyInstallation(installDir);
            result = new Result(true, "Update installed", backup);
            log(logFile, "Update installed successfully");
        } catch (Exception e) {
            String message = e.getMessage() == null ? "Update failed" : e.getMessage();
            log(logFile, "Update failed: " + message);
            rollback(replaced, installDir, backup, logFile);
            result = new Result(false, message, backup);
        } finally {
            deleteTree(staging);
        }
        writeStatus(statusFile, result, version);
        if (launch) {
            try {
                launchApplication(installDir, logFile);
            } catch (IOException relaunch) {
                log(logFile, "Relaunch failed: " + relaunch.getMessage());
            }
        }
        return result;
    }

    private static void waitForExit(int pid, Path logFile) {
        long deadline = System.currentTimeMillis() + 30000L;
        while (System.currentTimeMillis() < deadline && processAlive(pid)) {
            try {
                Thread.sleep(300L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        log(logFile, "Parent process check finished for PID " + pid);
    }

    private static boolean processAlive(int pid) {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            return false;
        }
        try {
            Process process = new ProcessBuilder("tasklist", "/FI", "PID eq " + pid, "/NH").start();
            String output = new String(com.studyworkspace.utils.StreamUtils.readAllBytes(process.getInputStream()),
                    StandardCharsets.UTF_8);
            process.waitFor();
            return output.contains(String.valueOf(pid));
        } catch (Exception e) {
            return false;
        }
    }

    private static void extract(Path zip, Path staging) throws IOException {
        try (ZipInputStream input = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry entry;
            byte[] buffer = new byte[16384];
            while ((entry = input.getNextEntry()) != null) {
                UpdateVerifier.validateEntryName(entry.getName());
                String name = entry.getName().replace('\\', '/');
                Path target = staging;
                for (String part : name.split("/")) {
                    if (!part.isEmpty() && !".".equals(part)) {
                        target = target.resolve(part);
                    }
                }
                if (entry.isDirectory() || name.endsWith("/")) {
                    Files.createDirectories(target);
                    continue;
                }
                Files.createDirectories(target.getParent());
                try (OutputStream output = Files.newOutputStream(target)) {
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                }
            }
        }
    }

    private static void backupApplication(Path installDir, Path backup, Path logFile) throws IOException {
        if (!Files.isDirectory(installDir)) {
            throw new IOException("Installation directory is missing: " + installDir);
        }
        try (java.util.stream.Stream<Path> files = Files.list(installDir)) {
            files.filter(Files::isRegularFile).forEach(file -> copyQuietly(file,
                    backup.resolve(file.getFileName().toString()), logFile));
        }
        Path appDir = installDir.resolve("app");
        if (Files.isDirectory(appDir)) {
            Files.walkFileTree(appDir, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (!"updater.jar".equals(file.getFileName().toString())) {
                        copyQuietly(file, backup.resolve("app").resolve(appDir.relativize(file)), logFile);
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    private static void replaceFiles(Path staging, Path installDir, List<Path> replaced, Path logFile)
            throws IOException {
        List<Path> sources = new ArrayList<Path>();
        try (java.util.stream.Stream<Path> files = Files.walk(staging)) {
            files.filter(Files::isRegularFile).forEach(sources::add);
        }
        if (sources.isEmpty()) {
            throw new IOException("Update package does not contain application files");
        }
        for (Path source : sources) {
            String relative = staging.relativize(source).toString().replace('\\', '/');
            String lower = relative.toLowerCase(Locale.ROOT);
            if (lower.startsWith("runtime/") || lower.endsWith("/updater.jar")
                    || "updater.jar".equals(lower) || lower.contains(".studyspace")) {
                log(logFile, "Skipping preserved file: " + relative);
                continue;
            }
            Path target = installDir.resolve(relative.replace('/', java.io.File.separatorChar));
            Files.createDirectories(target.getParent());
            replaceOne(source, target, logFile);
            replaced.add(target);
        }
        if (replaced.isEmpty()) {
            throw new IOException("No replaceable application files were found");
        }
    }

    private static void replaceOne(Path source, Path target, Path logFile) throws IOException {
        Path temporary = target.resolveSibling(target.getFileName().toString() + ".new");
        IOException failure = null;
        for (int attempt = 0; attempt < RETRY_COUNT; attempt++) {
            try {
                Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException atomicFailure) {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
                log(logFile, "Replaced " + target.getFileName());
                return;
            } catch (IOException e) {
                failure = e;
                try {
                    Thread.sleep(RETRY_DELAY_MS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw new IOException("Cannot replace " + target.getFileName() + ": "
                + (failure == null ? "unknown error" : failure.getMessage()));
    }

    private static void rollback(List<Path> replaced, Path installDir, Path backup, Path logFile) {
        for (int index = replaced.size() - 1; index >= 0; index--) {
            Path target = replaced.get(index);
            Path relative;
            try {
                relative = installDir.relativize(target);
            } catch (IllegalArgumentException e) {
                relative = target.getFileName();
            }
            Path source = backup.resolve(relative);
            try {
                if (Files.isRegularFile(source)) {
                    replaceOne(source, target, logFile);
                }
            } catch (IOException e) {
                log(logFile, "Rollback failed for " + target + ": " + e.getMessage());
            }
        }
    }

    private static void verifyInstallation(Path installDir) throws IOException {
        Path executable = installDir.resolve("StudySpace.exe");
        Path applicationJar = installDir.resolve("app").resolve("study-manager.jar");
        if (!Files.isRegularFile(executable) || Files.size(executable) < 1024L) {
            throw new IOException("Installed application launcher is missing or corrupt");
        }
        if (!Files.isRegularFile(applicationJar) || Files.size(applicationJar) < 1024L) {
            throw new IOException("Installed application jar is missing or corrupt");
        }
    }

    private static void launchApplication(Path installDir, Path logFile) throws IOException {
        Path executable = installDir.resolve("StudySpace.exe");
        if (!Files.isRegularFile(executable)) {
            throw new IOException("StudySpace.exe was not found after the update");
        }
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            new ProcessBuilder("cmd.exe", "/c", "start", "\"\"", "\"" + executable.toString() + "\"").start();
        } else {
            new ProcessBuilder(executable.toString()).start();
        }
        log(logFile, "Launched " + executable);
    }

    private static void copyQuietly(Path source, Path target, Path logFile) {
        try {
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log(logFile, "Backup failed for " + source + ": " + e.getMessage());
        }
    }

    private static void deleteTree(Path folder) {
        if (folder == null || !Files.exists(folder)) {
            return;
        }
        try {
            Files.walkFileTree(folder, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.deleteIfExists(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException error) throws IOException {
                    Files.deleteIfExists(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static void log(Path file, String message) {
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            String line = java.time.LocalDateTime.now() + " " + message + System.lineSeparator();
            Files.write(file, line.getBytes(StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }

    private static void writeStatus(Path file, Result result, String version) {
        if (file == null || file.toString().trim().isEmpty()) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            String json = "{\"result\":\"" + (result.success() ? SUCCESS : FAILED) + "\""
                    + ",\"version\":\"" + escape(version) + "\""
                    + ",\"message\":\"" + escape(result.message()) + "\""
                    + ",\"timestamp\":" + System.currentTimeMillis() + "}";
            Files.write(file, json.getBytes(StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.TRUNCATE_EXISTING,
                    java.nio.file.StandardOpenOption.WRITE);
        } catch (IOException ignored) {
        }
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
