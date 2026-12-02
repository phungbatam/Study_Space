package com.studyworkspace.service.update;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Map;

import com.studyworkspace.config.AppConfig;
import com.studyworkspace.utils.StreamUtils;

public final class UpdateInstaller {
    public static final class Status {
        private final boolean success;
        private final String version;
        private final String message;

        public Status(boolean success, String version, String message) {
            this.success = success;
            this.version = version == null ? "" : version;
            this.message = message == null ? "" : message;
        }

        public boolean success() { return success; }
        public String version() { return version; }
        public String message() { return message; }
    }

    public static Path updateRoot() {
        return AppConfig.getUserDataDir().resolve("updates");
    }

    public static Path downloadDir() {
        return updateRoot().resolve("downloads");
    }

    public static Path statusFile() {
        return updateRoot().resolve("status.json");
    }

    private UpdateInstaller() {
    }

    public static boolean supported() {
        return VersionInfo.installed();
    }

    public static void prepare(UpdateInfo info, Path packageFile) throws IOException {
        if (!supported()) {
            throw new IOException("In-place updates require the installed Windows version of StudySpace");
        }
        if (info == null || info.updateAsset() == null) {
            throw new IOException("Release metadata does not contain an update package");
        }
        UpdateSignature.Result signature = UpdateSignature.verify(info);
        if (!signature.verified()) {
            throw new IOException(signature.message());
        }
        if (!VersionInfo.isNewer(info.version(), VersionInfo.version())) {
            throw new IOException("This update is not newer than the installed version (downgrade rejected)");
        }
        UpdateVerifier.verify(packageFile, info.updateAsset().sha256());
        UpdateVerifier.validateArchive(packageFile);
        Path installDir = installationDirectory();
        Path updaterJar = installDir.resolve("app").resolve("updater.jar");
        if (!Files.isRegularFile(updaterJar)) {
            throw new IOException("Updater component is missing from this installation");
        }
        String runtime = System.getProperty("java.home", "");
        String launcher = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")
                ? "javaw.exe" : "java";
        Path javaExecutable = Paths.get(runtime, "bin", launcher);
        if (!Files.isExecutable(javaExecutable)) {
            javaExecutable = Paths.get(runtime, "bin", "java");
        }
        Path root = updateRoot();
        Files.createDirectories(root);
        Path request = root.resolve("update-request.json");
        String pid = processId();
        String json = "{"
                + "\"zip\":" + quote(packageFile.toAbsolutePath().toString()) + ","
                + "\"installDir\":" + quote(installDir.toAbsolutePath().toString()) + ","
                + "\"version\":" + quote(info.version()) + ","
                + "\"sha256\":" + quote(info.updateAsset().sha256()) + ","
                + "\"parentPid\":" + pid + ","
                + "\"waitForParent\":true,"
                + "\"launch\":true,"
                + "\"statusFile\":" + quote(statusFile().toAbsolutePath().toString()) + ","
                + "\"logFile\":" + quote(root.resolve("updater.log").toAbsolutePath().toString())
                + "}";
        Files.write(request, json.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        Files.deleteIfExists(statusFile());
        new ProcessBuilder(javaExecutable.toString(), "-jar", updaterJar.toAbsolutePath().toString(),
                request.toAbsolutePath().toString()).start();
    }

    public static Status consumeStatus() {
        Path file = statusFile();
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            Map<String, Object> status = Json.object(Json.parse(new String(
                    StreamUtils.readAllBytes(Files.newInputStream(file)), StandardCharsets.UTF_8)));
            String result = Json.string(status.get("result"));
            if (result.isEmpty()) {
                return null;
            }
            return new Status("SUCCESS".equalsIgnoreCase(result), Json.string(status.get("version")),
                    Json.string(status.get("message")));
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static void clearStatus() {
        try {
            Files.deleteIfExists(statusFile());
        } catch (IOException ignored) {
        }
    }

    public static void cleanupOldBackups() {
        Path backups;
        try {
            backups = installationDirectory().resolveSibling(".studyspace-updater").resolve("backup");
        } catch (RuntimeException e) {
            return;
        }
        if (!Files.isDirectory(backups)) {
            return;
        }
        long cutoff = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L;
        try (java.util.stream.Stream<Path> children = Files.list(backups)) {
            children.filter(child -> lastModified(child) < cutoff).forEach(child -> {
                try {
                    Files.walk(child).sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                        }
                    });
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static Path installationDirectory() {
        try {
            Path jar = Paths.get(UpdateInstaller.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI());
            Path appDir = jar.getParent();
            Path installDir = appDir != null && "app".equals(appDir.getFileName().toString())
                    ? appDir.getParent() : appDir;
            if (installDir == null) {
                throw new IOException("Cannot determine installation directory");
            }
            return installDir;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot determine installation directory", e);
        }
    }

    private static String processId() {
        String name = java.lang.management.ManagementFactory.getRuntimeMXBean().getName();
        int at = name.indexOf('@');
        String value = at > 0 ? name.substring(0, at) : "0";
        return value.matches("\\d+") ? value : "0";
    }

    private static long lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException e) {
            return System.currentTimeMillis();
        }
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
