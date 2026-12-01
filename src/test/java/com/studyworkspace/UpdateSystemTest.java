package com.studyworkspace;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.service.update.UpdateChecker;
import com.studyworkspace.service.update.UpdateInfo;
import com.studyworkspace.service.update.UpdateUrls;
import com.studyworkspace.service.update.UpdateVerifier;
import com.studyworkspace.service.update.VersionInfo;

class UpdateSystemTest {
    private static final String SHA_256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    void versionComparisonUnderstandsSemVerAndBuildMetadata() {
        assertTrue(VersionInfo.isNewer("4.1.0", "4.0.0"));
        assertTrue(VersionInfo.isNewer("4.1.0-beta.1", "4.0.9"));
        assertTrue(VersionInfo.isNewer("4.1.0", "4.1.0-beta.2"));
        assertFalse(VersionInfo.isNewer("4.1.0+build.5", "4.1.0+build.4"));
        assertEquals("V4.2.0", VersionInfo.display("4.2.0+build.7"));
    }

    @Test
    void manifestProvidesVerifiedUpdateAsset() {
        String json = "{"
                + "\"version\":\"4.1.0\",\"tag\":\"v4.1.0\","
                + "\"notes\":\"Improvements\",\"channel\":\"Stable\","
                + "\"assets\":[{\"name\":\"StudySpace-Update.zip\","
                + "\"url\":\"https://github.com/phungbatam/Study_Space/releases/download/v4.1.0/StudySpace-Update.zip\","
                + "\"size\":1024,\"sha256\":\"" + SHA_256 + "\"}]}";
        UpdateInfo info = UpdateInfo.fromLatestJson(json);
        assertEquals("4.1.0", info.version());
        assertEquals("Improvements", info.notes());
        assertNotNull(info.updateAsset());
        assertTrue(info.updateAsset().verified());
        assertTrue(info.hasUpdatePackage());
    }

    @Test
    void githubReleaseJsonSkipsDraftsAndPrereleases() {
        String json = "["
                + "{\"tag_name\":\"v4.2.0-beta\",\"draft\":false,\"prerelease\":true,\"assets\":[]},"
                + "{\"tag_name\":\"v4.2.0\",\"draft\":true,\"prerelease\":false,\"assets\":[]},"
                + "{\"tag_name\":\"v4.1.0\",\"draft\":false,\"prerelease\":false,\"assets\":[]}]";
        UpdateInfo stable = UpdateInfo.fromReleaseJson(json, false);
        assertNotNull(stable);
        assertEquals("4.1.0", stable.version());
        assertEquals("Stable", stable.channel());
    }

    @Test
    void checkerUsesManifestForChecksumAndNotes() throws IOException {
        String release = "{\"tag_name\":\"v4.1.0\",\"prerelease\":false,"
                + "\"assets\":[{\"name\":\"latest.json\","
                + "\"url\":\"https://raw.githubusercontent.com/phungbatam/Study_Space/main/latest.json\"}]}";
        String manifest = "{\"version\":\"4.1.0\",\"notes\":\"From manifest\","
                + "\"assets\":[{\"name\":\"StudySpace-Update.zip\","
                + "\"url\":\"https://github.com/phungbatam/Study_Space/releases/download/v4.1.0/StudySpace-Update.zip\","
                + "\"size\":2048,\"sha256\":\"" + SHA_256 + "\"}]}";
        UpdateChecker checker = new UpdateChecker(url -> url.contains("latest.json") ? manifest : release);
        UpdateInfo info = checker.check(false);
        assertNotNull(info);
        assertEquals("From manifest", info.notes());
        assertTrue(info.hasUpdatePackage());
    }

    @Test
    void untrustedDownloadUrlsAreRejected() {
        assertThrows(IOException.class, () -> UpdateUrls.requireTrusted("https://evil.example/update.zip"));
        assertDoesNotThrow(() -> UpdateUrls.requireTrusted(
                "https://github.com/phungbatam/Study_Space/releases/download/v4.1.0/StudySpace-Update.zip"));
    }

    @Test
    void archiveValidationRejectsTraversalAndRestrictedPaths() {
        assertDoesNotThrow(() -> UpdateVerifier.validateEntryName("app/study-manager.jar"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("../evil.txt"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("runtime/bin/java.exe"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("app/updater.jar"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("app/studyspace.db"));
    }

    @Test
    void checksumMustMatchExactly(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("package.bin");
        Files.write(file, "studyspace".getBytes(StandardCharsets.UTF_8));
        String actual = UpdateVerifier.sha256(file);
        assertEquals(64, actual.length());
        assertDoesNotThrow(() -> UpdateVerifier.verify(file, actual));
        assertThrows(IOException.class, () -> UpdateVerifier.verify(file, SHA_256));
    }
}
