package com.studyworkspace.service.update;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

final class UpdaterLauncher {
    interface ProcessStarter {
        Process start(List<String> command) throws IOException;
    }

    private UpdaterLauncher() {
    }

    static Path resolveJava(Path installDir, Path javaHome, String osName) throws IOException {
        boolean windows = isWindows(osName);
        Path installRoot = installDir == null ? null : installDir.toAbsolutePath().normalize();
        List<Path> runtimes = new ArrayList<Path>();
        if (installRoot != null) {
            runtimes.add(installRoot.resolve("runtime"));
        }
        if (javaHome != null) {
            Path home = javaHome.toAbsolutePath().normalize();
            if (installRoot == null || home.startsWith(installRoot)) {
                if (!runtimes.contains(home)) {
                    runtimes.add(home);
                }
            }
        }

        List<Path> expected = new ArrayList<Path>();
        for (Path runtime : runtimes) {
            for (String launcher : launchers(windows)) {
                Path candidate = runtime.resolve("bin").resolve(launcher);
                expected.add(candidate);
                if (isUsable(candidate, windows)) {
                    return candidate;
                }
            }
        }

        StringBuilder message = new StringBuilder(
                "Bundled Java runtime is missing or incomplete. Reinstall StudySpace using the official installer.");
        if (!expected.isEmpty()) {
            message.append(" Expected executable: ").append(expected.get(0));
        }
        throw new IOException(message.toString());
    }

    static List<String> command(Path javaExecutable, Path updaterJar, Path requestFile) {
        List<String> command = new ArrayList<String>(4);
        command.add(javaExecutable.toAbsolutePath().normalize().toString());
        command.add("-jar");
        command.add(updaterJar.toAbsolutePath().normalize().toString());
        command.add(requestFile.toAbsolutePath().normalize().toString());
        return Collections.unmodifiableList(command);
    }

    static Process start(Path javaExecutable, Path updaterJar, Path requestFile) throws IOException {
        return start(javaExecutable, updaterJar, requestFile, new ProcessStarter() {
            @Override
            public Process start(List<String> command) throws IOException {
                return new ProcessBuilder(command).start();
            }
        });
    }

    static Process start(Path javaExecutable, Path updaterJar, Path requestFile,
                         ProcessStarter starter) throws IOException {
        if (starter == null) {
            throw new IllegalArgumentException("Process starter is required");
        }
        if (!Files.isRegularFile(javaExecutable)) {
            throw new IOException("Bundled Java executable is missing: "
                    + javaExecutable.toAbsolutePath().normalize());
        }
        if (!Files.isRegularFile(updaterJar)) {
            throw new IOException("Updater component is missing: "
                    + updaterJar.toAbsolutePath().normalize());
        }
        if (!Files.isRegularFile(requestFile)) {
            throw new IOException("Update request file is missing: "
                    + requestFile.toAbsolutePath().normalize());
        }
        List<String> command = command(javaExecutable, updaterJar, requestFile);
        try {
            Process process = starter.start(command);
            if (process == null) {
                throw new IOException("The process starter returned no process");
            }
            return process;
        } catch (IOException e) {
            String detail = e.getMessage() == null || e.getMessage().trim().isEmpty()
                    ? "" : " " + e.getMessage();
            throw new IOException("Unable to start the StudySpace updater with "
                    + javaExecutable.toAbsolutePath().normalize()
                    + ". The bundled Java runtime may be missing or blocked." + detail, e);
        }
    }

    private static List<String> launchers(boolean windows) {
        if (windows) {
            return Arrays.asList("java.exe", "javaw.exe");
        }
        return Collections.singletonList("java");
    }

    private static boolean isUsable(Path path, boolean windows) {
        return Files.isRegularFile(path) && (windows || Files.isExecutable(path));
    }

    private static boolean isWindows(String osName) {
        return osName != null && osName.toLowerCase(Locale.ROOT).contains("win");
    }
}
