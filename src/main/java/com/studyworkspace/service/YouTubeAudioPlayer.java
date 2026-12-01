package com.studyworkspace.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

import com.studyworkspace.service.YouTubeSearchService.Video;
import com.studyworkspace.utils.StreamUtils;

public final class YouTubeAudioPlayer {
    private static final int SAMPLE_RATE = 44100;
    private static final int CHANNELS = 2;
    private static final int AUDIO_BUFFER = 16384;
    private static final int VIDEO_WIDTH = 480;
    private static final int VIDEO_HEIGHT = 270;
    private static final int VIDEO_FPS = 20;
    private static final int FRAME_BYTES = VIDEO_WIDTH * VIDEO_HEIGHT * 3;
    private static final long FRAME_INTERVAL_MS = 1000L / VIDEO_FPS;
    private static final String VIDEO_FILTER = "scale=" + VIDEO_WIDTH + ":" + VIDEO_HEIGHT + ",fps=" + VIDEO_FPS;
    private static final long STREAM_CACHE_MS = 30L * 60L * 1000L;
    private static final Object LOCK = new Object();
    private static final Map<String, CachedStreams> STREAM_CACHE = new ConcurrentHashMap<String, CachedStreams>();

    private static final class CachedStreams {
        private final List<String> urls;
        private final long expiresAt;

        private CachedStreams(List<String> urls, long expiresAt) {
            this.urls = new ArrayList<String>(urls);
            this.expiresAt = expiresAt;
        }
    }

    private static Process process;
    private static SourceDataLine line;
    private static volatile boolean playing;
    private static volatile int volume = 70;
    private static volatile String currentTitle = "";
    private static volatile String currentChannel = "";
    private static volatile String lastError = "";
    private static Runnable listener;
    private static Consumer<BufferedImage> frameListener;

    private YouTubeAudioPlayer() {
    }

    public static void setListener(Runnable value) {
        synchronized (LOCK) {
            listener = value;
        }
    }

    public static void setFrameListener(Consumer<BufferedImage> value) {
        synchronized (LOCK) {
            frameListener = value;
        }
    }

    public static boolean isPlaying() {
        return playing;
    }

    public static String currentTitle() {
        return currentTitle;
    }

    public static String currentChannel() {
        return currentChannel;
    }

    public static String lastError() {
        return lastError;
    }

    public static void play(Video video) throws IOException {
        if (video == null) {
            throw new IOException("No YouTube result is selected");
        }
        stop();
        List<String> streams = resolveStreams(video.url());
        if (Thread.currentThread().isInterrupted()) {
            throw new IOException("Playback was cancelled");
        }
        if (streams.isEmpty()) {
            throw new IOException("No playable YouTube stream was found");
        }
        String ffmpeg = findExecutable("studyspace.ffmpeg", "ffmpeg.exe", "ffmpeg");
        if (ffmpeg == null) {
            throw new IOException("ffmpeg was not found");
        }
        int audioInput = Math.min(1, streams.size() - 1);
        List<String> command = new ArrayList<String>();
        command.add(ffmpeg);
        command.add("-hide_banner");
        command.add("-loglevel");
        command.add("quiet");
        command.add("-nostdin");
        for (String stream : streams) {
            command.add("-i");
            command.add(stream);
        }
        command.add("-map");
        command.add("0:v:0");
        command.add("-an");
        command.add("-vf");
        command.add(VIDEO_FILTER);
        command.add("-f");
        command.add("rawvideo");
        command.add("-pix_fmt");
        command.add("bgr24");
        command.add("pipe:2");
        command.add("-map");
        command.add(audioInput + ":a:0");
        command.add("-vn");
        command.add("-ac");
        command.add(String.valueOf(CHANNELS));
        command.add("-ar");
        command.add(String.valueOf(SAMPLE_RATE));
        command.add("-f");
        command.add("s16le");
        command.add("pipe:1");
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(false);
        final Process started = builder.start();
        final SourceDataLine audioLine;
        try {
            audioLine = openLine();
        } catch (LineUnavailableException e) {
            started.destroy();
            throw new IOException("Audio output is unavailable", e);
        }
        synchronized (LOCK) {
            process = started;
            line = audioLine;
            playing = true;
            currentTitle = video.title();
            currentChannel = video.channel();
            lastError = "";
        }
        applyVolume(audioLine, volume);
        Thread audioThread = new Thread(() -> pumpAudio(started, audioLine), "StudySpace-YouTube-Audio");
        Thread videoThread = new Thread(() -> pumpVideo(started), "StudySpace-YouTube-Video");
        audioThread.setDaemon(true);
        videoThread.setDaemon(true);
        audioThread.start();
        videoThread.start();
        notifyListener();
    }

    public static void stop() {
        Process oldProcess;
        SourceDataLine oldLine;
        synchronized (LOCK) {
            playing = false;
            oldProcess = process;
            oldLine = line;
            process = null;
            line = null;
            currentTitle = "";
            currentChannel = "";
            lastError = "";
        }
        if (oldLine != null) {
            try {
                oldLine.stop();
            } catch (Exception ignored) {
            }
            try {
                oldLine.close();
            } catch (Exception ignored) {
            }
        }
        if (oldProcess != null) {
            oldProcess.destroy();
        }
        notifyFrame(null);
        notifyListener();
    }

    public static void setVolume(int value) {
        int safe = Math.max(0, Math.min(100, value));
        volume = safe;
        SourceDataLine current;
        synchronized (LOCK) {
            current = line;
        }
        if (current != null) {
            applyVolume(current, safe);
        }
    }

    private static SourceDataLine openLine() throws LineUnavailableException {
        AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                SAMPLE_RATE, 16, CHANNELS, CHANNELS * 2, SAMPLE_RATE, false);
        SourceDataLine result = AudioSystem.getSourceDataLine(format);
        result.open(format, AUDIO_BUFFER * 4);
        result.start();
        return result;
    }

    private static void applyVolume(SourceDataLine audioLine, int value) {
        try {
            FloatControl control = (FloatControl) audioLine.getControl(FloatControl.Type.MASTER_GAIN);
            float gain = value <= 0 ? control.getMinimum()
                    : (float) (20.0 * Math.log10(value / 100.0));
            gain = Math.max(control.getMinimum(), Math.min(control.getMaximum(), gain));
            control.setValue(gain);
        } catch (Exception ignored) {
        }
    }

    private static void pumpAudio(Process activeProcess, SourceDataLine activeLine) {
        String error = "";
        try (InputStream input = activeProcess.getInputStream()) {
            byte[] buffer = new byte[AUDIO_BUFFER];
            int read;
            while (playing && (read = input.read(buffer)) != -1) {
                activeLine.write(buffer, 0, read);
            }
            activeLine.drain();
        } catch (Exception e) {
            error = messageOf(e, "Audio stream failed");
        } finally {
            try {
                activeLine.stop();
            } catch (Exception ignored) {
            }
            try {
                activeLine.close();
            } catch (Exception ignored) {
            }
            finish(activeProcess, error);
        }
    }

    private static void pumpVideo(Process activeProcess) {
        String error = "";
        try (InputStream input = activeProcess.getErrorStream()) {
            long nextFrameAt = System.currentTimeMillis();
            while (playing) {
                byte[] frame = readFrame(input);
                if (frame == null) {
                    break;
                }
                BufferedImage image = new BufferedImage(VIDEO_WIDTH, VIDEO_HEIGHT, BufferedImage.TYPE_3BYTE_BGR);
                image.getRaster().setDataElements(0, 0, VIDEO_WIDTH, VIDEO_HEIGHT, frame);
                notifyFrame(image);
                long wait = nextFrameAt - System.currentTimeMillis();
                if (wait > 0) {
                    Thread.sleep(wait);
                }
                nextFrameAt += FRAME_INTERVAL_MS;
                if (nextFrameAt < System.currentTimeMillis()) {
                    nextFrameAt = System.currentTimeMillis();
                }
            }
        } catch (Exception e) {
            error = messageOf(e, "Video stream failed");
        } finally {
            finish(activeProcess, error);
        }
    }

    private static byte[] readFrame(InputStream input) throws IOException {
        byte[] frame = new byte[FRAME_BYTES];
        int offset = 0;
        while (offset < frame.length) {
            int read = input.read(frame, offset, frame.length - offset);
            if (read < 0) {
                return null;
            }
            offset += read;
        }
        return frame;
    }

    private static void finish(Process activeProcess, String error) {
        activeProcess.destroy();
        synchronized (LOCK) {
            if (process != activeProcess) {
                return;
            }
            process = null;
            line = null;
            playing = false;
            currentTitle = "";
            currentChannel = "";
            lastError = error;
        }
        notifyFrame(null);
        notifyListener();
    }

    private static List<String> resolveStreams(String videoUrl) throws IOException {
        CachedStreams cached = STREAM_CACHE.get(videoUrl);
        if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
            return new ArrayList<String>(cached.urls);
        }
        String ytdlp = findExecutable("studyspace.ytdlp", "yt-dlp.exe", "yt-dlp");
        if (ytdlp == null) {
            if (cached != null) {
                return new ArrayList<String>(cached.urls);
            }
            throw new IOException("yt-dlp was not found in PATH or ~/.studyspace/bin");
        }
        ProcessBuilder builder = new ProcessBuilder(ytdlp,
                "--no-playlist", "-f", "bestvideo[height<=720]+bestaudio/best[height<=720]/best",
                "-g", videoUrl);
        builder.redirectErrorStream(true);
        Process lookup = builder.start();
        String output;
        try (InputStream input = lookup.getInputStream()) {
                output = new String(StreamUtils.readAllBytes(input), StandardCharsets.UTF_8);
        }
        int exit;
        try {
            exit = lookup.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (cached != null) {
                return new ArrayList<String>(cached.urls);
            }
            throw new IOException("YouTube lookup was interrupted", e);
        }
        if (exit != 0) {
            if (cached != null) {
                return new ArrayList<String>(cached.urls);
            }
            throw new IOException(lastMeaningfulLine(output));
        }
        List<String> streams = new ArrayList<String>();
        for (String line : output.split("\\R")) {
            String candidate = line.trim();
            if (candidate.startsWith("http://") || candidate.startsWith("https://")) {
                streams.add(candidate);
            }
        }
        if (streams.isEmpty()) {
            if (cached != null) {
                return new ArrayList<String>(cached.urls);
            }
            throw new IOException("No playable YouTube stream was found");
        }
        STREAM_CACHE.put(videoUrl, new CachedStreams(streams, System.currentTimeMillis() + STREAM_CACHE_MS));
        return streams;
    }

    private static String findExecutable(String property, String... names) {
        String configured = System.getProperty(property);
        if (configured != null && !configured.trim().isEmpty()) {
            Path path = Paths.get(configured.trim());
            if (Files.isExecutable(path)) {
                return path.toAbsolutePath().toString();
            }
        }
        for (String name : names) {
            String fromPath = findOnPath(name);
            if (fromPath != null) {
                return fromPath;
            }
            Path local = Paths.get(System.getProperty("user.home"), ".studyspace", "bin", name);
            if (Files.isExecutable(local)) {
                return local.toAbsolutePath().toString();
            }
        }
        return null;
    }

    private static String findOnPath(String name) {
        String pathValue = System.getenv("PATH");
        if (pathValue == null || pathValue.trim().isEmpty()) {
            return null;
        }
        String separator = Pattern.quote(System.getProperty("path.separator"));
        for (String part : pathValue.split(separator)) {
            if (part == null || part.trim().isEmpty()) {
                continue;
            }
            Path candidate = Paths.get(part.trim(), name);
            if (Files.isExecutable(candidate)) {
                return candidate.toAbsolutePath().toString();
            }
        }
        return null;
    }

    private static String lastMeaningfulLine(String output) {
        String[] lines = output.split("\\R");
        for (int i = lines.length - 1; i >= 0; i--) {
            String value = lines[i].trim();
            if (!value.isEmpty()) {
                return value.length() > 240 ? value.substring(0, 240) : value;
            }
        }
        return "YouTube lookup failed";
    }

    private static String messageOf(Exception e, String fallback) {
        return e.getMessage() == null || e.getMessage().trim().isEmpty() ? fallback : e.getMessage();
    }

    private static void notifyFrame(BufferedImage image) {
        Consumer<BufferedImage> current;
        synchronized (LOCK) {
            current = frameListener;
        }
        if (current != null) {
            current.accept(image);
        }
    }

    private static void notifyListener() {
        Runnable current;
        synchronized (LOCK) {
            current = listener;
        }
        if (current != null) {
            current.run();
        }
    }
}
