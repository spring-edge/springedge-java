package com.springedge.sms;

/**
 * Per-message options when sending an SMS via {@link SmsClient}.
 */
public final class SmsOptions {
    private String sender;
    private Boolean unicode;
    private String callbackUrl;
    private String label;

    /** Creates an empty options instance. */
    public SmsOptions() {
    }

    /** Creates an empty options instance. */
    public static SmsOptions create() {
        return new SmsOptions();
    }

    /** Overrides the default sender ID configured on {@link SmsConfig}. */
    public SmsOptions sender(String sender) {
        this.sender = sender;
        return this;
    }

    /** Controls Unicode encoding ({@code null} = automatic detection, {@code true} = force, {@code false} = disallow). */
    public SmsOptions unicode(Boolean unicode) {
        this.unicode = unicode;
        return this;
    }

    /** Sets a callback URL for delivery reports (requires {@link #label(String)} to be set as well). */
    public SmsOptions callbackUrl(String callbackUrl) {
        this.callbackUrl = callbackUrl;
        return this;
    }

    /** Sets an alphanumeric/underscore/hyphen tracking label (1 to 100 characters). */
    public SmsOptions label(String label) {
        this.label = label;
        return this;
    }

    /** Sender ID override, or null to use the config default. */
    public String getSender() {
        return sender;
    }

    /** Unicode setting, or null for automatic detection. */
    public Boolean getUnicode() {
        return unicode;
    }

    /** Delivery report callback URL, or null. */
    public String getCallbackUrl() {
        return callbackUrl;
    }

    /** Tracking label, or null. */
    public String getLabel() {
        return label;
    }
}
