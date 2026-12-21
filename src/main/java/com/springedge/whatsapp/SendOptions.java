package com.springedge.whatsapp;

import java.util.Objects;

/** Optional settings for sending a WhatsApp message. */
public final class SendOptions {
    private String idempotencyKey;
    private String reference;
    private String replyTo;
    private Boolean previewUrl;
    private String header;
    private String footer;

    /** Creates empty send options. */
    public SendOptions() {
    }

    /** Creates empty send options. */
    public static SendOptions create() {
        return new SendOptions();
    }

    /** Sets the Idempotency-Key header (1 to 100 printable characters without spaces). */
    public SendOptions idempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
        return this;
    }

    /** Sets a reference string echoed back in delivery webhooks and status look-ups. */
    public SendOptions reference(String reference) {
        this.reference = reference;
        return this;
    }

    /** Sets the message ID of an incoming message to quote in reply. */
    public SendOptions replyTo(String replyTo) {
        this.replyTo = replyTo;
        return this;
    }

    /** Controls whether link previews are shown for text messages. */
    public SendOptions previewUrl(Boolean previewUrl) {
        this.previewUrl = previewUrl;
        return this;
    }

    /** Sets an optional text header for interactive messages (up to 60 characters). */
    public SendOptions header(String header) {
        this.header = header;
        return this;
    }

    /** Sets an optional footer for interactive messages (up to 60 characters). */
    public SendOptions footer(String footer) {
        this.footer = footer;
        return this;
    }

    /** Returns the idempotency key, or null. */
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    /** Returns the reference string, or null. */
    public String getReference() {
        return reference;
    }

    /** Returns the replied-to message ID, or null. */
    public String getReplyTo() {
        return replyTo;
    }

    /** Returns whether link previews should be enabled, or null for API default. */
    public Boolean getPreviewUrl() {
        return previewUrl;
    }

    /** Returns the interactive header text, or null. */
    public String getHeader() {
        return header;
    }

    /** Returns the interactive footer text, or null. */
    public String getFooter() {
        return footer;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SendOptions)) return false;
        SendOptions that = (SendOptions) o;
        return Objects.equals(idempotencyKey, that.idempotencyKey)
                && Objects.equals(reference, that.reference)
                && Objects.equals(replyTo, that.replyTo)
                && Objects.equals(previewUrl, that.previewUrl)
                && Objects.equals(header, that.header)
                && Objects.equals(footer, that.footer);
    }

    @Override
    public int hashCode() {
        return Objects.hash(idempotencyKey, reference, replyTo, previewUrl, header, footer);
    }

    @Override
    public String toString() {
        return "SendOptions{idempotencyKey='" + idempotencyKey + "', reference='" + reference
                + "', replyTo='" + replyTo + "', previewUrl=" + previewUrl
                + ", header='" + header + "', footer='" + footer + "'}";
    }
}
