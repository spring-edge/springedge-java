package com.springedge.whatsapp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Delivery status for a single WhatsApp message returned by {@link WhatsAppClient#getStatus(String)}. */
public final class MessageStatus {
    private final String messageId;
    private final String status;
    private final Long timestamp;
    private final String recipient;
    private final String reference;
    private final String category;
    private final List<WebhookError> errors;

    /** Creates a message status object. */
    public MessageStatus(String messageId, String status, Long timestamp, String recipient,
                         String reference, String category, List<WebhookError> errors) {
        this.messageId = messageId;
        this.status = status;
        this.timestamp = timestamp;
        this.recipient = recipient;
        this.reference = reference;
        this.category = category;
        this.errors = WhatsAppUtil.copyList(errors);
    }

    /** Returns the WhatsApp message ID. */
    public String getMessageId() {
        return messageId;
    }

    /** Returns the delivery status (such as "sent", "delivered", "read", or "failed"), or null. */
    public String getStatus() {
        return status;
    }

    /** Returns the Unix timestamp in seconds, or null. */
    public Long getTimestamp() {
        return timestamp;
    }

    /** Returns the recipient WhatsApp ID, or null. */
    public String getRecipient() {
        return recipient;
    }

    /** Returns the caller reference set when sending, or null. */
    public String getReference() {
        return reference;
    }

    /** Returns the pricing category (such as "utility"), or null. */
    public String getCategory() {
        return category;
    }

    /** Returns any delivery errors reported for this message. */
    public List<WebhookError> getErrors() {
        return errors;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("messageId", messageId);
        m.put("status", status);
        m.put("timestamp", timestamp);
        m.put("recipient", recipient);
        m.put("reference", reference);
        m.put("category", category);
        List<Map<String, Object>> errList = new ArrayList<>(errors.size());
        for (WebhookError e : errors) {
            errList.add(e.toMap());
        }
        m.put("errors", errList);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MessageStatus)) return false;
        MessageStatus that = (MessageStatus) o;
        return Objects.equals(messageId, that.messageId)
                && Objects.equals(status, that.status)
                && Objects.equals(timestamp, that.timestamp)
                && Objects.equals(recipient, that.recipient)
                && Objects.equals(reference, that.reference)
                && Objects.equals(category, that.category)
                && Objects.equals(errors, that.errors);
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, status, timestamp, recipient, reference, category, errors);
    }

    @Override
    public String toString() {
        return "MessageStatus{messageId='" + messageId + "', status='" + status + "', timestamp=" + timestamp
                + ", recipient='" + recipient + "', reference='" + reference + "', category='" + category
                + "', errors=" + errors + '}';
    }
}
