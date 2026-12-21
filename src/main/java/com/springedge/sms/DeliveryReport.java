package com.springedge.sms;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Parsed callback delivery report received from SpringEdge via {@link DeliveryReports#parse(Map)}.
 */
public final class DeliveryReport {
    private final String messageId;
    private final String status;
    private final String recipient;
    private final String label;

    /** Creates a delivery report. */
    public DeliveryReport(String messageId, String status, String recipient, String label) {
        this.messageId = messageId;
        this.status = status;
        this.recipient = recipient;
        this.label = label;
    }

    /** SpringEdge message ID. */
    public String getMessageId() {
        return messageId;
    }

    /** Delivery status code (for example {@code DELIVRD} or {@code UNDELIV}). */
    public String getStatus() {
        return status;
    }

    /** Recipient phone number, or null if omitted. */
    public String getRecipient() {
        return recipient;
    }

    /** Label passed when sending the SMS, or null if omitted. */
    public String getLabel() {
        return label;
    }

    /** True when the status is a known terminal state. */
    public boolean isFinal() {
        return SmsStatuses.isFinal(status);
    }

    /** True when the message was delivered. */
    public boolean isDelivered() {
        return SmsStatuses.isDelivered(status);
    }

    /** Returns a map with the canonical field names ({@code messageId}, {@code status}, {@code recipient}, {@code label}). */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("messageId", messageId);
        m.put("status", status);
        m.put("recipient", recipient);
        m.put("label", label);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeliveryReport)) return false;
        DeliveryReport other = (DeliveryReport) o;
        return Objects.equals(messageId, other.messageId)
                && Objects.equals(status, other.status)
                && Objects.equals(recipient, other.recipient)
                && Objects.equals(label, other.label);
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, status, recipient, label);
    }

    @Override
    public String toString() {
        return "DeliveryReport{messageId='" + messageId + '\''
                + ", status='" + status + '\''
                + ", recipient='" + recipient + '\''
                + ", label='" + label + '\'' + '}';
    }
}
