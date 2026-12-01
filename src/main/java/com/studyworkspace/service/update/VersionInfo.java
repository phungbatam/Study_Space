package com.studyworkspace.service.update;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import com.studyworkspace.utils.StreamUtils;

public final class VersionInfo {
    public static final class Version implements Comparable<Version> {
        private final int major;
        private final int minor;
        private final int patch;
        private final String prerelease;

        public Version(int major, int minor, int patch, String prerelease) {
            this.major = major;
            this.minor = minor;
            this.patch = patch;
            this.prerelease = prerelease == null || prerelease.trim().isEmpty() ? "" : prerelease.trim();
        }

        public int major() { return major; }
        public int minor() { return minor; }
        public int patch() { return patch; }
        public boolean prerelease() { return !prerelease.isEmpty(); }
        public String prereleaseName() { return prerelease; }

        @Override
        public int compareTo(Version other) {
            if (other == null) {
                return 1;
            }
            int result = Integer.compare(major, other.major);
            if (result != 0) {
                return result;
            }
            result = Integer.compare(minor, other.minor);
            if (result != 0) {
                return result;
            }
            result = Integer.compare(patch, other.patch);
            if (result != 0) {
                return result;
            }
            if (prerelease.isEmpty() && other.prerelease.isEmpty()) {
                return 0;
            }
            if (prerelease.isEmpty()) {
                return 1;
            }
            if (other.prerelease.isEmpty()) {
                return -1;
            }
            return prerelease.compareToIgnoreCase(other.prerelease);
        }

        @Override
        public boolean equals(Object value) {
            return value instanceof Version && compareTo((Version) value) == 0;
        }

        @Override
        public int hashCode() {
            return (major * 31 + minor) * 31 + patch + prerelease.hashCode();
        }

        @Override
        public String toString() {
            String base = major + "." + minor + "." + patch;
            return prerelease.isEmpty() ? base : base + "-" + prerelease;
        }
    }

    private static final Properties PROPERTIES = load();

    private VersionInfo() {
    }

    public static String version() {
        String raw = property("version", "0.0.0");
        int plus = raw.indexOf('+');
        return (plus > 0 ? raw.substring(0, plus) : raw).trim();
    }

    public static String buildMetadata() {
        return buildDate() + "." + buildNumber();
    }

    public static String fullVersion() {
        return version() + "+" + buildMetadata();
    }

    public static String buildDate() {
        String raw = property("build.date", "").trim();
        String digits = raw.replaceAll("[^0-9]", "");
        return digits.length() >= 8 ? digits.substring(0, 8) : "00000000";
    }

    public static String buildNumber() {
        String raw = property("build.number", "0").trim();
        if (raw.matches("\\d+")) {
            try {
                long value = Long.parseLong(raw);
                return String.format(java.util.Locale.ROOT, "%03d", value);
            } catch (NumberFormatException ignored) {
            }
        }
        return raw.isEmpty() ? "000" : raw;
    }

    public static String channel() {
        String raw = property("build.channel", "stable").trim();
        return raw.equalsIgnoreCase("beta") ? "Beta" : "Stable";
    }

    public static boolean betaChannel() {
        return "Beta".equals(channel());
    }

    public static String gitCommit() {
        String raw = property("git.commit", "unknown").trim();
        return raw.isEmpty() ? "unknown" : raw;
    }

    public static String installType() {
        String configured = property("install.type", "").trim();
        if (!configured.isEmpty() && !"portable".equalsIgnoreCase(configured)) {
            return configured;
        }
        return installed() ? "Windows installer (per-user)" : "Portable / development";
    }

    public static boolean installed() {
        if (System.getProperty("jpackage.app-path") != null) {
            return true;
        }
        try {
            String path = VersionInfo.class.getProtectionDomain().getCodeSource().getLocation().getPath();
            return path.replace('\\', '/').contains("/app/");
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static Version parse(String value) {
        if (value == null) {
            return new Version(0, 0, 0, "");
        }
        String stable = value.trim();
        int plus = stable.indexOf('+');
        if (plus >= 0) {
            stable = stable.substring(0, plus);
        }
        String prerelease = "";
        int dash = stable.indexOf('-');
        if (dash > 0) {
            prerelease = stable.substring(dash + 1);
            stable = stable.substring(0, dash);
        }
        String[] parts = stable.split("\\.");
        int[] numbers = new int[] { 0, 0, 0 };
        for (int i = 0; i < parts.length && i < numbers.length; i++) {
            try {
                numbers[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return new Version(numbers[0], numbers[1], numbers[2], prerelease);
    }

    public static int compare(String left, String right) {
        return parse(left).compareTo(parse(right));
    }

    public static boolean isNewer(String candidate, String current) {
        return compare(candidate, current) > 0;
    }

    public static String display() {
        return display(version());
    }

    public static String display(String value) {
        String raw = value == null ? "0.0.0" : value.trim();
        int plus = raw.indexOf('+');
        if (plus > 0) {
            raw = raw.substring(0, plus);
        }
        return "V" + raw;
    }

    public static String buildLine() {
        return "Build: " + buildMetadata();
    }

    private static String property(String key, String fallback) {
        String value = PROPERTIES.getProperty(key);
        return value == null || value.trim().isEmpty() || value.startsWith("${") ? fallback : value;
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream input = VersionInfo.class.getResourceAsStream("/version.properties")) {
            if (input != null) {
                properties.load(input);
            }
        } catch (IOException e) {
            System.err.println("Cannot read build metadata: " + e.getMessage());
        }
        return properties;
    }
}
