package com.studyworkspace.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class SecurityService {
    private static final String ENABLED = "security.enabled";
    private static final String SALT = "security.pin.salt";
    private static final String HASH = "security.pin.hash";
    private static final String ITERATIONS = "security.pin.iterations";

    private static final int DEFAULT_ITERATIONS = 120000;
    private static final int MIN_ITERATIONS = 20000;
    private static final int MAX_ITERATIONS = 600000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    private final SettingsService settings;

    public SecurityService(SettingsService settings) {
        this.settings = settings;
    }

    public boolean isEnabled() {
        return Boolean.parseBoolean(settings.get(ENABLED, "false")) && isConfigured();
    }

    public boolean isConfigured() {
        return !isBlank(settings.get(HASH, "")) && !isBlank(settings.get(SALT, ""));
    }

    public int iterations() {
        try {
            int value = Integer.parseInt(settings.get(ITERATIONS, String.valueOf(DEFAULT_ITERATIONS)).trim());
            return Math.max(MIN_ITERATIONS, Math.min(MAX_ITERATIONS, value));
        } catch (RuntimeException e) {
            return DEFAULT_ITERATIONS;
        }
    }

    public void enable(String pin) {
        if (isEnabled()) {
            throw new ValidationException("PIN lock is already enabled.");
        }
        enroll(pin);
    }

    public void changePin(String currentPin, String newPin) {
        requireEnabled();
        if (!verify(currentPin)) {
            throw new ValidationException("Incorrect PIN.");
        }
        enroll(newPin);
    }

    public void disable(String pin) {
        requireEnabled();
        if (!verify(pin)) {
            throw new ValidationException("Incorrect PIN.");
        }
        settings.set(ENABLED, "false");
        settings.set(HASH, "");
        settings.set(SALT, "");
        settings.set(ITERATIONS, "");
    }

    public boolean verify(String pin) {
        if (!isEnabled()) {
            return true;
        }
        String storedHash = settings.get(HASH, "");
        String storedSalt = settings.get(SALT, "");
        if (isBlank(storedHash) || isBlank(storedSalt)) {
            return false;
        }
        try {
            byte[] salt = Base64.getDecoder().decode(storedSalt);
            byte[] expected = Base64.getDecoder().decode(storedHash);
            byte[] actual = derive(pin == null ? "" : pin.trim(), salt, iterations());
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String hashPin(String pin, byte[] salt, int iterations) {
        return Base64.getEncoder().encodeToString(derive(pin, salt, iterations));
    }

    public static byte[] newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        return salt;
    }

    private void enroll(String pin) {
        String value = validatePin(pin);
        byte[] salt = newSalt();
        settings.set(ITERATIONS, String.valueOf(DEFAULT_ITERATIONS));
        settings.set(SALT, Base64.getEncoder().encodeToString(salt));
        settings.set(HASH, hashPin(value, salt, DEFAULT_ITERATIONS));
        settings.set(ENABLED, "true");
    }

    private void requireEnabled() {
        if (!isEnabled()) {
            throw new ValidationException("PIN lock is not enabled.");
        }
    }

    private static String validatePin(String pin) {
        String value = pin == null ? "" : pin.trim();
        if (!value.matches("[0-9]{4,16}")) {
            throw new ValidationException("PIN must be 4 to 16 digits.");
        }
        return value;
    }

    private static byte[] derive(String pin, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot derive PIN: " + e.getMessage(), e);
        } finally {
            spec.clearPassword();
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
