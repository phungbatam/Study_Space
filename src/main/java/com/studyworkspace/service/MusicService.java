package com.studyworkspace.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.SourceDataLine;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.utils.StreamUtils;

public final class MusicService {
    public enum State { IDLE, PLAYING, PAUSED, AMBIENT }

    public enum Repeat { OFF, ALL, ONE }

    public enum Ambient {
        RAIN("Rain"),
        OCEAN("Ocean waves"),
        WIND("Night wind"),
        FIRE("Fireplace"),
        CAFE("Cafe hum"),
        WHITE("White noise"),
        BROWN("Brown noise");

        private final String label;

        Ambient(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public static Ambient fromName(String value) {
            if (value == null) {
                return null;
            }
            for (Ambient item : values()) {
                if (item.label.equalsIgnoreCase(value.trim()) || item.name().equalsIgnoreCase(value.trim())) {
                    return item;
                }
            }
            return null;
        }
    }

    public static final class Track {
        private final Path path;
        private final String name;
        private final int durationSeconds;
        private final boolean nativePlayable;

        public Track(Path path, String name, int durationSeconds, boolean nativePlayable) {
            this.path = path;
            this.name = name;
            this.durationSeconds = durationSeconds;
            this.nativePlayable = nativePlayable;
        }

        public Path path() { return path; }

        public String name() { return name; }

        public int durationSeconds() { return durationSeconds; }

        public boolean nativePlayable() { return nativePlayable; }
    }

    private static final Set<String> NATIVE_EXTENSIONS = extensions("wav", "aiff", "aif", "au");
    private static final Set<String> ALL_EXTENSIONS = extensions(
            "wav", "aiff", "aif", "au", "mp3", "m4a", "aac", "ogg", "flac", "wma");
    private static final AudioFormat AMBIENT_FORMAT = new AudioFormat(44100f, 16, 1, true, false);
    private static final int DECODER_RATE = 44100;
    private static final int DECODER_BUFFER = 16384;
    private static final AudioFormat DECODER_FORMAT = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
            DECODER_RATE, 16, 2, 4, DECODER_RATE, false);

    private final SettingsService settingsService;
    private final AppEventBus eventBus;
    private final Object lock = new Object();
    private final List<Track> queue = new ArrayList<Track>();

    private Clip clip;
    private Process decoderProcess;
    private SourceDataLine decoderLine;
    private Thread decoderThread;
    private int decoderToken;
    private long decoderElapsedMicros;
    private long decoderClockStartNanos;
    private long decoderDurationMicros;
    private SourceDataLine ambientLine;
    private Thread ambientThread;
    private volatile boolean ambientRunning;
    private State state = State.IDLE;
    private Repeat repeat = Repeat.OFF;
    private Ambient ambient;
    private boolean shuffle;
    private volatile int volume = 70;
    private int index = -1;

    public MusicService(SettingsService settingsService, AppEventBus eventBus) {
        this.settingsService = settingsService;
        this.eventBus = eventBus;
        this.volume = boundedVolume(AppConfig.getMusicVolume());
        this.shuffle = Boolean.parseBoolean(settingsService.get("music.shuffle", "false"));
        this.repeat = parseRepeat(settingsService.get("music.repeat", "OFF"));
    }

    public List<Track> scan(Path folder, boolean recursive) {
        List<Track> tracks = new ArrayList<Track>();
        if (folder == null || !Files.exists(folder)) {
            return tracks;
        }
        int depth = recursive ? Integer.MAX_VALUE : 1;
        try (Stream<Path> paths = Files.walk(folder, depth)) {
            List<Path> candidates = new ArrayList<Path>();
            paths.filter(Files::isRegularFile).filter(MusicService::hasAudioExtension).forEach(candidates::add);
            Collections.sort(candidates, Comparator.comparing(path -> path.getFileName().toString()
                    .toLowerCase(Locale.ROOT)));
            for (Path path : candidates) {
                String extension = extension(path);
                boolean nativePlayable = NATIVE_EXTENSIONS.contains(extension);
                tracks.add(new Track(path, path.getFileName().toString(),
                        durationSeconds(path), nativePlayable));
            }
        } catch (IOException e) {
            return tracks;
        }
        return tracks;
    }

    public void setQueue(List<Track> tracks) {
        synchronized (lock) {
            queue.clear();
            if (tracks != null) {
                queue.addAll(tracks);
            }
            index = -1;
        }
        publish();
    }

    public List<Track> queue() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<Track>(queue));
        }
    }

    public Track current() {
        synchronized (lock) {
            return index >= 0 && index < queue.size() ? queue.get(index) : null;
        }
    }

    public State state() {
        synchronized (lock) {
            return state;
        }
    }

    public Repeat repeat() {
        return repeat;
    }

    public boolean shuffle() {
        return shuffle;
    }

    public int volume() {
        return volume;
    }

    public boolean isIdle() {
        return state() == State.IDLE;
    }

    public void play(Track track) throws IOException {
        if (track == null) {
            return;
        }
        stopAll();
        if (track.nativePlayable()) {
            playClip(track);
        } else {
            playDecoded(track, 0);
        }
    }

    private void playClip(Track track) throws IOException {
        Clip next;
        try {
            next = AudioSystem.getClip();
            try (AudioInputStream stream = AudioSystem.getAudioInputStream(track.path().toFile())) {
                next.open(stream);
            }
        } catch (Exception e) {
            throw new IOException("Unable to open audio: " + e.getMessage(), e);
        }
        applyVolume(next);
        next.addLineListener(event -> {
            if (event.getType() == LineEvent.Type.STOP && event.getLine() == next) {
                long position = next.getMicrosecondPosition();
                long length = next.getMicrosecondLength();
                if (length > 0 && position >= length - 250000L) {
                    autoAdvance();
                }
            }
        });
        synchronized (lock) {
            int found = indexOf(track.path());
            if (found >= 0) {
                index = found;
            } else {
                queue.clear();
                queue.add(track);
                index = 0;
            }
            clip = next;
            state = State.PLAYING;
        }
        next.start();
        publish();
    }

    private void playDecoded(Track track, int startSeconds) throws IOException {
        String ffmpeg = findExecutable("studyspace.ffmpeg", "ffmpeg.exe", "ffmpeg");
        if (ffmpeg == null) {
            throw new IOException("ffmpeg was not found in PATH or ~/.studyspace/bin");
        }
        List<String> command = new ArrayList<String>();
        command.add(ffmpeg);
        command.add("-hide_banner");
        command.add("-loglevel");
        command.add("quiet");
        command.add("-nostdin");
        if (startSeconds > 0) {
            command.add("-ss");
            command.add(String.valueOf(startSeconds));
        }
        command.add("-i");
        command.add(track.path().toString());
        command.add("-vn");
        command.add("-ac");
        command.add(String.valueOf(DECODER_FORMAT.getChannels()));
        command.add("-ar");
        command.add(String.valueOf(DECODER_RATE));
        command.add("-f");
        command.add("s16le");
        command.add("pipe:1");

        Process started;
        try {
            started = new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new IOException("Unable to decode audio: " + e.getMessage(), e);
        }
        SourceDataLine line;
        try {
            line = AudioSystem.getSourceDataLine(DECODER_FORMAT);
            line.open(DECODER_FORMAT, DECODER_BUFFER * 4);
            line.start();
        } catch (Exception e) {
            started.destroy();
            throw new IOException("Audio output is unavailable: " + e.getMessage(), e);
        }
        synchronized (lock) {
            int found = indexOf(track.path());
            if (found >= 0) {
                index = found;
            } else {
                queue.clear();
                queue.add(track);
                index = 0;
            }
            decoderProcess = started;
            decoderLine = line;
            decoderElapsedMicros = startSeconds * 1000000L;
            decoderClockStartNanos = System.nanoTime();
            decoderDurationMicros = Math.max(0, track.durationSeconds()) * 1000000L;
            state = State.PLAYING;
        }
        applyVolume(line);
        int token = decoderToken;
        Thread thread = new Thread(() -> pumpDecoded(started, line, token), "StudySpace-LocalAudio");
        thread.setDaemon(true);
        synchronized (lock) {
            decoderThread = thread;
        }
        thread.start();
        publish();
    }

    private void pumpDecoded(Process activeProcess, SourceDataLine activeLine, int token) {
        String error = "";
        boolean ended = false;
        try (InputStream input = activeProcess.getInputStream()) {
            byte[] buffer = new byte[DECODER_BUFFER];
            while (decoderActive(token)) {
                waitWhilePaused(token);
                if (!decoderActive(token)) {
                    break;
                }
                int read = input.read(buffer);
                if (read < 0) {
                    ended = true;
                    break;
                }
                if (!decoderActive(token)) {
                    break;
                }
                try {
                    activeLine.write(buffer, 0, read);
                } catch (IllegalStateException e) {
                    waitWhilePaused(token);
                }
            }
        } catch (Exception e) {
            error = e.getMessage() == null || e.getMessage().trim().isEmpty()
                    ? "Audio stream failed" : e.getMessage();
        } finally {
            try {
                activeLine.stop();
            } catch (RuntimeException ignored) {
            }
            try {
                activeLine.close();
            } catch (RuntimeException ignored) {
            }
            activeProcess.destroy();
            synchronized (lock) {
                if (token != decoderToken) {
                    return;
                }
                decoderProcess = null;
                decoderLine = null;
                decoderThread = null;
                if (state == State.PLAYING || state == State.PAUSED) {
                    state = State.IDLE;
                }
            }
            if (error.isEmpty() && ended) {
                autoAdvance();
            } else {
                publish();
            }
        }
    }

    private boolean decoderActive(int token) {
        synchronized (lock) {
            return token == decoderToken;
        }
    }

    private void waitWhilePaused(int token) {
        synchronized (lock) {
            while (token == decoderToken && state == State.PAUSED) {
                try {
                    lock.wait(200);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    public void toggle() throws IOException {
        State current = state();
        if (current == State.PLAYING) {
            pause();
        } else if (current == State.PAUSED) {
            resume();
        } else {
            Track track = current();
            if (track != null) {
                play(track);
            }
        }
    }

    public void pause() {
        synchronized (lock) {
            if (state != State.PLAYING) {
                return;
            }
            if (clip != null) {
                clip.stop();
            } else if (decoderLine != null) {
                decoderElapsedMicros = livePositionMicros();
                decoderClockStartNanos = 0;
                decoderLine.stop();
            } else {
                return;
            }
            state = State.PAUSED;
        }
        publish();
    }

    public void resume() {
        synchronized (lock) {
            if (state != State.PAUSED) {
                return;
            }
            if (clip != null) {
                clip.start();
            } else if (decoderLine != null) {
                decoderLine.start();
                decoderClockStartNanos = System.nanoTime();
            } else {
                return;
            }
            state = State.PLAYING;
        }
        publish();
    }

    public void stop() {
        stopAll();
    }

    public void next() {
        advance(false);
    }

    public void previous() {
        boolean hasPlayback;
        synchronized (lock) {
            hasPlayback = clip != null || decoderLine != null;
        }
        if (hasPlayback && positionMicros() > 3000000L) {
            seekPercent(0);
            return;
        }
        if (queue.isEmpty()) {
            return;
        }
        int target;
        synchronized (lock) {
            target = index <= 0 ? queue.size() - 1 : index - 1;
        }
        playAt(target);
    }

    public void seekPercent(int percent) {
        int value = Math.max(0, Math.min(100, percent));
        synchronized (lock) {
            if (clip != null) {
                long length = clip.getMicrosecondLength();
                if (length > 0) {
                    clip.setMicrosecondPosition(length * value / 100L);
                    publish();
                }
                return;
            }
            if (decoderLine == null) {
                return;
            }
        }
        long length = durationMicros();
        if (length <= 0) {
            return;
        }
        Track track = current();
        if (track == null || track.nativePlayable()) {
            return;
        }
        int seconds = (int) ((length * value / 100L) / 1000000L);
        stopAll();
        try {
            playDecoded(track, seconds);
        } catch (IOException e) {
            publish();
        }
    }

    public int progressPercent() {
        long length = durationMicros();
        if (length <= 0) {
            return 0;
        }
        return (int) Math.round(positionMicros() * 100.0 / length);
    }

    public int elapsedSeconds() {
        return (int) (positionMicros() / 1000000L);
    }

    public int durationSeconds() {
        synchronized (lock) {
            if (ambient != null && state == State.AMBIENT) {
                return 0;
            }
        }
        return (int) (durationMicros() / 1000000L);
    }

    public void setVolume(int value) {
        volume = boundedVolume(value);
        settingsService.set("music.volume", String.valueOf(volume));
        synchronized (lock) {
            applyVolume(clip);
            applyVolume(decoderLine);
        }
        publish();
    }

    public void setShuffle(boolean value) {
        shuffle = value;
        settingsService.set("music.shuffle", String.valueOf(value));
        publish();
    }

    public void setRepeat(Repeat value) {
        repeat = value == null ? Repeat.OFF : value;
        settingsService.set("music.repeat", repeat.name());
        publish();
    }

    public String status() {
        synchronized (lock) {
            if (state == State.AMBIENT && ambient != null) {
                return "Generating " + ambient.label().toLowerCase(Locale.ROOT);
            }
            Track track = current();
            String title = track == null ? "No track" : track.name();
            if (state == State.PLAYING) {
                return "Playing: " + title;
            }
            if (state == State.PAUSED) {
                return "Paused: " + title;
            }
            return "Ready";
        }
    }

    public void startAmbient(Ambient value) throws IOException {
        if (value == null) {
            return;
        }
        stopAll();
        SourceDataLine line;
        try {
            line = AudioSystem.getSourceDataLine(AMBIENT_FORMAT);
            line.open(AMBIENT_FORMAT, 16384);
            line.start();
        } catch (Exception e) {
            throw new IOException("Unable to start audio output: " + e.getMessage(), e);
        }
        Ambient selected = value;
        Thread thread = new Thread(() -> generateAmbient(line, selected), "StudySpace-FocusSound");
        thread.setDaemon(true);
        synchronized (lock) {
            ambientLine = line;
            ambientThread = thread;
            ambientRunning = true;
            ambient = selected;
            state = State.AMBIENT;
        }
        thread.start();
        publish();
    }

    public boolean startAmbientByName(String name) {
        Ambient selected = Ambient.fromName(name == null ? AppConfig.getFocusSound() : name);
        if (selected == null) {
            return false;
        }
        try {
            startAmbient(selected);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public void stopAmbient() {
        stopAmbientOnly();
        publish();
    }

    public void dispose() {
        stopAll();
    }

    public static String[] ambientNames() {
        String[] names = new String[Ambient.values().length];
        for (int i = 0; i < names.length; i++) {
            names[i] = Ambient.values()[i].label();
        }
        return names;
    }

    public static String[] repeatNames() {
        String[] names = new String[Repeat.values().length];
        for (int i = 0; i < names.length; i++) {
            names[i] = Repeat.values()[i].name();
        }
        return names;
    }

    public static String formatTime(int seconds) {
        int safe = Math.max(0, seconds);
        return String.format(Locale.ROOT, "%02d:%02d", safe / 60, safe % 60);
    }

    private void autoAdvance() {
        synchronized (lock) {
            if (repeat == Repeat.ONE && index >= 0 && index < queue.size()) {
                Track replay = queue.get(index);
                javax.swing.SwingUtilities.invokeLater(() -> replayTrack(replay));
                return;
            }
            if (repeat == Repeat.OFF && index >= 0 && index == queue.size() - 1) {
                javax.swing.SwingUtilities.invokeLater(this::stop);
                return;
            }
        }
        javax.swing.SwingUtilities.invokeLater(() -> advance(true));
    }

    private void replayTrack(Track track) {
        try {
            play(track);
        } catch (IOException e) {
            publish();
        }
    }

    private void advance(boolean fromEnd) {
        if (queue.isEmpty()) {
            return;
        }
        int target;
        synchronized (lock) {
            if (shuffle && queue.size() > 1) {
                int random = ThreadLocalRandom.current().nextInt(queue.size());
                while (random == index) {
                    random = ThreadLocalRandom.current().nextInt(queue.size());
                }
                target = random;
            } else if (!fromEnd && repeat == Repeat.OFF && index >= queue.size() - 1) {
                target = 0;
            } else {
                target = index + 1;
                if (target >= queue.size()) {
                    target = 0;
                }
            }
        }
        playAt(target);
    }

    private void playAt(int target) {
        Track track;
        synchronized (lock) {
            if (target < 0 || target >= queue.size()) {
                return;
            }
            track = queue.get(target);
        }
        try {
            play(track);
        } catch (IOException e) {
            publish();
        }
    }

    private int indexOf(Path path) {
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).path().equals(path)) {
                return i;
            }
        }
        return -1;
    }

    private long positionMicros() {
        synchronized (lock) {
            if (clip != null) {
                return clip.getMicrosecondPosition();
            }
            if (decoderLine != null) {
                return livePositionMicros();
            }
            return 0;
        }
    }

    private long livePositionMicros() {
        long value = decoderElapsedMicros;
        if (state == State.PLAYING && decoderClockStartNanos > 0) {
            value += (System.nanoTime() - decoderClockStartNanos) / 1000L;
        }
        long duration = decoderDurationMicros;
        return duration > 0 ? Math.min(value, duration) : value;
    }

    private long durationMicros() {
        synchronized (lock) {
            if (clip != null) {
                return clip.getMicrosecondLength();
            }
            if (decoderLine != null && decoderDurationMicros > 0) {
                return decoderDurationMicros;
            }
        }
        Track track = current();
        return track == null || track.durationSeconds() <= 0 ? 0 : track.durationSeconds() * 1000000L;
    }

    private void applyVolume(Clip target) {
        if (target == null || !target.isControlSupported(javax.sound.sampled.FloatControl.Type.MASTER_GAIN)) {
            return;
        }
        try {
            javax.sound.sampled.FloatControl control =
                    (javax.sound.sampled.FloatControl) target.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
            float gain = volume <= 0 ? -80f : (float) (20.0 * Math.log10(volume / 100.0));
            control.setValue(gain);
        } catch (RuntimeException e) {
            return;
        }
    }

    private void applyVolume(SourceDataLine target) {
        if (target == null || !target.isControlSupported(javax.sound.sampled.FloatControl.Type.MASTER_GAIN)) {
            return;
        }
        try {
            javax.sound.sampled.FloatControl control =
                    (javax.sound.sampled.FloatControl) target.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
            float gain = volume <= 0 ? control.getMinimum() : (float) (20.0 * Math.log10(volume / 100.0));
            control.setValue(Math.max(control.getMinimum(), Math.min(control.getMaximum(), gain)));
        } catch (RuntimeException e) {
            return;
        }
    }

    private void stopFileOnly() {
        synchronized (lock) {
            decoderToken++;
            if (clip != null) {
                clip.stop();
                clip.close();
                clip = null;
            }
            if (decoderProcess != null) {
                decoderProcess.destroy();
                decoderProcess = null;
            }
            if (decoderLine != null) {
                try {
                    decoderLine.stop();
                } catch (RuntimeException ignored) {
                }
                try {
                    decoderLine.close();
                } catch (RuntimeException ignored) {
                }
                decoderLine = null;
            }
            decoderThread = null;
            decoderElapsedMicros = 0;
            decoderClockStartNanos = 0;
            decoderDurationMicros = 0;
            if (state == State.PLAYING || state == State.PAUSED) {
                state = State.IDLE;
            }
        }
    }

    private void stopAmbientOnly() {
        synchronized (lock) {
            ambientRunning = false;
            if (ambientThread != null) {
                ambientThread.interrupt();
                ambientThread = null;
            }
            if (ambientLine != null) {
                ambientLine.stop();
                ambientLine.close();
                ambientLine = null;
            }
            ambient = null;
            if (state == State.AMBIENT) {
                state = State.IDLE;
            }
        }
    }

    private void stopAll() {
        stopFileOnly();
        stopAmbientOnly();
        publish();
    }

    private void generateAmbient(SourceDataLine line, Ambient selected) {
        byte[] buffer = new byte[4096 * 2];
        double low = 0;
        double brown = 0;
        long frame = 0;
        boolean running = true;
        while (running) {
            synchronized (lock) {
                running = ambientRunning;
            }
            if (!running || Thread.currentThread().isInterrupted()) {
                break;
            }
            int position = 0;
            for (int i = 0; i < 4096; i++) {
                double white = ThreadLocalRandom.current().nextDouble(-1.0, 1.0);
                double sample = ambientSample(selected, white, low, brown, frame);
                if (selected == Ambient.RAIN || selected == Ambient.OCEAN || selected == Ambient.WIND
                        || selected == Ambient.FIRE || selected == Ambient.CAFE) {
                    low = selected == Ambient.WIND ? low * 0.99 + white * 0.01
                            : selected == Ambient.OCEAN ? low * 0.97 + white * 0.03
                            : selected == Ambient.CAFE ? low * 0.995 + white * 0.005
                            : low * 0.94 + white * 0.06;
                }
                if (selected == Ambient.BROWN) {
                    brown = (brown + 0.02 * white) / 1.02;
                }
                sample = Math.max(-1.0, Math.min(1.0, sample * volume / 100.0));
                int pcm = (int) (sample * 32767);
                buffer[position++] = (byte) (pcm & 0xFF);
                buffer[position++] = (byte) ((pcm >> 8) & 0xFF);
                frame++;
            }
            line.write(buffer, 0, buffer.length);
        }
        try {
            line.drain();
        } catch (RuntimeException e) {
            return;
        }
    }

    private double ambientSample(Ambient selected, double white, double low, double brown, long frame) {
        double seconds = frame / 44100.0;
        if (selected == Ambient.RAIN) {
            return white * 0.25 + low * 1.8;
        }
        if (selected == Ambient.OCEAN) {
            double swell = 0.35 + 0.35 * (1.0 + Math.sin(seconds * 0.45)) / 2.0;
            return low * 3.2 * swell;
        }
        if (selected == Ambient.WIND) {
            return low * 3.5 * (0.5 + 0.5 * Math.sin(seconds * 0.17));
        }
        if (selected == Ambient.FIRE) {
            double crackle = ThreadLocalRandom.current().nextDouble() < 0.0008
                    ? ThreadLocalRandom.current().nextDouble(-1.0, 1.0) * 0.8 : 0;
            return low * 1.6 + crackle;
        }
        if (selected == Ambient.CAFE) {
            double murmur = Math.sin(seconds * 1.7) * 0.06 + Math.sin(seconds * 0.31) * 0.05;
            return low * 3.5 + murmur + white * 0.02;
        }
        if (selected == Ambient.WHITE) {
            return white * 0.55;
        }
        return brown * 3.5;
    }

    private void publish() {
        eventBus.publish(DataEvents.MUSIC);
    }

    private static int durationSeconds(Path path) {
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(path.toFile())) {
            javax.sound.sampled.AudioFileFormat format = AudioSystem.getAudioFileFormat(path.toFile());
            long frames = format.getFrameLength();
            float rate = format.getFormat().getFrameRate();
            if (frames > 0 && rate > 0) {
                return (int) (frames / rate);
            }
        } catch (Exception ignored) {
        }
        String ffprobe = findExecutable("studyspace.ffprobe", "ffprobe.exe", "ffprobe");
        if (ffprobe == null) {
            return 0;
        }
        try {
            Process process = new ProcessBuilder(ffprobe, "-v", "error", "-show_entries",
                    "format=duration", "-of", "default=noprint_wrappers=1:nokey=1",
                    path.toString()).start();
            String output;
            try (InputStream input = process.getInputStream()) {
                output = new String(StreamUtils.readAllBytes(input), StandardCharsets.UTF_8).trim();
            }
            process.waitFor();
            double seconds = Double.parseDouble(output.split("\\R")[0].trim());
            return seconds > 0 && seconds < Integer.MAX_VALUE ? (int) seconds : 0;
        } catch (Exception e) {
            return 0;
        }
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

    private static boolean hasAudioExtension(Path path) {
        return ALL_EXTENSIONS.contains(extension(path));
    }

    private static String extension(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1);
    }

    private static Set<String> extensions(String... values) {
        Set<String> result = new TreeSet<String>();
        Collections.addAll(result, values);
        return result;
    }

    private static int boundedVolume(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private static Repeat parseRepeat(String value) {
        if (value == null) {
            return Repeat.OFF;
        }
        for (Repeat item : Repeat.values()) {
            if (item.name().equalsIgnoreCase(value.trim())) {
                return item;
            }
        }
        return Repeat.OFF;
    }
}
