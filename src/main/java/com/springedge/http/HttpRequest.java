package com.springedge.http;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** One HTTP request built by the SDK. Header names are lower case. */
public final class HttpRequest {
    private final String method;
    private final String url;
    private final Map<String, String> headers;
    private final byte[] body;
    private final int timeoutMs;

    public HttpRequest(String method, String url, Map<String, String> headers, byte[] body, int timeoutMs) {
        this.method = method;
        this.url = url;
        this.headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        this.body = body == null ? null : body.clone();
        this.timeoutMs = timeoutMs;
    }

    public String getMethod() {
        return method;
    }

    public String getUrl() {
        return url;
    }

    /** Lower-case header names. */
    public Map<String, String> getHeaders() {
        return headers;
    }

    /** The body, or null for a request without one (GET). */
    public byte[] getBody() {
        return body == null ? null : body.clone();
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }
}
