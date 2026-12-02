package com.studyworkspace.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.util.Base64;
import java.util.regex.Pattern;

import com.studyworkspace.service.update.Json;
import com.studyworkspace.service.update.UpdateInfo;
import com.studyworkspace.service.update.UpdateSignature;

import net.i2p.crypto.eddsa.EdDSAEngine;
import net.i2p.crypto.eddsa.EdDSAPrivateKey;
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveSpec;
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable;
import net.i2p.crypto.eddsa.spec.EdDSAPrivateKeySpec;

/**
 * Maintainer tooling for StudySpace release signatures.
 *
 * <p>This class is compiled into the application jar for maintainers, but it
 * contains no private keys. The release private key is supplied at signing time
 * through an environment variable or a file outside the repository.</p>
 *
 * <pre>
 *   keygen &lt;keyId&gt; &lt;publicKeyOut&gt; &lt;privateKeyOut&gt;
 *   sign   &lt;manifest.json&gt; &lt;keyId&gt; [privateKeyFile]
 *   verify &lt;manifest.json&gt; &lt;keyId&gt; &lt;publicKeyFile&gt;
 * </pre>
 */
public final class ReleaseSigner {
    private static final String CURVE = "Ed25519";
    private static final String ENV_PRIMARY = "STUDYSPACE_UPDATE_SIGNING_KEY";
    private static final String ENV_FALLBACK = "APP_SIGNING_KEY";
    private static final Pattern SIGNATURE_FIELD = Pattern.compile("\"signature\"\\s*:");

    private ReleaseSigner() {
    }

    public static void main(String[] args) {
        try {
            if (args.length == 0) {
                usage();
                System.exit(2);
                return;
            }
            String command = args[0];
            if ("keygen".equalsIgnoreCase(command)) {
                keygen(args);
            } else if ("sign".equalsIgnoreCase(command)) {
                sign(args);
            } else if ("verify".equalsIgnoreCase(command)) {
                verify(args);
            } else {
                usage();
                System.exit(2);
            }
        } catch (Exception e) {
            System.err.println("ReleaseSigner: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
            System.exit(1);
        }
    }

    private static void keygen(String[] args) throws IOException {
        if (args.length < 4) {
            throw new IllegalArgumentException("keygen requires <keyId> <publicKeyOut> <privateKeyOut>");
        }
        String keyId = args[1].trim();
        if (keyId.isEmpty()) {
            throw new IllegalArgumentException("A non-empty key id is required");
        }
        Path publicOut = Paths.get(args[2]);
        Path privateOut = Paths.get(args[3]);
        EdDSANamedCurveSpec spec = EdDSANamedCurveTable.getByName(CURVE);
        byte[] seed = new byte[32];
        new SecureRandom().nextBytes(seed);
        EdDSAPrivateKey privateKey = new EdDSAPrivateKey(new EdDSAPrivateKeySpec(seed, spec));
        String publicBase64 = Base64.getEncoder().encodeToString(privateKey.getAbyte());
        String privateBase64 = Base64.getEncoder().encodeToString(seed);
        writeFile(publicOut, publicBase64 + System.lineSeparator());
        writeFile(privateOut, privateBase64 + System.lineSeparator());
        System.out.println("keyId=" + keyId);
        System.out.println("publicKey=" + publicBase64);
        System.out.println("Public key written to: " + publicOut.toAbsolutePath());
        System.out.println("Private key written to: " + privateOut.toAbsolutePath());
        System.out.println("Keep the private key secret and store it as the GitHub secret UPDATE_SIGNING_KEY.");
    }

    private static void sign(String[] args) throws Exception {
        if (args.length < 3) {
            throw new IllegalArgumentException("sign requires <manifest.json> <keyId> [privateKeyFile]");
        }
        Path manifest = Paths.get(args[1]);
        String keyId = args[2].trim();
        String privateBase64 = args.length >= 4 ? readKeyFile(Paths.get(args[3])) : readEnvKey();
        signManifest(manifest, keyId, privateBase64);
        System.out.println("Signed " + manifest.toAbsolutePath() + " with key " + keyId);
    }

    public static void signManifest(Path manifest, String keyId, String privateBase64) throws Exception {
        if (keyId == null || keyId.trim().isEmpty()) {
            throw new IllegalArgumentException("A non-empty key id is required");
        }
        keyId = keyId.trim();
        byte[] seed = decode(privateBase64, "private key");
        if (seed.length != 32) {
            throw new IllegalArgumentException("Private key must be a Base64-encoded 32-byte Ed25519 seed");
        }
        String text = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
        if (SIGNATURE_FIELD.matcher(text).find()) {
            throw new IOException("Manifest already contains a signature; refusing to overwrite it");
        }
        UpdateInfo info = UpdateInfo.fromLatestJson(text);
        EdDSANamedCurveSpec spec = EdDSANamedCurveTable.getByName(CURVE);
        EdDSAPrivateKey privateKey = new EdDSAPrivateKey(new EdDSAPrivateKeySpec(seed, spec));
        Signature signer = new EdDSAEngine(MessageDigest.getInstance(spec.getHashAlgorithm()));
        signer.initSign(privateKey);
        signer.update(info.signedPayload().getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getEncoder().encodeToString(signer.sign());
        String updated = injectSignature(text, keyId, signature);
        Files.write(manifest, updated.getBytes(StandardCharsets.UTF_8));
    }

    private static void verify(String[] args) throws IOException {
        if (args.length < 4) {
            throw new IllegalArgumentException("verify requires <manifest.json> <keyId> <publicKeyFile>");
        }
        Path manifest = Paths.get(args[1]);
        String keyId = args[2].trim();
        String publicBase64 = readKeyFile(Paths.get(args[3]));
        UpdateInfo info = UpdateInfo.fromLatestJson(new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8));
        UpdateSignature.Result result = UpdateSignature.verify(info, keyId, publicBase64);
        System.out.println(result.message());
        if (!result.verified()) {
            System.exit(1);
        }
    }

    private static String injectSignature(String text, String keyId, String signature) throws IOException {
        int close = text.lastIndexOf('}');
        if (close < 0) {
            throw new IOException("Manifest is not a JSON object");
        }
        String field = ",\"signature\":{\"algorithm\":\"Ed25519\",\"keyId\":" + Json.quote(keyId)
                + ",\"value\":" + Json.quote(signature) + "}";
        return text.substring(0, close) + field + text.substring(close);
    }

    private static String readEnvKey() {
        String value = System.getenv(ENV_PRIMARY);
        if (value == null || value.trim().isEmpty()) {
            value = System.getenv(ENV_FALLBACK);
        }
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("No signing key supplied. Set " + ENV_PRIMARY
                    + " or pass a private key file.");
        }
        return value.trim();
    }

    private static String readKeyFile(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IOException("Key file not found: " + file);
        }
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).trim();
    }

    private static byte[] decode(String value, String label) {
        try {
            return Base64.getDecoder().decode(value.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(label + " is not valid Base64");
        }
    }

    private static void writeFile(Path file, String content) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    private static void usage() {
        System.err.println("Usage:");
        System.err.println("  keygen <keyId> <publicKeyOut> <privateKeyOut>");
        System.err.println("  sign   <manifest.json> <keyId> [privateKeyFile]");
        System.err.println("  verify <manifest.json> <keyId> <publicKeyFile>");
        System.err.println("Signing reads " + ENV_PRIMARY + " (" + ENV_FALLBACK
                + ") when no private key file is given.");
    }
}
