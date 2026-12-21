package com.springedge.whatsapp;

import com.springedge.internal.Values;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Error entry returned in a message status lookup or webhook event. */
public final class WebhookError {
    private final Long code;
    private final String title;
    private final String message;
    private final String details;

    /** Creates a webhook error entry. */
    public WebhookError(Long code, String title, String message, String details) {
        this.code = code;
        this.title = title;
        this.message = message;
        this.details = details;
    }

    static WebhookError fromMap(Map<String, ?> map) {
        return new WebhookError(
                Values.toInt(map.get("code")),
                Values.str(map.get("title")),
                Values.str(map.get("message")),
                Values.str(map.get("details")));
    }

    /** Returns the WhatsApp error code, or null. */
    public Long getCode() {
        return code;
    }

    /** Returns the short error title, or null. */
    public String getTitle() {
        return title;
    }

    /** Returns the error message, or null. */
    public String getMessage() {
        return message;
    }

    /** Returns the detailed explanation from WhatsApp, or null. */
    public String getDetails() {
        return details;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("title", title);
        m.put("message", message);
        m.put("details", details);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WebhookError)) return false;
        WebhookError that = (WebhookError) o;
        return Objects.equals(code, that.code)
                && Objects.equals(title, that.title)
                && Objects.equals(message, that.message)
                && Objects.equals(details, that.details);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, title, message, details);
    }

    @Override
    public String toString() {
        return "WebhookError{code=" + code + ", title='" + title
                + "', message='" + message + "', details='" + details + "'}";
    }
}
