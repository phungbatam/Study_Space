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
import java.security.SecureRandom;
import java.util.Base64;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.service.update.UpdateChecker;
import com.studyworkspace.service.update.UpdateInfo;
import com.studyworkspace.service.update.UpdateSignature;
import com.studyworkspace.service.update.UpdateUrls;
import com.studyworkspace.service.update.UpdateVerifier;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.tools.ReleaseSigner;

import net.i2p.crypto.eddsa.EdDSAPrivateKey;
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable;
import net.i2p.crypto.eddsa.spec.EdDSAPrivateKeySpec;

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
        IOException mismatch = assertThrows(IOException.class, () -> UpdateVerifier.verify(file, SHA_256));
        assertTrue(mismatch.getMessage().startsWith("Hash mismatch:"));
    }

    @Test
    void modifiedUpdatePackageIsRejectedByHash(@TempDir Path directory) throws Exception {
        EdDSANamedCurveSpecHolder keys = new EdDSANamedCurveSpecHolder();
        String keyId = "test-release-key";
        Path manifest = directory.resolve("latest.json");
        Files.write(manifest, unsignedManifest("4.1.0", "Improvements").getBytes(StandardCharsets.UTF_8));
        ReleaseSigner.signManifest(manifest, keyId, keys.privateKeyBase64);
        UpdateInfo signed = UpdateInfo.fromLatestJson(new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8));
        assertTrue(UpdateSignature.verify(signed, keyId, keys.publicKeyBase64).verified());

        Path pkg = directory.resolve("StudySpace-Update.zip");
        Files.write(pkg, "original".getBytes(StandardCharsets.UTF_8));
        String originalHash = UpdateVerifier.sha256(pkg);
        Files.write(pkg, "tampered".getBytes(StandardCharsets.UTF_8));
        IOException mismatch = assertThrows(IOException.class, () -> UpdateVerifier.verify(pkg, originalHash));
        assertTrue(mismatch.getMessage().contains("Hash mismatch"));
    }

    @Test
    void betaChannelSelectsPrereleaseWhileStableSkipsIt() throws IOException {
        String json = "["
                + "{\"tag_name\":\"v4.2.0-beta.1\",\"draft\":false,\"prerelease\":true,\"assets\":[]},"
                + "{\"tag_name\":\"v4.1.0\",\"draft\":false,\"prerelease\":false,\"assets\":[]}]";
        UpdateInfo beta = UpdateInfo.fromReleaseJson(json, true);
        assertNotNull(beta);
        assertEquals("4.2.0-beta.1", beta.version());
        assertEquals("Beta", beta.channel());
        UpdateInfo stable = UpdateInfo.fromReleaseJson(json, false);
        assertNotNull(stable);
        assertEquals("4.1.0", stable.version());
        assertEquals("Stable", stable.channel());
    }

    @Test
    void checkerPropagatesHttpAndNetworkErrors() {
        UpdateChecker notFound = new UpdateChecker(url -> {
            throw new IOException("No published releases were found for StudySpace.");
        });
        IOException error = assertThrows(IOException.class, () -> notFound.check(false));
        assertTrue(error.getMessage().contains("404") || error.getMessage().contains("published"));

        UpdateChecker rateLimited = new UpdateChecker(url -> {
            throw new IOException("GitHub API rate limit exceeded. Please try again later.");
        });
        IOException limited = assertThrows(IOException.class, () -> rateLimited.check(true));
        assertTrue(limited.getMessage().toLowerCase().contains("rate limit"));
    }

    @Test
    void invalidJsonIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> UpdateInfo.fromLatestJson("{not-json"));
        assertThrows(IllegalArgumentException.class, () -> UpdateInfo.fromReleaseJson("{\"tag_name\":", false));
    }

    @Test
    void archiveValidationRejectsAbsoluteAndUserDataPaths() {
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("/etc/passwd"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("C:\\Windows\\evil.dll"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("app/app.properties"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("backup/studyspace.db"));
        assertThrows(IOException.class, () -> UpdateVerifier.validateEntryName("   "));
    }

    @Test
    void invalidArchiveIsRejected(@TempDir Path directory) throws IOException {
        Path empty = directory.resolve("empty.zip");
        try (ZipOutputStream ignored = new ZipOutputStream(Files.newOutputStream(empty))) {
        }
        assertThrows(IOException.class, () -> UpdateVerifier.validateArchive(empty));

        Path traversal = directory.resolve("traversal.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(traversal))) {
            zip.putNextEntry(new ZipEntry("../escape.txt"));
            zip.write("bad".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        assertThrows(IOException.class, () -> UpdateVerifier.validateArchive(traversal));
    }

    @Test
    void ed25519SignatureIsVerifiedAndTamperingIsRejected(@TempDir Path directory) throws Exception {
        EdDSANamedCurveSpecHolder keys = new EdDSANamedCurveSpecHolder();
        String keyId = "test-release-key";
        Path manifest = directory.resolve("latest.json");
        Files.write(manifest, unsignedManifest("4.1.0", "Improvements").getBytes(StandardCharsets.UTF_8));

        ReleaseSigner.signManifest(manifest, keyId, keys.privateKeyBase64);
        String signedText = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
        UpdateInfo signed = UpdateInfo.fromLatestJson(signedText);
        assertTrue(signed.hasSignature());
        assertEquals(keyId, signed.signatureKeyId());
        assertTrue(UpdateSignature.verify(signed, keyId, keys.publicKeyBase64).verified());
        assertEquals(UpdateSignature.State.VERIFIED,
                UpdateSignature.verify(signed, keyId, keys.publicKeyBase64).state());

        UpdateInfo tampered = UpdateInfo.fromLatestJson(
                new String(signedText.replace("Improvements", "Tampered notes").getBytes(StandardCharsets.UTF_8),
                        StandardCharsets.UTF_8));
        assertFalse(UpdateSignature.verify(tampered, keyId, keys.publicKeyBase64).verified());

        UpdateSignature.Result unknownKey = UpdateSignature.verify(signed, "unknown-key", keys.publicKeyBase64);
        assertFalse(unknownKey.verified());
        assertTrue(unknownKey.message().contains("unknown key"));

        UpdateSignature.Result missingKey = UpdateSignature.verify(signed, "", "");
        assertEquals(UpdateSignature.State.NOT_CONFIGURED, missingKey.state());
        assertTrue(missingKey.message().contains("not configured"));

        UpdateSignature.Result missingSignature = UpdateSignature.verify(
                UpdateInfo.fromLatestJson(unsignedManifest("4.1.0", "Notes")), keyId, keys.publicKeyBase64);
        assertEquals(UpdateSignature.State.MISSING_SIGNATURE, missingSignature.state());
        assertTrue(missingSignature.message().toLowerCase().contains("missing a signature"));
    }

    private static String unsignedManifest(String version, String notes) {
        return "{"
                + "\"version\":\"" + version + "\",\"tag\":\"v" + version + "\","
                + "\"notes\":\"" + notes + "\",\"channel\":\"Stable\","
                + "\"publishedAt\":\"2026-12-01T12:00:00Z\","
                + "\"htmlUrl\":\"https://github.com/phungbatam/Study_Space/releases/tag/v" + version + "\","
                + "\"prerelease\":false,"
                + "\"assets\":[{\"name\":\"StudySpace-Update.zip\","
                + "\"url\":\"https://github.com/phungbatam/Study_Space/releases/download/v" + version
                + "/StudySpace-Update.zip\","
                + "\"size\":1024,\"sha256\":\"" + SHA_256 + "\"}]}";
    }

    private static final class EdDSANamedCurveSpecHolder {
        private final String privateKeyBase64;
        private final String publicKeyBase64;

        private EdDSANamedCurveSpecHolder() {
            byte[] seed = new byte[32];
            new SecureRandom().nextBytes(seed);
            EdDSAPrivateKey key = new EdDSAPrivateKey(new EdDSAPrivateKeySpec(seed,
                    EdDSANamedCurveTable.getByName("Ed25519")));
            this.privateKeyBase64 = Base64.getEncoder().encodeToString(seed);
            this.publicKeyBase64 = Base64.getEncoder().encodeToString(key.getAbyte());
        }
    }
}
