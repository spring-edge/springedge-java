package com.springedge.whatsapp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Delivery status update parsed from a WhatsApp webhook. */
public final class StatusEvent extends WebhookEvent {
    private final String messageId;
    private final String status;
    private final Long timestamp;
    private final String recipient;
    private final String reference;
    private final String category;
    private final Boolean billable;
    private final List<WebhookError> errors;

    /** Creates a status webhook event. */
    public StatusEvent(String messageId, String status, Long timestamp, String recipient,
                       String reference, String category, Boolean billable, List<WebhookError> errors,
                       String phoneNumberId, String wabaId, String displayPhoneNumber, Map<String, Object> raw) {
        super("status", phoneNumberId, wabaId, displayPhoneNumber, raw);
        this.messageId = messageId;
        this.status = status;
        this.timestamp = timestamp;
        this.recipient = recipient;
        this.reference = reference;
        this.category = category;
        this.billable = billable;
        this.errors = WhatsAppUtil.copyList(errors);
    }

    @Override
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

    /** Returns the recipient phone number / WhatsApp ID, or null. */
    public String getRecipient() {
        return recipient;
    }

    /** Returns the caller reference set when sending, or null. */
    public String getReference() {
        return reference;
    }

    /** Returns the pricing category, or null. */
    public String getCategory() {
        return category;
    }

    /** Returns whether the message is billable, or null. */
    public Boolean getBillable() {
        return billable;
    }

    /** Returns any delivery errors reported with this status. */
    public List<WebhookError> getErrors() {
        return errors;
    }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", getKind());
        m.put("messageId", messageId);
        m.put("status", status);
        m.put("timestamp", timestamp);
        m.put("recipient", recipient);
        m.put("reference", reference);
        m.put("category", category);
        m.put("billable", billable);
        List<Map<String, Object>> errList = new ArrayList<>(errors.size());
        for (WebhookError e : errors) {
            errList.add(e.toMap());
        }
        m.put("errors", errList);
        m.put("phoneNumberId", getPhoneNumberId());
        m.put("wabaId", getWabaId());
        m.put("displayPhoneNumber", getDisplayPhoneNumber());
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StatusEvent)) return false;
        StatusEvent that = (StatusEvent) o;
        return Objects.equals(messageId, that.messageId)
                && Objects.equals(status, that.status)
                && Objects.equals(timestamp, that.timestamp)
                && Objects.equals(recipient, that.recipient)
                && Objects.equals(reference, that.reference)
                && Objects.equals(category, that.category)
                && Objects.equals(billable, that.billable)
                && Objects.equals(errors, that.errors)
                && Objects.equals(getPhoneNumberId(), that.getPhoneNumberId())
                && Objects.equals(getWabaId(), that.getWabaId())
                && Objects.equals(getDisplayPhoneNumber(), that.getDisplayPhoneNumber());
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, status, timestamp, recipient, reference, category, billable,
                errors, getPhoneNumberId(), getWabaId(), getDisplayPhoneNumber());
    }

    @Override
    public String toString() {
        return "StatusEvent{messageId='" + messageId + "', status='" + status + "', timestamp=" + timestamp
                + ", recipient='" + recipient + "', reference='" + reference + "', category='" + category
                + "', billable=" + billable + ", errors=" + errors + '}';
    }
}
