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
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("User-Agent", "StudySpace-Updater/" + VersionInfo.version());
        try {
            int status = connection.getResponseCode();
            String remaining = connection.getHeaderField("X-RateLimit-Remaining");
            if ((status == 403 || status == 429) && (remaining == null || "0".equals(remaining.trim()))) {
                throw new IOException("GitHub API rate limit exceeded. Please try again later.");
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
}
