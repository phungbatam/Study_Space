package com.studyworkspace.service.update;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

import com.studyworkspace.utils.StreamUtils;

public final class UpdateChecker {
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 15000;

    public interface Fetcher {
        String fetch(String url) throws IOException;
    }

    private final Fetcher fetcher;

    public UpdateChecker() {
        this(UpdateChecker::fetchHttps);
    }

    public UpdateChecker(Fetcher fetcher) {
        if (fetcher == null) {
            throw new IllegalArgumentException("Fetcher is required");
        }
        this.fetcher = fetcher;
    }

    public UpdateInfo check(boolean beta) throws IOException {
        String endpoint = beta ? UpdateUrls.releasesUrl() : UpdateUrls.latestReleaseUrl();
        UpdateInfo release = UpdateInfo.fromReleaseJson(fetcher.fetch(endpoint), beta);
        if (release == null || release.version().trim().isEmpty()) {
            return null;
        }
        UpdateInfo.Asset manifest = release.asset("latest.json");
        if (manifest != null && UpdateUrls.isTrusted(manifest.url())) {
            try {
                UpdateInfo detailed = UpdateInfo.fromLatestJson(fetcher.fetch(manifest.url()));
                if (!detailed.version().trim().isEmpty()) {
                    return detailed;
                }
            } catch (IOException e) {
                throw e;
            } catch (RuntimeException ignored) {
            }
        }
        return release;
    }

    public static String fetchHttps(String url) throws IOException {
        UpdateUrls.requireTrusted(url);
        HttpURLConnection connection = (HttpURLConnection) java.net.URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setInstanceFollowRedirects(true);
        connection.setUseCaches(false);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        connection.setRequestProperty("User-Agent", "StudySpace-Updater/" + VersionInfo.version());
        try {
            int status = connection.getResponseCode();
            String remaining = connection.getHeaderField("X-RateLimit-Remaining");
            String reset = connection.getHeaderField("X-RateLimit-Reset");
            if (status == 404) {
                throw new IOException("No published releases were found for StudySpace.");
            }
            if (status == 401) {
                throw new IOException("GitHub rejected the update request (HTTP 401).");
            }
            if (status == 403 || status == 429) {
                if (remaining != null && "0".equals(remaining.trim())) {
                    throw new IOException("GitHub API rate limit exceeded" + resetHint(reset)
                            + ". Please try again later.");
                }
                throw new IOException("GitHub denied the update request (HTTP " + status + "). Please try again later.");
            }
            if (status >= 500) {
                throw new IOException("GitHub is temporarily unavailable (HTTP " + status + "). Please try again later.");
            }
            if (status < 200 || status >= 300) {
                throw new IOException("GitHub releases API returned HTTP " + status);
            }
            try (InputStream input = connection.getInputStream()) {
                return new String(StreamUtils.readAllBytes(input), StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String resetHint(String resetHeader) {
        if (resetHeader == null || !resetHeader.trim().matches("\\d+")) {
            return "";
        }
        try {
            long epochSeconds = Long.parseLong(resetHeader.trim());
            java.time.Instant reset = java.time.Instant.ofEpochSecond(epochSeconds);
            return " (resets at " + reset.atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) + ")";
        } catch (RuntimeException e) {
            return "";
        }
    }
}
