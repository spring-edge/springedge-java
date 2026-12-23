package com.springedge;

import com.springedge.http.Sleeper;
import com.springedge.http.Transport;
import com.springedge.sms.SmsClient;
import com.springedge.sms.SmsConfig;
import com.springedge.whatsapp.WhatsAppClient;
import com.springedge.whatsapp.WhatsAppConfig;

/**
 * Main entry point for the SpringEdge SDK, providing shared configuration for {@link SmsClient} and {@link WhatsAppClient}.
 */
public final class SpringEdge {
    /** SDK version string. */
    public static final String VERSION = "1.0.1";

    private final SmsClient smsClient;
    private final String apiKey;
    private final String phoneNumberId;
    private final String wabaId;
    private final String whatsappBaseUrl;
    private final int timeoutMs;
    private final int maxRetries;
    private final Transport transport;
    private final Sleeper sleeper;
    private final String userAgent;
    private volatile WhatsAppClient whatsappClient;

    /** Creates an SDK entry point with default settings for the given API key. */
    public SpringEdge(String apiKey) {
        this(builder(apiKey));
    }

    private SpringEdge(Builder b) {
        SmsConfig smsConfig = SmsConfig.builder(b.apiKey)
                .sender(b.sender)
                .baseUrl(b.smsBaseUrl)
                .timeoutMs(b.timeoutMs)
                .maxRetries(b.maxRetries)
                .transport(b.transport)
                .sleeper(b.sleeper)
                .userAgent(b.userAgent)
                .build();
        this.smsClient = new SmsClient(smsConfig);
        this.apiKey = smsConfig.getApiKey();
        this.phoneNumberId = b.phoneNumberId;
        this.wabaId = b.wabaId;
        this.whatsappBaseUrl = b.whatsappBaseUrl;
        this.timeoutMs = smsConfig.getTimeoutMs();
        this.maxRetries = smsConfig.getMaxRetries();
        this.transport = smsConfig.getTransport();
        this.sleeper = smsConfig.getSleeper();
        this.userAgent = smsConfig.getUserAgent();
    }

    /** Creates a new builder configured with the given SpringEdge API key. */
    public static Builder builder(String apiKey) {
        return new Builder(apiKey);
    }

    /** Returns the SMS client (the same instance on every call). */
    public SmsClient sms() {
        return smsClient;
    }

    /** Returns the WhatsApp client using the configured phone number ID and WABA ID (the same instance on every call). */
    public WhatsAppClient whatsapp() {
        WhatsAppClient c = this.whatsappClient;
        if (c == null) {
            synchronized (this) {
                c = this.whatsappClient;
                if (c == null) {
                    c = createWhatsAppClient(phoneNumberId, wabaId);
                    this.whatsappClient = c;
                }
            }
        }
        return c;
    }

    /** Creates a new WhatsApp client with the given phone number ID and WABA ID, sharing all other settings. */
    public WhatsAppClient whatsapp(String phoneNumberId, String wabaId) {
        return createWhatsAppClient(phoneNumberId, wabaId);
    }

    private WhatsAppClient createWhatsAppClient(String pnid, String waba) {
        WhatsAppConfig config = WhatsAppConfig.builder(apiKey)
                .phoneNumberId(pnid)
                .wabaId(waba)
                .baseUrl(whatsappBaseUrl)
                .timeoutMs(timeoutMs)
                .maxRetries(maxRetries)
                .transport(transport)
                .sleeper(sleeper)
                .userAgent(userAgent)
                .build();
        return new WhatsAppClient(config);
    }

    /** Builder for {@link SpringEdge}. */
    public static final class Builder {
        private final String apiKey;
        private String sender;
        private String phoneNumberId;
        private String wabaId;
        private String smsBaseUrl = SmsConfig.DEFAULT_BASE_URL;
        private String whatsappBaseUrl = WhatsAppClient.DEFAULT_BASE_URL;
        private int timeoutMs = 30000;
        private int maxRetries = 2;
        private Transport transport;
        private Sleeper sleeper;
        private String userAgent;

        private Builder(String apiKey) {
            this.apiKey = apiKey;
        }

        /** Sets the default SMS sender ID. */
        public Builder sender(String sender) {
            this.sender = sender;
            return this;
        }

        /** Sets the default WhatsApp phone number ID. */
        public Builder phoneNumberId(String phoneNumberId) {
            this.phoneNumberId = phoneNumberId;
            return this;
        }

        /** Sets the default WhatsApp Business Account (WABA) ID. */
        public Builder wabaId(String wabaId) {
            this.wabaId = wabaId;
            return this;
        }

        /** Sets the SMS API address (default {@value SmsConfig#DEFAULT_BASE_URL}), e.g. for a proxy or a test server. */
        public Builder smsBaseUrl(String smsBaseUrl) {
            this.smsBaseUrl = smsBaseUrl;
            return this;
        }

        /** Sets the WhatsApp API address (default {@value WhatsAppClient#DEFAULT_BASE_URL}), e.g. for a proxy or a test server. */
        public Builder whatsappBaseUrl(String whatsappBaseUrl) {
            this.whatsappBaseUrl = whatsappBaseUrl;
            return this;
        }

        /** Sets the request timeout in milliseconds (default 30000). */
        public Builder timeoutMs(int timeoutMs) {
            this.timeoutMs = timeoutMs;
            return this;
        }

        /** Sets the maximum automatic retries after HTTP 429 (default 2). */
        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        /** Sets a custom HTTP transport for both SMS and WhatsApp clients. */
        public Builder transport(Transport transport) {
            this.transport = transport;
            return this;
        }

        /** Sets a custom sleeper for retry waits. */
        public Builder sleeper(Sleeper sleeper) {
            this.sleeper = sleeper;
            return this;
        }

        /** Sets an optional {@code User-Agent} header. */
        public Builder userAgent(String userAgent) {
            this.userAgent = userAgent;
            return this;
        }

        /** Builds the {@link SpringEdge} entry point. */
        public SpringEdge build() {
            return new SpringEdge(this);
        }
    }
}
