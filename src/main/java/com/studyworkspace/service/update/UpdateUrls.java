package com.studyworkspace.service.update;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;

public final class UpdateUrls {
    public static final String OWNER = "phungbatam";
    public static final String REPOSITORY = "Study_Space";
    public static final String API_BASE = "https://api.github.com/repos/" + OWNER + "/" + REPOSITORY;
    private static final String[] TRUSTED_HOSTS = new String[] {
            "api.github.com", "github.com", "objects.githubusercontent.com",
            "github-releases.githubusercontent.com", "raw.githubusercontent.com"
    };

    private UpdateUrls() {
    }

    public static String latestReleaseUrl() {
        return API_BASE + "/releases/latest";
    }

    public static String releasesUrl() {
        return API_BASE + "/releases?per_page=10";
    }

    public static String downloadUrl(String tag, String asset) {
        return "https://github.com/" + OWNER + "/" + REPOSITORY + "/releases/download/" + tag + "/" + asset;
    }

    public static boolean isTrusted(String value) {
        if (value == null || value.trim().isEmpty()) {
            return false;
        }
        try {
            URI uri = URI.create(value.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                return false;
            }
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            for (String trusted : TRUSTED_HOSTS) {
                if (host.equals(trusted)) {
                    return true;
                }
            }
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static String requireTrusted(String value) throws IOException {
        if (!isTrusted(value)) {
            throw new IOException("Untrusted or non-HTTPS update URL");
        }
        return value.trim();
    }
}
