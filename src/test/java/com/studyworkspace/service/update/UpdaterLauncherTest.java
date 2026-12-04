package com.studyworkspace.service.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdaterLauncherTest {

    @Test
    void resolvesBundledJavaExeOnWindows(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space").resolve("Program Files");
        Path java = touch(install.resolve("runtime").resolve("bin").resolve("java.exe"));
        touch(install.resolve("runtime").resolve("bin").resolve("javaw.exe"));

        Path resolved = UpdaterLauncher.resolveJava(install, null, "Windows 11");

        assertEquals(java.toAbsolutePath().normalize(), resolved);
    }

    @Test
    void fallsBackToBundledJavawWhenJavaExeIsMissing(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space");
        Path javaw = touch(install.resolve("runtime").resolve("bin").resolve("javaw.exe"));

        Path resolved = UpdaterLauncher.resolveJava(install, null, "Windows 10");

        assertEquals(javaw.toAbsolutePath().normalize(), resolved);
    }

    @Test
    void reportsMissingJavaExe(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space");
        Files.createDirectories(install.resolve("runtime").resolve("bin"));

        IOException error = assertThrows(IOException.class,
                () -> UpdaterLauncher.resolveJava(install, null, "Windows 11"));

        assertTrue(error.getMessage().contains("Bundled Java runtime is missing"));
        assertTrue(error.getMessage().contains("java.exe"));
    }

    @Test
    void prefersBundledRuntimeOverJavaHome(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space");
        Path bundled = touch(install.resolve("runtime").resolve("bin").resolve("java.exe"));
        Path externalRuntime = touch(directory.resolve("other-jdk").resolve("bin").resolve("java.exe"))
                .getParent().getParent();

        Path resolved = UpdaterLauncher.resolveJava(install, externalRuntime, "Windows 11");

        assertEquals(bundled.toAbsolutePath().normalize(), resolved);
    }

    @Test
    void doesNotFallBackToJavaHomeOutsideInstallation(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space");
        Files.createDirectories(install.resolve("runtime").resolve("bin"));
        Path externalRuntime = touch(directory.resolve("other-jdk").resolve("bin").resolve("java.exe"))
                .getParent().getParent();

        IOException error = assertThrows(IOException.class,
                () -> UpdaterLauncher.resolveJava(install, externalRuntime, "Windows 11"));

        assertTrue(error.getMessage().contains(install.resolve("runtime")
                .resolve("bin").resolve("java.exe").toString()));
        assertTrue(!error.getMessage().contains(externalRuntime.toString()));
    }

    @Test
    void launchCommandUsesListArgumentsAndPreservesSpaces(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space").resolve("Program Files");
        Path java = touch(install.resolve("runtime").resolve("bin").resolve("java.exe"));
        Path updater = touch(install.resolve("app").resolve("updater.jar"));
        Path request = touch(directory.resolve("update request.json"));

        List<String> command = UpdaterLauncher.command(java, updater, request);

        assertEquals(Arrays.asList(
                java.toAbsolutePath().normalize().toString(),
                "-jar",
                updater.toAbsolutePath().normalize().toString(),
                request.toAbsolutePath().normalize().toString()), command);
        assertTrue(command.get(0).contains("Study Space"));
    }

    @Test
    void failedLaunchReportsCommandAndCause(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space");
        Path java = touch(install.resolve("runtime").resolve("bin").resolve("java.exe"));
        Path updater = touch(install.resolve("app").resolve("updater.jar"));
        Path request = touch(directory.resolve("update request.json"));
        AtomicReference<List<String>> launched = new AtomicReference<List<String>>();

        IOException error = assertThrows(IOException.class, () -> UpdaterLauncher.start(
                java, updater, request, command -> {
                    launched.set(command);
                    throw new IOException("CreateProcess error=2");
                }));

        assertTrue(error.getMessage().contains("Unable to start the StudySpace updater"));
        assertTrue(error.getMessage().contains("java.exe"));
        assertEquals("CreateProcess error=2", error.getCause().getMessage());
        assertEquals(Arrays.asList(
                java.toAbsolutePath().normalize().toString(),
                "-jar",
                updater.toAbsolutePath().normalize().toString(),
                request.toAbsolutePath().normalize().toString()), launched.get());
    }

    @Test
    void missingUpdaterComponentIsReportedBeforeLaunch(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("Study Space");
        Path java = touch(install.resolve("runtime").resolve("bin").resolve("java.exe"));
        Path request = touch(directory.resolve("update request.json"));

        IOException error = assertThrows(IOException.class, () -> UpdaterLauncher.start(
                java, install.resolve("app").resolve("updater.jar"), request));

        assertTrue(error.getMessage().contains("Updater component is missing"));
    }

    private static Path touch(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Files.write(path, new byte[] { 0 });
        return path;
    }
}
