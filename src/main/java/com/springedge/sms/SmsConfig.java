package com.springedge.sms;

import com.springedge.ValidationException;
import com.springedge.http.HttpUrlConnectionTransport;
import com.springedge.http.Sleeper;
import com.springedge.http.Transport;
import com.springedge.internal.Values;

import java.util.regex.Pattern;

/**
 * Configuration for {@link SmsClient}. Build with {@link #builder(String)}.
 */
public final class SmsConfig {
    /** Default SpringEdge SMS API base URL. */
    public static final String DEFAULT_BASE_URL = "https://web.springedge.com/api";

    private static final Pattern TRAILING_SLASHES = Pattern.compile("/+$");
    private static final Pattern BASE_URL_PATTERN = Pattern.compile("\\Ahttps?://\\S+\\z");

    private final String apiKey;
    private final String sender;
    private final String baseUrl;
    private final int timeoutMs;
    private final int maxRetries;
    private final Transport transport;
    private final Sleeper sleeper;
    private final String userAgent;

    private SmsConfig(Builder b) {
        if (b.apiKey == null || Values.isBlank(b.apiKey)) {
            throw new ValidationException("API key is missing");
        }
        this.apiKey = Values.trim(b.apiKey);
        this.sender = (b.sender == null || Values.isBlank(b.sender)) ? null : Values.trim(b.sender);

        String rawUrl = b.baseUrl == null ? DEFAULT_BASE_URL : TRAILING_SLASHES.matcher(b.baseUrl).replaceAll("");
        if (!BASE_URL_PATTERN.matcher(rawUrl).matches()) {
            throw new ValidationException("Base URL must start with http:// or https://");
        }
        this.baseUrl = rawUrl;

        if (b.timeoutMs <= 0) {
            throw new ValidationException("timeoutMs must be positive");
        }
        this.timeoutMs = b.timeoutMs;
        this.maxRetries = Math.max(0, b.maxRetries);
        this.transport = b.transport != null ? b.transport : new HttpUrlConnectionTransport();
        this.sleeper = b.sleeper != null ? b.sleeper : Sleeper.THREAD;
        this.userAgent = (b.userAgent == null || Values.isBlank(b.userAgent)) ? null : Values.trim(b.userAgent);
    }

    /** Creates a new configuration builder for the given SpringEdge API key. */
    public static Builder builder(String apiKey) {
        return new Builder(apiKey);
    }

    /** Trimmed SpringEdge API key. */
    public String getApiKey() {
        return apiKey;
    }

    /** Default sender ID, or null when not configured. */
    public String getSender() {
        return sender;
    }

    /** API base URL with trailing slashes removed. */
    public String getBaseUrl() {
        return baseUrl;
    }

    /** Request timeout in milliseconds. */
    public int getTimeoutMs() {
        return timeoutMs;
    }

    /** Maximum automatic retries after HTTP 429. */
    public int getMaxRetries() {
        return maxRetries;
    }

    /** HTTP transport used to send requests. */
    public Transport getTransport() {
        return transport;
    }

    /** Sleeper used between HTTP 429 retries. */
    public Sleeper getSleeper() {
        return sleeper;
    }

    /** Optional User-Agent header value, or null. */
    public String getUserAgent() {
        return userAgent;
    }

    /** Builder for {@link SmsConfig}. */
    public static final class Builder {
        private final String apiKey;
        private String sender;
        private String baseUrl;
        private int timeoutMs = 30000;
        private int maxRetries = 2;
        private Transport transport;
        private Sleeper sleeper;
        private String userAgent;

        private Builder(String apiKey) {
            this.apiKey = apiKey;
        }

        /** Sets the default DLT sender ID (blank values are treated as null). */
        public Builder sender(String sender) {
            this.sender = sender;
            return this;
        }

        /** Sets the API base URL (defaults to {@link SmsConfig#DEFAULT_BASE_URL}). */
        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        /** Sets the connect and read timeout in milliseconds (must be positive, default 30000). */
        public Builder timeoutMs(int timeoutMs) {
            this.timeoutMs = timeoutMs;
            return this;
        }

        /** Sets maximum retries on HTTP 429 (negative values become 0, default 2). */
        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        /** Sets a custom HTTP transport (defaults to {@link HttpUrlConnectionTransport}). */
        public Builder transport(Transport transport) {
            this.transport = transport;
            return this;
        }

        /** Sets a custom sleeper for retry waits (defaults to {@link Sleeper#THREAD}). */
        public Builder sleeper(Sleeper sleeper) {
            this.sleeper = sleeper;
            return this;
        }

        /** Sets an optional {@code User-Agent} header. */
        public Builder userAgent(String userAgent) {
            this.userAgent = userAgent;
            return this;
        }

        /** Validates settings and builds the immutable {@link SmsConfig}. */
        public SmsConfig build() {
            return new SmsConfig(this);
        }
    }
}
