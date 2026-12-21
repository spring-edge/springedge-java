package com.springedge.whatsapp;

import com.springedge.internal.Values;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Media details in an incoming {@link MessageEvent}. */
public final class MediaRef {
    private final String id;
    private final String mimeType;
    private final String sha256;
    private final String caption;
    private final String filename;

    /** Creates a media reference. */
    public MediaRef(String id, String mimeType, String sha256, String caption, String filename) {
        this.id = id;
        this.mimeType = mimeType;
        this.sha256 = sha256;
        this.caption = caption;
        this.filename = filename;
    }

    static MediaRef fromMap(Map<String, ?> map) {
        return new MediaRef(
                Values.str(map.get("id")),
                Values.str(map.get("mimeType")),
                Values.str(map.get("sha256")),
                Values.str(map.get("caption")),
                Values.str(map.get("filename")));
    }

    /** Returns the media ID to pass to {@link WhatsAppClient#downloadMedia(String)}, or null. */
    public String getId() {
        return id;
    }

    /** Returns the MIME type, or null. */
    public String getMimeType() {
        return mimeType;
    }

    /** Returns the SHA-256 hash, or null. */
    public String getSha256() {
        return sha256;
    }

    /** Returns the caption, or null. */
    public String getCaption() {
        return caption;
    }

    /** Returns the document file name, or null. */
    public String getFilename() {
        return filename;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("mimeType", mimeType);
        m.put("sha256", sha256);
        m.put("caption", caption);
        m.put("filename", filename);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MediaRef)) return false;
        MediaRef that = (MediaRef) o;
        return Objects.equals(id, that.id)
                && Objects.equals(mimeType, that.mimeType)
                && Objects.equals(sha256, that.sha256)
                && Objects.equals(caption, that.caption)
                && Objects.equals(filename, that.filename);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, mimeType, sha256, caption, filename);
    }

    @Override
    public String toString() {
        return "MediaRef{id='" + id + "', mimeType='" + mimeType + "', sha256='" + sha256
                + "', caption='" + caption + "', filename='" + filename + "'}";
    }
}
