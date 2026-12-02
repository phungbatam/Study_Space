package com.studyworkspace.service.update;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UpdateInfo {
    public static final String UPDATE_ASSET = "StudySpace-Update.zip";
    public static final String SETUP_ASSET = "StudySpace-Setup.exe";

    public static final class Asset {
        private final String name;
        private final String url;
        private final long size;
        private final String sha256;

        public Asset(String name, String url, long size, String sha256) {
            this.name = name == null ? "" : name;
            this.url = url == null ? "" : url;
            this.size = size > 0 ? size : 0;
            this.sha256 = sha256 == null ? "" : sha256.trim().toLowerCase(java.util.Locale.ROOT);
        }

        public String name() { return name; }
        public String url() { return url; }
        public long size() { return size; }
        public String sha256() { return sha256; }
        public boolean verified() { return sha256.matches("[a-f0-9]{64}"); }
    }

    private final String version;
    private final String tag;
    private final String notes;
    private final String publishedAt;
    private final String htmlUrl;
    private final boolean prerelease;
    private final String channel;
    private final String signature;
    private final String signatureKeyId;
    private final String signatureAlgorithm;
    private final Map<String, Asset> assets = new LinkedHashMap<String, Asset>();

    public UpdateInfo(String version, String tag, String notes, String publishedAt, String htmlUrl,
                      boolean prerelease, String channel) {
        this(version, tag, notes, publishedAt, htmlUrl, prerelease, channel, "", "", "");
    }

    public UpdateInfo(String version, String tag, String notes, String publishedAt, String htmlUrl,
                      boolean prerelease, String channel, String signature, String signatureKeyId,
                      String signatureAlgorithm) {
        this.version = version == null ? "" : version.trim();
        this.tag = tag == null ? "" : tag.trim();
        this.notes = notes == null ? "" : notes;
        this.publishedAt = publishedAt == null ? "" : publishedAt.trim();
        this.htmlUrl = htmlUrl == null ? "" : htmlUrl.trim();
        this.prerelease = prerelease;
        this.channel = channel == null || channel.trim().isEmpty() ? (prerelease ? "Beta" : "Stable") : channel.trim();
        this.signature = signature == null ? "" : signature.trim();
        this.signatureKeyId = signatureKeyId == null ? "" : signatureKeyId.trim();
        this.signatureAlgorithm = signatureAlgorithm == null ? "" : signatureAlgorithm.trim();
    }

    public String version() { return version; }
    public String tag() { return tag; }
    public String notes() { return notes; }
    public String publishedAt() { return publishedAt; }
    public String htmlUrl() { return htmlUrl; }
    public boolean prerelease() { return prerelease; }
    public String channel() { return channel; }
    public String signature() { return signature; }
    public String signatureKeyId() { return signatureKeyId; }
    public String signatureAlgorithm() { return signatureAlgorithm; }
    public boolean hasSignature() { return !signature.isEmpty(); }
    public Map<String, Asset> assets() { return new LinkedHashMap<String, Asset>(assets); }

    public void addAsset(Asset asset) {
        if (asset != null && !asset.name().isEmpty()) {
            assets.put(asset.name(), asset);
        }
    }

    public Asset asset(String name) {
        return assets.get(name);
    }

    public Asset updateAsset() {
        return asset(UPDATE_ASSET);
    }

    public boolean hasUpdatePackage() {
        Asset asset = updateAsset();
        return asset != null && UpdateUrls.isTrusted(asset.url()) && asset.verified();
    }

    public boolean isNewerThan(String current) {
        return VersionInfo.isNewer(version, current);
    }

    /**
     * Deterministic manifest representation covered by the Ed25519 release signature.
     * The signing tool must produce exactly the same bytes; both sides share this method.
     */
    public String signedPayload() {
        StringBuilder payload = new StringBuilder();
        payload.append("StudySpace-Update-Manifest-v1\n");
        payload.append("version:").append(version).append('\n');
        payload.append("tag:").append(tag).append('\n');
        payload.append("channel:").append(channel).append('\n');
        payload.append("publishedAt:").append(publishedAt).append('\n');
        payload.append("htmlUrl:").append(htmlUrl).append('\n');
        payload.append("prerelease:").append(prerelease).append('\n');
        payload.append("notes:").append(notes.replace("\r\n", "\n").replace('\r', '\n')).append('\n');
        payload.append("assets:\n");
        List<Asset> sorted = new ArrayList<Asset>(assets.values());
        Collections.sort(sorted, new Comparator<Asset>() {
            @Override
            public int compare(Asset left, Asset right) {
                return left.name().compareTo(right.name());
            }
        });
        for (Asset asset : sorted) {
            payload.append("asset:").append(asset.name()).append('|').append(asset.url())
                    .append('|').append(asset.size()).append('|').append(asset.sha256()).append('\n');
        }
        return payload.toString();
    }

    public static UpdateInfo fromLatestJson(String json) {
        Map<String, Object> root = Json.object(Json.parse(json));
        boolean prerelease = Json.bool(root.get("prerelease"), false);
        Map<String, Object> signature = Json.object(root.get("signature"));
        UpdateInfo info = new UpdateInfo(Json.string(root.get("version")), Json.string(root.get("tag")),
                Json.string(root.get("notes")), Json.string(root.get("publishedAt")),
                Json.string(root.get("htmlUrl")), prerelease, Json.string(root.get("channel")),
                Json.string(signature.get("value")), Json.string(signature.get("keyId")),
                Json.string(signature.get("algorithm")));
        readAssets(root.get("assets"), info);
        return info;
    }

    public static UpdateInfo fromReleaseJson(String json, boolean allowPrerelease) {
        Object parsed = Json.parse(json);
        Map<String, Object> release;
        if (parsed instanceof List) {
            release = firstRelease(Json.array(parsed), allowPrerelease);
        } else {
            Map<String, Object> candidate = Json.object(parsed);
            release = allowPrerelease || !Json.bool(candidate.get("prerelease"), false) ? candidate : null;
        }
        if (release == null || Json.bool(release.get("draft"), false)) {
            return null;
        }
        String tag = Json.string(release.get("tag_name"));
        String version = tag.startsWith("v") ? tag.substring(1) : tag;
        UpdateInfo info = new UpdateInfo(version, tag, Json.string(release.get("body")),
                Json.string(release.get("published_at")), Json.string(release.get("html_url")),
                Json.bool(release.get("prerelease"), false), "");
        readAssets(release.get("assets"), info);
        return info;
    }

    private static Map<String, Object> firstRelease(List<Object> releases, boolean allowPrerelease) {
        for (Object item : releases) {
            Map<String, Object> candidate = Json.object(item);
            if (Json.bool(candidate.get("draft"), false)) {
                continue;
            }
            if (!allowPrerelease && Json.bool(candidate.get("prerelease"), false)) {
                continue;
            }
            return candidate;
        }
        return null;
    }

    private static void readAssets(Object value, UpdateInfo info) {
        for (Object item : Json.array(value)) {
            Map<String, Object> asset = Json.object(item);
            String url = Json.string(asset.get("browser_download_url"));
            if (url.isEmpty()) {
                url = Json.string(asset.get("url"));
            }
            info.addAsset(new Asset(Json.string(asset.get("name")), url,
                    Json.number(asset.get("size"), 0), Json.string(asset.get("sha256"))));
        }
    }
}
