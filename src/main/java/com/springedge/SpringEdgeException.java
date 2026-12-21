package com.springedge;

/**
 * A request to SpringEdge that did not succeed, for SMS and WhatsApp alike.
 *
 * <p>{@link #getKind()} says what happened, which decides what to do next:
 * <ul>
 *   <li>{@link ErrorKind#INVALID}: stopped here before anything was sent (bad input or settings).</li>
 *   <li>{@link ErrorKind#REFUSED}: SpringEdge (or WhatsApp) refused it. Nothing was sent or charged.</li>
 *   <li>{@link ErrorKind#RETRY}: too many requests (HTTP 429), even after the automatic retries. Nothing was sent.</li>
 *   <li>{@link ErrorKind#UNKNOWN}: no clear answer (timeout, network error, server error). The message MAY have been
 *       sent: check its status instead of sending it again.</li>
 * </ul>
 * The API key never appears in the message or details.
 */
public class SpringEdgeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** What happened to a request that did not succeed. */
    public enum ErrorKind {
        INVALID, REFUSED, RETRY, UNKNOWN;

        /** Lower-case name, as used in the SpringEdge SDKs for other languages ("invalid", "refused", ...). */
        public String value() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Why the SMS API refused a request. */
    public enum SmsErrorReason {
        /** Key, balance or sender ID problem: nothing can be sent until the account or settings are fixed. */
        ACCOUNT,
        /** Promotional SMS can only be sent from 9 AM to 9 PM India time. */
        PROMO_HOURS,
        /** Something about this message (template mismatch, invalid number, ...). Other messages can still go. */
        MESSAGE;

        /** Lower-case name, as used in the SpringEdge SDKs for other languages ("account", "promo_hours", "message"). */
        public String value() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private final ErrorKind kind;
    private final Integer code;
    private final Integer httpStatus;
    private final String details;
    private final Integer retryAfter;
    private final SmsErrorReason smsReason;

    public SpringEdgeException(String message, ErrorKind kind, Integer code, Integer httpStatus, String details,
                               Integer retryAfter, SmsErrorReason smsReason) {
        this(message, kind, code, httpStatus, details, retryAfter, smsReason, null);
    }

    public SpringEdgeException(String message, ErrorKind kind, Integer code, Integer httpStatus, String details,
                               Integer retryAfter, SmsErrorReason smsReason, Throwable cause) {
        super(message, cause);
        if (kind == null) throw new IllegalArgumentException("kind is required");
        this.kind = kind;
        this.code = code;
        this.httpStatus = httpStatus;
        this.details = details;
        this.retryAfter = retryAfter;
        this.smsReason = smsReason;
    }

    public ErrorKind getKind() {
        return kind;
    }

    /** WhatsApp error code (for example 131047 = outside the 24-hour window), or null. */
    public Integer getCode() {
        return code;
    }

    /** HTTP status of the reply, or null when there was no reply. */
    public Integer getHttpStatus() {
        return httpStatus;
    }

    /** The API's own error text, or null. */
    public String getDetails() {
        return details;
    }

    /** Seconds SpringEdge asked to wait (Retry-After), or null. */
    public Integer getRetryAfter() {
        return retryAfter;
    }

    /** For SMS API errors: why it was refused. Null for everything else. */
    public SmsErrorReason getSmsReason() {
        return smsReason;
    }

    /** True when the message was certainly not sent, so sending it another way (e.g. SMS instead of WhatsApp) cannot double up. */
    public boolean canFallBackToSms() {
        return kind != ErrorKind.UNKNOWN;
    }
}
