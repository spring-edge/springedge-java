package com.springedge.whatsapp;

import com.springedge.ValidationException;
import com.springedge.http.HttpUrlConnectionTransport;
import com.springedge.http.Sleeper;
import com.springedge.http.Transport;
import com.springedge.internal.Values;

import java.util.regex.Pattern;

/** Configuration for {@link WhatsAppClient}. Use {@link #builder(String)} to construct one. */
public final class WhatsAppConfig {
    private static final Pattern BASE_URL = Pattern.compile("\\Ahttps?://\\S+\\z");

    private final String apiKey;
    private final String phoneNumberId;
    private final String wabaId;
    private final String baseUrl;
    private final int timeoutMs;
    private final int maxRetries;
    private final Transport transport;
    private final Sleeper sleeper;
    private final String userAgent;

    private WhatsAppConfig(Builder b) {
        if (b.apiKey == null || Values.isBlank(b.apiKey) || b.apiKey.trim().isEmpty()) {
            throw new ValidationException("API key is missing");
        }
        this.apiKey = b.apiKey.trim();
        String pnid = b.phoneNumberId == null ? null : b.phoneNumberId.trim();
        this.phoneNumberId = pnid == null || pnid.isEmpty() ? null : pnid;
        String wid = b.wabaId == null ? null : b.wabaId.trim();
        this.wabaId = wid == null || wid.isEmpty() ? null : wid;
        String rawBase = b.baseUrl == null ? WhatsAppClient.DEFAULT_BASE_URL : b.baseUrl;
        String normalizedBase = rawBase.replaceAll("/+$", "");
        if (!BASE_URL.matcher(normalizedBase).matches()) {
            throw new ValidationException("Base URL must start with https://");
        }
        this.baseUrl = normalizedBase;
        if (b.timeoutMs <= 0) {
            throw new ValidationException("Timeout must be greater than 0");
        }
        this.timeoutMs = b.timeoutMs;
        this.maxRetries = Math.max(0, b.maxRetries);
        this.transport = b.transport == null ? new HttpUrlConnectionTransport() : b.transport;
        this.sleeper = b.sleeper == null ? Sleeper.THREAD : b.sleeper;
        this.userAgent = b.userAgent == null || Values.isBlank(b.userAgent) ? null : b.userAgent;
    }

    /** Creates a builder with the required SpringEdge API key. */
    public static Builder builder(String apiKey) {
        return new Builder(apiKey);
    }

    /** Returns the SpringEdge API key. */
    public String getApiKey() {
        return apiKey;
    }

    /** Returns the default WhatsApp phone number ID, or null if not set. */
    public String getPhoneNumberId() {
        return phoneNumberId;
    }

    /** Returns the WhatsApp Business Account ID, or null if not set. */
    public String getWabaId() {
        return wabaId;
    }

    /** Returns the base API URL without trailing slashes. */
    public String getBaseUrl() {
        return baseUrl;
    }

    /** Returns the HTTP request timeout in milliseconds. */
    public int getTimeoutMs() {
        return timeoutMs;
    }

    /** Returns the maximum number of automatic retries after HTTP 429. */
    public int getMaxRetries() {
        return maxRetries;
    }

    /** Returns the HTTP transport implementation. */
    public Transport getTransport() {
        return transport;
    }

    /** Returns the sleeper used between retries. */
    public Sleeper getSleeper() {
        return sleeper;
    }

    /** Returns the custom User-Agent header value, or null. */
    public String getUserAgent() {
        return userAgent;
    }

    @Override
    public String toString() {
        return "WhatsAppConfig{phoneNumberId='" + phoneNumberId + "', wabaId='" + wabaId
                + "', baseUrl='" + baseUrl + "', timeoutMs=" + timeoutMs + ", maxRetries=" + maxRetries + '}';
    }

    /** Builder for {@link WhatsAppConfig}. */
    public static final class Builder {
        private final String apiKey;
        private String phoneNumberId;
        private String wabaId;
        private String baseUrl = WhatsAppClient.DEFAULT_BASE_URL;
        private int timeoutMs = 30000;
        private int maxRetries = 2;
        private Transport transport;
        private Sleeper sleeper;
        private String userAgent;

        private Builder(String apiKey) {
            this.apiKey = apiKey;
        }

        /** Sets the WhatsApp phone number ID used for sending and media uploads. */
        public Builder phoneNumberId(String phoneNumberId) {
            this.phoneNumberId = phoneNumberId;
            return this;
        }

        /** Sets the WhatsApp Business Account ID used for template and number look-ups. */
        public Builder wabaId(String wabaId) {
            this.wabaId = wabaId;
            return this;
        }

        /** Sets the API base URL. */
        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        /** Sets the connect and read timeout in milliseconds. */
        public Builder timeoutMs(int timeoutMs) {
            this.timeoutMs = timeoutMs;
            return this;
        }

        /** Sets the maximum automatic retries after HTTP 429. */
        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        /** Sets the HTTP transport used to send requests. */
        public Builder transport(Transport transport) {
            this.transport = transport;
            return this;
        }

        /** Sets the sleeper used between retries. */
        public Builder sleeper(Sleeper sleeper) {
            this.sleeper = sleeper;
            return this;
        }

        /** Sets a custom User-Agent header value. */
        public Builder userAgent(String userAgent) {
            this.userAgent = userAgent;
            return this;
        }

        /** Validates settings and builds an immutable {@link WhatsAppConfig}. */
        public WhatsAppConfig build() {
            return new WhatsAppConfig(this);
        }
    }
}
