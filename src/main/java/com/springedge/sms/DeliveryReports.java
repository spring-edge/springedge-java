package com.springedge.sms;

import com.springedge.ValidationException;
import com.springedge.internal.Values;

import java.util.Map;

/**
 * Parses GET query parameters sent by SpringEdge to an SMS delivery report callback URL.
 */
public final class DeliveryReports {
    private DeliveryReports() {
    }

    /**
     * Parses delivery report query parameters ({@code messageid}, {@code status}, {@code recipient}, {@code label}).
     * Supports both {@code Map<String, String>} and servlet {@code Map<String, String[]>} (using the first value).
     */
    public static DeliveryReport parse(Map<String, ?> queryParams) {
        if (queryParams == null) {
            throw new ValidationException("Delivery report parameters are missing");
        }
        String messageId = firstParam(queryParams, "messageid");
        if (messageId == null) {
            throw new ValidationException("Delivery report messageid is missing");
        }
        String status = firstParam(queryParams, "status");
        if (status == null) {
            throw new ValidationException("Delivery report status is missing");
        }
        String recipient = firstParam(queryParams, "recipient");
        String label = firstParam(queryParams, "label");
        return new DeliveryReport(messageId, status, recipient, label);
    }

    private static String firstParam(Map<String, ?> params, String key) {
        Object v = params.get(key);
        String raw = null;
        if (v instanceof String) {
            raw = (String) v;
        } else if (v instanceof String[]) {
            String[] arr = (String[]) v;
            if (arr.length > 0) {
                raw = arr[0];
            }
        }
        if (raw == null || Values.isBlank(raw)) {
            return null;
        }
        return Values.trim(raw);
    }
}
