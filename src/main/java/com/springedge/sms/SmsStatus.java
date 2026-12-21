package com.springedge.sms;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Delivery status of a single SMS message returned by {@link SmsClient#getStatus(String)} or {@link SmsClient#getGroupStatus(String)}.
 */
public final class SmsStatus {
    private final String messageId;
    private final String recipient;
    private final String status;
    private final String updatedAt;

    /** Creates an SMS delivery status record. */
    public SmsStatus(String messageId, String recipient, String status, String updatedAt) {
        this.messageId = messageId;
        this.recipient = recipient;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    /** SpringEdge message ID. */
    public String getMessageId() {
        return messageId;
    }

    /** Recipient phone number, or null if not included. */
    public String getRecipient() {
        return recipient;
    }

    /** Status code (such as {@code DELIVRD} or {@code AWAITED-DLR}), or null. */
    public String getStatus() {
        return status;
    }

    /** Timestamp when the status was last updated, or null. */
    public String getUpdatedAt() {
        return updatedAt;
    }

    /** True when the status is a known terminal state. */
    public boolean isFinal() {
        return SmsStatuses.isFinal(status);
    }

    /** True when the message was delivered. */
    public boolean isDelivered() {
        return SmsStatuses.isDelivered(status);
    }

    /** Plain-English description of the status code. */
    public String describe() {
        return SmsStatuses.describe(status);
    }

    /** Returns a map with the canonical field names ({@code messageId}, {@code recipient}, {@code status}, {@code updatedAt}). */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("messageId", messageId);
        m.put("recipient", recipient);
        m.put("status", status);
        m.put("updatedAt", updatedAt);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SmsStatus)) return false;
        SmsStatus other = (SmsStatus) o;
        return Objects.equals(messageId, other.messageId)
                && Objects.equals(recipient, other.recipient)
                && Objects.equals(status, other.status)
                && Objects.equals(updatedAt, other.updatedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, recipient, status, updatedAt);
    }

    @Override
    public String toString() {
        return "SmsStatus{messageId='" + messageId + '\''
                + ", recipient='" + recipient + '\''
                + ", status='" + status + '\''
                + ", updatedAt='" + updatedAt + '\'' + '}';
    }
}
