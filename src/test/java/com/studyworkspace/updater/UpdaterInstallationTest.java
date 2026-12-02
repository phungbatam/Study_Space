package com.studyworkspace.updater;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.service.update.Json;
import com.studyworkspace.service.update.UpdateVerifier;

class UpdaterInstallationTest {
    private static final String WRONG_SHA =
            "0000000000000000000000000000000000000000000000000000000000000000";

    @Test
    void installsFilesPreservesUntouchedDataAndReportsSuccess(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("install");
        Files.createDirectories(install.resolve("app"));
        byte[] oldExe = filled(2048, (byte) 'O');
        byte[] oldJar = filled(4096, (byte) 'A');
        Files.write(install.resolve("StudySpace.exe"), oldExe);
        Files.write(install.resolve("app").resolve("study-manager.jar"), oldJar);
        Files.write(install.resolve("app").resolve("StudySpace.cfg"), "cfg-sentinel".getBytes(StandardCharsets.UTF_8));
        byte[] database = "user-database-sentinel".getBytes(StandardCharsets.UTF_8);
        Files.write(install.resolve("studyspace.db"), database);

        byte[] newExe = filled(3000, (byte) 'N');
        byte[] newJar = filled(5000, (byte) 'J');
        Map<String, byte[]> entries = new LinkedHashMap<String, byte[]>();
        entries.put("StudySpace.exe", newExe);
        entries.put("app/study-manager.jar", newJar);
        Path zip = directory.resolve("update.zip");
        writeZip(zip, entries);

        Path status = directory.resolve("status.json");
        Path request = writeRequest(directory, zip, install, "4.1.0",
                UpdateVerifier.sha256(zip), status);

        UpdaterMain.Result result = UpdaterMain.run(request);
        assertTrue(result.success(), result.message());
        assertArrayEquals(newExe, Files.readAllBytes(install.resolve("StudySpace.exe")));
        assertArrayEquals(newJar, Files.readAllBytes(install.resolve("app").resolve("study-manager.jar")));
        assertEquals("cfg-sentinel", new String(
                Files.readAllBytes(install.resolve("app").resolve("StudySpace.cfg")), StandardCharsets.UTF_8));
        assertArrayEquals(database, Files.readAllBytes(install.resolve("studyspace.db")));
        assertTrue(result.backup() != null && Files.isDirectory(result.backup()));
        assertEquals("SUCCESS", resultField(status, "result"));
    }

    @Test
    void failedInstallationRollsBackReplacedFiles(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("install");
        Files.createDirectories(install.resolve("app"));
        byte[] oldExe = filled(2048, (byte) 'O');
        byte[] oldJar = filled(4096, (byte) 'A');
        Files.write(install.resolve("StudySpace.exe"), oldExe);
        Files.write(install.resolve("app").resolve("study-manager.jar"), oldJar);

        Map<String, byte[]> entries = new LinkedHashMap<String, byte[]>();
        entries.put("StudySpace.exe", filled(3000, (byte) 'N'));
        entries.put("app/study-manager.jar", "x".getBytes(StandardCharsets.UTF_8));
        Path zip = directory.resolve("update.zip");
        writeZip(zip, entries);

        Path status = directory.resolve("status.json");
        Path request = writeRequest(directory, zip, install, "4.1.0",
                UpdateVerifier.sha256(zip), status);

        UpdaterMain.Result result = UpdaterMain.run(request);
        assertFalse(result.success());
        assertArrayEquals(oldExe, Files.readAllBytes(install.resolve("StudySpace.exe")));
        assertArrayEquals(oldJar, Files.readAllBytes(install.resolve("app").resolve("study-manager.jar")));
        assertEquals("FAILED", resultField(status, "result"));
    }

    @Test
    void checksumMismatchLeavesInstallationUntouched(@TempDir Path directory) throws IOException {
        Path install = directory.resolve("install");
        Files.createDirectories(install.resolve("app"));
        byte[] oldExe = filled(2048, (byte) 'O');
        byte[] oldJar = filled(4096, (byte) 'A');
        Files.write(install.resolve("StudySpace.exe"), oldExe);
        Files.write(install.resolve("app").resolve("study-manager.jar"), oldJar);

        Map<String, byte[]> entries = new LinkedHashMap<String, byte[]>();
        entries.put("StudySpace.exe", filled(3000, (byte) 'N'));
        entries.put("app/study-manager.jar", filled(5000, (byte) 'J'));
        Path zip = directory.resolve("update.zip");
        writeZip(zip, entries);

        Path status = directory.resolve("status.json");
        Path request = writeRequest(directory, zip, install, "4.1.0", WRONG_SHA, status);

        UpdaterMain.Result result = UpdaterMain.run(request);
        assertFalse(result.success());
        assertArrayEquals(oldExe, Files.readAllBytes(install.resolve("StudySpace.exe")));
        assertArrayEquals(oldJar, Files.readAllBytes(install.resolve("app").resolve("study-manager.jar")));
        assertEquals("FAILED", resultField(status, "result"));
    }

    private static Path writeRequest(Path directory, Path zip, Path install, String version,
                                     String sha256, Path status) throws IOException {
        Path request = directory.resolve("update-request.json");
        String json = "{"
                + "\"zip\":" + Json.quote(zip.toAbsolutePath().toString()) + ","
                + "\"installDir\":" + Json.quote(install.toAbsolutePath().toString()) + ","
                + "\"version\":" + Json.quote(version) + ","
                + "\"sha256\":" + Json.quote(sha256) + ","
                + "\"parentPid\":0,"
                + "\"waitForParent\":false,"
                + "\"launch\":false,"
                + "\"statusFile\":" + Json.quote(status.toAbsolutePath().toString()) + ","
                + "\"logFile\":" + Json.quote(directory.resolve("updater.log").toAbsolutePath().toString())
                + "}";
        Files.write(request, json.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    private static String resultField(Path status, String field) throws IOException {
        Map<String, Object> result = Json.object(Json.parse(new String(
                Files.readAllBytes(status), StandardCharsets.UTF_8)));
        return Json.string(result.get(field));
    }

    private static byte[] filled(int size, byte value) {
        byte[] content = new byte[size];
        java.util.Arrays.fill(content, value);
        return content;
    }

    private static void writeZip(Path zip, Map<String, byte[]> entries) throws IOException {
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                output.putNextEntry(new ZipEntry(entry.getKey()));
                output.write(entry.getValue());
                output.closeEntry();
            }
        }
    }
}
