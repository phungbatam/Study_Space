package com.studyworkspace.service;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.studyworkspace.utils.StreamUtils;

public final class YouTubeSearchService {
    private static final int DEFAULT_LIMIT = 12;
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 15000;

    private static final Pattern VIDEO_ID = Pattern.compile("\"videoId\"\\s*:\\s*\"([A-Za-z0-9_-]{11})\"");
    private static final Pattern TITLE_RUNS = Pattern.compile(
            "\"title\"\\s*:\\s*\\{\\s*\"runs\"\\s*:\\s*\\[\\s*\\{\\s*\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern TITLE_SIMPLE = Pattern.compile(
            "\"title\"\\s*:\\s*\\{\\s*\"simpleText\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern CHANNEL = Pattern.compile(
            "\"(?:longBylineText|ownerText)\"\\s*:\\s*\\{\\s*\"runs\"\\s*:\\s*\\[\\s*\\{\\s*\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern DURATION = Pattern.compile(
            "\"lengthText\"\\s*:\\s*\\{\\s*\"simpleText\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    private YouTubeSearchService() {
    }

    public static final class Video {
        private final String id;
        private final String title;
        private final String channel;
        private final String duration;
        private final String url;

        public Video(String id, String title, String channel, String duration) {
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title;
            this.channel = channel == null ? "" : channel;
            this.duration = duration == null ? "" : duration;
            this.url = watchUrl(this.id);
        }

        public String id() { return id; }

        public String title() { return title; }

        public String channel() { return channel; }

        public String duration() { return duration; }

        public String url() { return url; }
    }

    public static List<Video> search(String query) throws IOException {
        List<Video> results = new ArrayList<Video>();
        if (query == null || query.trim().isEmpty()) {
            return results;
        }
        HttpURLConnection connection = (HttpURLConnection) URI.create(searchUrl(query)).toURL().openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9,vi;q=0.8");
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("YouTube returned HTTP " + status);
            }
            try (InputStream input = connection.getInputStream()) {
                return parse(new String(StreamUtils.readAllBytes(input), StandardCharsets.UTF_8), DEFAULT_LIMIT);
            }
        } finally {
            connection.disconnect();
        }
    }

    public static List<Video> parse(String html, int limit) {
        List<Video> results = new ArrayList<Video>();
        if (html == null || html.isEmpty() || limit <= 0) {
            return results;
        }
        Set<String> seen = new HashSet<String>();
        Matcher ids = VIDEO_ID.matcher(html);
        while (ids.find() && results.size() < limit) {
            String id = ids.group(1);
            if (!seen.add(id)) {
                continue;
            }
            int end = Math.min(html.length(), ids.end() + 6000);
            String chunk = html.substring(ids.start(), end);
            String title = first(chunk, TITLE_RUNS, TITLE_SIMPLE);
            if (title.isEmpty()) {
                continue;
            }
            String channel = first(chunk, CHANNEL);
            String duration = first(chunk, DURATION);
            results.add(new Video(id, title, channel, duration));
        }
        return results;
    }

    public static String searchUrl(String query) {
        String safe = query == null ? "" : query.trim();
        try {
            return "https://www.youtube.com/results?search_query=" + URLEncoder.encode(safe, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            return "https://www.youtube.com/results?search_query=" + safe.replace(" ", "%20");
        }
    }

    public static String watchUrl(String id) {
        String safe = id == null ? "" : id.trim();
        return "https://www.youtube.com/watch?v=" + safe;
    }

    public static String unescapeJson(String value) {
        if (value == null) {
            return "";
        }
        if (value.indexOf('\\') < 0) {
            return value;
        }
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current != '\\' || i + 1 >= value.length()) {
                result.append(current);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case 'n': result.append('\n'); break;
                case 'r': result.append('\r'); break;
                case 't': result.append('\t'); break;
                case 'b': result.append('\b'); break;
                case 'f': result.append('\f'); break;
                case 'u':
                    if (i + 4 < value.length()) {
                        try {
                            result.append((char) Integer.parseInt(value.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (NumberFormatException e) {
                            result.append(next);
                        }
                    } else {
                        result.append(next);
                    }
                    break;
                default: result.append(next); break;
            }
        }
        return result.toString();
    }

    private static String first(String input, Pattern... patterns) {
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(input);
            if (matcher.find()) {
                return unescapeJson(matcher.group(1));
            }
        }
        return "";
    }
}
