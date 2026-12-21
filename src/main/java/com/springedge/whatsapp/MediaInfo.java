package com.springedge.whatsapp;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Metadata for a WhatsApp media file. */
public final class MediaInfo {
    private final String id;
    private final String url;
    private final String mimeType;
    private final String sha256;
    private final Long fileSize;

    /** Creates a media info object. */
    public MediaInfo(String id, String url, String mimeType, String sha256, Long fileSize) {
        this.id = id;
        this.url = url;
        this.mimeType = mimeType;
        this.sha256 = sha256;
        this.fileSize = fileSize;
    }

    /** Returns the media ID. */
    public String getId() {
        return id;
    }

    /** Returns the media download URL, or null. */
    public String getUrl() {
        return url;
    }

    /** Returns the MIME type, or null. */
    public String getMimeType() {
        return mimeType;
    }

    /** Returns the SHA-256 hash, or null. */
    public String getSha256() {
        return sha256;
    }

    /** Returns the file size in bytes, or null. */
    public Long getFileSize() {
        return fileSize;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("url", url);
        m.put("mimeType", mimeType);
        m.put("sha256", sha256);
        m.put("fileSize", fileSize);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MediaInfo)) return false;
        MediaInfo that = (MediaInfo) o;
        return Objects.equals(id, that.id)
                && Objects.equals(url, that.url)
                && Objects.equals(mimeType, that.mimeType)
                && Objects.equals(sha256, that.sha256)
                && Objects.equals(fileSize, that.fileSize);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, url, mimeType, sha256, fileSize);
    }

    @Override
    public String toString() {
        return "MediaInfo{id='" + id + "', url='" + url + "', mimeType='" + mimeType
                + "', sha256='" + sha256 + "', fileSize=" + fileSize + '}';
    }
}
