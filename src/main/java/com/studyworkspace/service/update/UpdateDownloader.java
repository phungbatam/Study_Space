package com.studyworkspace.service.update;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class UpdateDownloader {
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final long MAX_DOWNLOAD = 700L * 1024L * 1024L;
    private static final int BUFFER_SIZE = 16384;

    public interface Progress {
        void update(long downloaded, long total);
    }

    interface Source {
        long length() throws IOException;
        InputStream open() throws IOException;
        void close();
    }

    interface Opener {
        Source open(String url) throws IOException;
    }

    private final Opener opener;
    private volatile boolean cancelled;

    public UpdateDownloader() {
        this(UpdateDownloader::openHttps);
    }

    UpdateDownloader(Opener opener) {
        if (opener == null) {
            throw new IllegalArgumentException("Opener is required");
        }
        this.opener = opener;
    }

    public void cancel() {
        cancelled = true;
    }

    public Path download(UpdateInfo.Asset asset, Path targetDir, Progress progress) throws IOException {
        if (asset == null) {
            throw new IOException("Download failure: the release does not contain an update package");
        }
        UpdateUrls.requireTrusted(asset.url());
        if (!asset.verified()) {
            throw new IOException("Hash mismatch: release metadata does not contain a valid SHA-256 checksum");
        }
        if (asset.size() <= 0 || asset.size() > MAX_DOWNLOAD) {
            throw new IOException("Download failure: update package has an invalid declared size");
        }
        cancelled = false;
        Files.createDirectories(targetDir);
        String fileName = asset.name().replaceAll("[^A-Za-z0-9._-]", "_");
        Path finalPath = targetDir.resolve(fileName);
        Path partial = targetDir.resolve(fileName + ".part");
        Source source = opener.open(asset.url());
        try {
            long remoteLength = source.length();
            if (remoteLength > 0 && Math.abs(remoteLength - asset.size()) > Math.max(1024L, asset.size() / 20L)) {
                throw new IOException("Download failure: update size does not match release metadata");
            }
            long total = remoteLength > 0 ? remoteLength : asset.size();
            long downloaded = 0;
            try (InputStream input = source.open();
                 OutputStream output = Files.newOutputStream(partial)) {
                byte[] buffer = new byte[BUFFER_SIZE];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (cancelled) {
                        throw new IOException("Update download was cancelled");
                    }
                    downloaded += read;
                    if (downloaded > MAX_DOWNLOAD) {
                        throw new IOException("Download failure: update download exceeded the allowed size");
                    }
                    output.write(buffer, 0, read);
                    report(progress, downloaded, total);
                }
            }
            if (downloaded != asset.size()) {
                throw new IOException("Download failure: update download is incomplete");
            }
            Files.move(partial, finalPath, StandardCopyOption.REPLACE_EXISTING);
            report(progress, downloaded, downloaded);
            return finalPath;
        } catch (IOException e) {
            try {
                Files.deleteIfExists(partial);
            } catch (IOException ignored) {
            }
            throw downloadFailure(e);
        } finally {
            source.close();
        }
    }

    static Source openHttps(String url) throws IOException {
        UpdateUrls.requireTrusted(url);
        final HttpURLConnection connection = (HttpURLConnection) java.net.URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setInstanceFollowRedirects(true);
        connection.setUseCaches(false);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", "StudySpace-Updater/" + VersionInfo.version());
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("Download failure: update download returned HTTP " + status);
            }
        } catch (IOException e) {
            connection.disconnect();
            throw downloadFailure(e);
        }
        return new Source() {
            @Override
            public long length() {
                return connection.getContentLengthLong();
            }

            @Override
            public InputStream open() throws IOException {
                return connection.getInputStream();
            }

            @Override
            public void close() {
                connection.disconnect();
            }
        };
    }

    private static void report(Progress progress, long downloaded, long total) {
        if (progress != null) {
            progress.update(downloaded, total);
        }
    }

    private static IOException downloadFailure(IOException e) {
        String message = e.getMessage();
        if (message == null || message.trim().isEmpty()) {
            return new IOException("Download failure: unable to download the update package", e);
        }
        if (message.startsWith("Download failure:") || message.startsWith("Hash mismatch:")
                || "Update download was cancelled".equals(message)
                || message.contains("Untrusted or non-HTTPS update URL")) {
            return e;
        }
        return new IOException("Download failure: " + message, e);
    }
}
