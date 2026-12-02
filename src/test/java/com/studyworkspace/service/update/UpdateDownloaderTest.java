package com.studyworkspace.service.update;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdateDownloaderTest {
    private static final String URL =
            "https://github.com/phungbatam/Study_Space/releases/download/v4.1.0/StudySpace-Update.zip";
    private static final String SHA_256 =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    void successfulDownloadWritesVerifiedFile(@TempDir Path directory) throws IOException {
        byte[] payload = "studyspace-update".getBytes(StandardCharsets.UTF_8);
        UpdateDownloader downloader = new UpdateDownloader(url -> source(payload, payload.length));
        Path file = downloader.download(asset(payload.length), directory, null);
        assertTrue(Files.isRegularFile(file));
        assertArrayEquals(payload, Files.readAllBytes(file));
        assertFalse(Files.exists(directory.resolve(file.getFileName() + ".part")));
    }

    @Test
    void interruptedDownloadDeletesPartialFile(@TempDir Path directory) {
        UpdateDownloader downloader = new UpdateDownloader(url -> new UpdateDownloader.Source() {
            @Override
            public long length() {
                return 16;
            }

            @Override
            public InputStream open() {
                return new InputStream() {
                    private int remaining = 8;

                    @Override
                    public int read() throws IOException {
                        if (remaining <= 0) {
                            throw new IOException("Connection reset");
                        }
                        remaining--;
                        return 'x';
                    }
                };
            }

            @Override
            public void close() {
            }
        });
        assertThrows(IOException.class, () -> downloader.download(asset(16), directory, null));
        assertNoDownloadArtifacts(directory);
    }

    @Test
    void incompleteDownloadIsRejected(@TempDir Path directory) {
        byte[] payload = "short".getBytes(StandardCharsets.UTF_8);
        UpdateDownloader downloader = new UpdateDownloader(url -> source(payload, 16));
        IOException error = assertThrows(IOException.class,
                () -> downloader.download(asset(16), directory, null));
        assertTrue(error.getMessage().toLowerCase().contains("incomplete"));
        assertNoDownloadArtifacts(directory);
    }

    @Test
    void cancellationStopsDownloadAndCleansUp(@TempDir Path directory) {
        byte[] payload = "0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        AtomicBoolean cancelRequested = new AtomicBoolean();
        UpdateDownloader[] holder = new UpdateDownloader[1];
        UpdateDownloader downloader = new UpdateDownloader(url -> new UpdateDownloader.Source() {
            @Override
            public long length() {
                return payload.length;
            }

            @Override
            public InputStream open() {
                return new ByteArrayInputStream(payload) {
                    @Override
                    public synchronized int read(byte[] buffer, int offset, int length) {
                        int read = super.read(buffer, offset, Math.min(length, 2));
                        if (!cancelRequested.get()) {
                            cancelRequested.set(true);
                            holder[0].cancel();
                        }
                        return read;
                    }
                };
            }

            @Override
            public void close() {
            }
        });
        holder[0] = downloader;
        IOException error = assertThrows(IOException.class,
                () -> downloader.download(asset(payload.length), directory, null));
        assertTrue(error.getMessage().toLowerCase().contains("cancel"));
        assertNoDownloadArtifacts(directory);
    }

    @Test
    void invalidDeclaredSizeAndUntrustedUrlAreRejected(@TempDir Path directory) {
        UpdateDownloader downloader = new UpdateDownloader(url -> source(new byte[0], 0));
        assertThrows(IOException.class, () -> downloader.download(asset(0), directory, null));
        assertThrows(IOException.class, () -> downloader.download(
                new UpdateInfo.Asset("StudySpace-Update.zip",
                        "https://evil.example/StudySpace-Update.zip", 16, SHA_256), directory, null));
    }

    @Test
    void progressReportsBytes(@TempDir Path directory) throws IOException {
        byte[] payload = "0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        long[] downloaded = new long[] { -1L };
        long[] total = new long[] { -1L };
        UpdateDownloader downloader = new UpdateDownloader(url -> source(payload, payload.length));
        downloader.download(asset(payload.length), directory, (done, all) -> {
            downloaded[0] = done;
            total[0] = all;
        });
        assertEquals(payload.length, downloaded[0]);
        assertEquals(payload.length, total[0]);
    }

    private static UpdateInfo.Asset asset(long size) {
        return new UpdateInfo.Asset("StudySpace-Update.zip", URL, size, SHA_256);
    }

    private static UpdateDownloader.Source source(final byte[] payload, final long length) {
        return new UpdateDownloader.Source() {
            @Override
            public long length() {
                return length;
            }

            @Override
            public InputStream open() {
                return new ByteArrayInputStream(payload);
            }

            @Override
            public void close() {
            }
        };
    }

    private static void assertNoDownloadArtifacts(Path directory) {
        assertFalse(Files.exists(directory.resolve("StudySpace-Update.zip")));
        assertFalse(Files.exists(directory.resolve("StudySpace-Update.zip.part")));
    }
}
