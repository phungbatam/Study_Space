package com.studyworkspace.service.update;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;
import java.util.Properties;

import net.i2p.crypto.eddsa.EdDSAEngine;
import net.i2p.crypto.eddsa.EdDSAPublicKey;
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveSpec;
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable;
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec;

/**
 * Verifies the Ed25519 signature that authenticates update metadata.
 *
 * <p>The public key is embedded in the application as a resource. The matching
 * private key must never be shipped with StudySpace. When no key is configured,
 * verification fails closed so unsigned releases cannot be installed.</p>
 */
public final class UpdateSignature {
    public static final String ALGORITHM = "Ed25519";
    private static final String CONFIG_RESOURCE = "/keys/update-signing.properties";
    private static final String CURVE = "Ed25519";

    public enum State {
        VERIFIED,
        UNVERIFIED,
        MISSING_SIGNATURE,
        NOT_CONFIGURED,
        UNSUPPORTED
    }

    public static final class Result {
        private final State state;
        private final String message;

        Result(State state, String message) {
            this.state = state;
            this.message = message == null ? "" : message;
        }

        public State state() { return state; }
        public String message() { return message; }
        public boolean verified() { return state == State.VERIFIED; }
    }

    private static final Config CONFIG = load();

    private UpdateSignature() {
    }

    private static final class Config {
        private final String keyId;
        private final String publicKey;

        private Config(String keyId, String publicKey) {
            this.keyId = keyId == null ? "" : keyId.trim();
            this.publicKey = publicKey == null ? "" : publicKey.trim();
        }

        private boolean configured() {
            return !keyId.isEmpty() && !publicKey.isEmpty();
        }
    }

    public static boolean configured() {
        return CONFIG.configured();
    }

    public static String configuredKeyId() {
        return CONFIG.keyId;
    }

    public static Result verify(UpdateInfo info) {
        return verify(info, CONFIG.keyId, CONFIG.publicKey);
    }

    public static Result verify(UpdateInfo info, String keyId, String publicKeyBase64) {
        if (info == null) {
            return new Result(State.UNVERIFIED, "No update metadata was provided.");
        }
        if (keyId == null || keyId.trim().isEmpty() || publicKeyBase64 == null
                || publicKeyBase64.trim().isEmpty()) {
            return new Result(State.NOT_CONFIGURED,
                    "Update signing key is not configured. This build cannot verify release signatures.");
        }
        if (!info.hasSignature()) {
            return new Result(State.MISSING_SIGNATURE,
                    "Release metadata is missing a signature. It cannot be installed.");
        }
        if (!ALGORITHM.equalsIgnoreCase(info.signatureAlgorithm())) {
            return new Result(State.UNSUPPORTED, "Unsupported update signature algorithm: "
                    + info.signatureAlgorithm() + ".");
        }
        if (!keyId.trim().equals(info.signatureKeyId())) {
            return new Result(State.UNVERIFIED, "Update signature was produced by an unknown key (expected "
                    + keyId.trim() + ", found " + info.signatureKeyId() + ").");
        }
        byte[] signature;
        byte[] publicKey;
        try {
            publicKey = Base64.getDecoder().decode(publicKeyBase64.trim());
        } catch (IllegalArgumentException e) {
            return new Result(State.NOT_CONFIGURED, "Embedded update public key is not valid Base64.");
        }
        if (publicKey.length != 32) {
            return new Result(State.NOT_CONFIGURED, "Embedded update public key has an invalid length.");
        }
        try {
            signature = Base64.getDecoder().decode(info.signature());
        } catch (IllegalArgumentException e) {
            return new Result(State.UNVERIFIED, "Update signature is not valid Base64.");
        }
        if (signature.length != 64) {
            return new Result(State.UNVERIFIED, "Update signature has an invalid length.");
        }
        try {
            EdDSANamedCurveSpec spec = EdDSANamedCurveTable.getByName(CURVE);
            PublicKey key = new EdDSAPublicKey(new EdDSAPublicKeySpec(publicKey, spec));
            Signature verifier = new EdDSAEngine(MessageDigest.getInstance(spec.getHashAlgorithm()));
            verifier.initVerify(key);
            verifier.update(info.signedPayload().getBytes(StandardCharsets.UTF_8));
            if (verifier.verify(signature)) {
                return new Result(State.VERIFIED, "Release signature verified (Ed25519, key " + keyId + ").");
            }
            return new Result(State.UNVERIFIED, "Release signature is invalid. The update was rejected.");
        } catch (Exception e) {
            return new Result(State.UNSUPPORTED, "Unable to verify the release signature: " + e.getMessage());
        }
    }

    public static String statusLabel(Result result) {
        if (result == null) {
            return "Unknown";
        }
        switch (result.state()) {
            case VERIFIED:
                return "Verified";
            case MISSING_SIGNATURE:
                return "Missing signature";
            case NOT_CONFIGURED:
                return "Signing key not configured";
            case UNSUPPORTED:
                return "Unsupported";
            default:
                return "Invalid signature";
        }
    }

    private static Config load() {
        Properties properties = new Properties();
        try (InputStream input = UpdateSignature.class.getResourceAsStream(CONFIG_RESOURCE)) {
            if (input != null) {
                properties.load(input);
            }
        } catch (Exception e) {
            System.err.println("Cannot read update signing configuration: " + e.getMessage());
        }
        String keyId = firstNonBlank(
                System.getProperty("studyspace.update.publicKeyId"),
                System.getenv("STUDYSPACE_UPDATE_PUBLIC_KEY_ID"),
                properties.getProperty("keyId"));
        String publicKey = firstNonBlank(
                System.getProperty("studyspace.update.publicKey"),
                System.getenv("STUDYSPACE_UPDATE_PUBLIC_KEY"),
                properties.getProperty("publicKey"));
        String keyFile = firstNonBlank(
                System.getProperty("studyspace.update.publicKeyFile"),
                System.getenv("STUDYSPACE_UPDATE_PUBLIC_KEY_FILE"));
        if ((!hasText(keyId) || !hasText(publicKey)) && hasText(keyFile)) {
            Config fileConfig = loadFromFile(keyFile);
            if (!hasText(keyId)) {
                keyId = fileConfig.keyId;
            }
            if (!hasText(publicKey)) {
                publicKey = fileConfig.publicKey;
            }
        }
        return new Config(keyId, publicKey);
    }

    private static Config loadFromFile(String path) {
        try (InputStream input = java.nio.file.Files.newInputStream(java.nio.file.Paths.get(path))) {
            Properties properties = new Properties();
            properties.load(input);
            return new Config(properties.getProperty("keyId"), properties.getProperty("publicKey"));
        } catch (Exception e) {
            System.err.println("Cannot read update signing key file: " + e.getMessage());
            return new Config("", "");
        }
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
