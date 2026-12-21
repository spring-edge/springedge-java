package com.springedge.sms;

import com.springedge.internal.Values;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Known SpringEdge SMS delivery status codes and plain-English descriptions.
 */
public final class SmsStatuses {
    /** Message was delivered to the handset. */
    public static final String DELIVRD = "DELIVRD";
    /** Sent to the operator, waiting for the delivery report. */
    public static final String AWAITED_DLR = "AWAITED-DLR";
    /** No delivery report was received before the tracking window expired. */
    public static final String EXPIRED_DLR = "EXPIRED-DLR";
    /** Not delivered (for example, phone switched off or out of reach). */
    public static final String UNDELIV = "UNDELIV";
    /** Delivery failed. */
    public static final String FAILED = "FAILED";
    /** Message expired before delivery. */
    public static final String EXPIRED = "EXPIRED";
    /** Rejected by the operator (often a template or sender ID mismatch). */
    public static final String REJECTD = "REJECTD";
    /** Blocked because the recipient number is on DND. */
    public static final String DNDNUMB = "DNDNUMB";
    /** Invalid recipient mobile number. */
    public static final String INVLD_NUM = "INVLD-NUM";

    private static final Map<String, Info> KNOWN;

    static {
        Map<String, Info> m = new HashMap<>();
        m.put(DELIVRD, new Info(true, true, "Delivered"));
        m.put(AWAITED_DLR, new Info(false, false, "Sent, waiting for the delivery report"));
        m.put(EXPIRED_DLR, new Info(true, false, "No delivery report received"));
        m.put(UNDELIV, new Info(true, false, "Not delivered (phone off or out of reach)"));
        m.put(FAILED, new Info(true, false, "Failed"));
        m.put(EXPIRED, new Info(true, false, "Expired before delivery"));
        m.put(REJECTD, new Info(true, false, "Rejected by the operator (often a template or sender ID mismatch)"));
        m.put(DNDNUMB, new Info(true, false, "Blocked: the number is on DND"));
        m.put(INVLD_NUM, new Info(true, false, "Invalid number"));
        KNOWN = Collections.unmodifiableMap(m);
    }

    private SmsStatuses() {
    }

    /** Returns true when the status is a known terminal state (everything known except AWAITED-DLR). */
    public static boolean isFinal(String status) {
        Info info = lookup(status);
        return info != null && info.isFinal;
    }

    /** Returns true when the status indicates successful delivery ({@code DELIVRD}). */
    public static boolean isDelivered(String status) {
        Info info = lookup(status);
        return info != null && info.isDelivered;
    }

    /** Returns a plain-English description for known codes, or the input status as given if unknown or null. */
    public static String describe(String status) {
        if (status == null) {
            return null;
        }
        Info info = lookup(status);
        return info != null ? info.description : status;
    }

    private static Info lookup(String status) {
        if (status == null) {
            return null;
        }
        return KNOWN.get(Values.trim(status).toUpperCase(Locale.ROOT));
    }

    private static final class Info {
        final boolean isFinal;
        final boolean isDelivered;
        final String description;

        Info(boolean isFinal, boolean isDelivered, String description) {
            this.isFinal = isFinal;
            this.isDelivered = isDelivered;
            this.description = description;
        }
    }
}
