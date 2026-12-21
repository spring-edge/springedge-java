package com.springedge.whatsapp;

import java.util.Objects;

/** Media attachment passed to {@link WhatsAppClient#sendMedia(String, String, Media)}. */
public final class Media {
    private final String link;
    private final String id;
    private String caption;
    private String filename;

    private Media(String link, String id) {
        this.link = link;
        this.id = id;
    }

    /** Creates a media attachment referencing a public HTTPS URL. */
    public static Media link(String url) {
        return new Media(url, null);
    }

    /** Creates a media attachment referencing an uploaded media ID. */
    public static Media id(String id) {
        return new Media(null, id);
    }

    /** Sets an optional caption (for image, document, or video). */
    public Media caption(String caption) {
        this.caption = caption;
        return this;
    }

    /** Sets an optional file name (for documents only). */
    public Media filename(String filename) {
        this.filename = filename;
        return this;
    }

    /** Returns the media URL, or null. */
    public String getLink() {
        return link;
    }

    /** Returns the uploaded media ID, or null. */
    public String getId() {
        return id;
    }

    /** Returns the caption, or null. */
    public String getCaption() {
        return caption;
    }

    /** Returns the file name, or null. */
    public String getFilename() {
        return filename;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Media)) return false;
        Media that = (Media) o;
        return Objects.equals(link, that.link)
                && Objects.equals(id, that.id)
                && Objects.equals(caption, that.caption)
                && Objects.equals(filename, that.filename);
    }

    @Override
    public int hashCode() {
        return Objects.hash(link, id, caption, filename);
    }

    @Override
    public String toString() {
        return "Media{link='" + link + "', id='" + id + "', caption='" + caption + "', filename='" + filename + "'}";
    }
}
