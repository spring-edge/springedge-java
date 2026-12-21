package com.springedge.whatsapp;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Result of sending a WhatsApp message. */
public final class SendResult {
    private final String messageId;
    private final String waId;
    private final String input;
    private final String messageStatus;

    /** Creates a send result. */
    public SendResult(String messageId, String waId, String input, String messageStatus) {
        this.messageId = messageId;
        this.waId = waId;
        this.input = input;
        this.messageStatus = messageStatus;
    }

    /** Returns the WhatsApp message ID (wamid). */
    public String getMessageId() {
        return messageId;
    }

    /** Returns the recipient's WhatsApp ID, or null. */
    public String getWaId() {
        return waId;
    }

    /** Returns the normalized input phone number echoed by the API, or null. */
    public String getInput() {
        return input;
    }

    /** Returns the initial message status (such as "accepted" for templates), or null. */
    public String getMessageStatus() {
        return messageStatus;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("messageId", messageId);
        m.put("waId", waId);
        m.put("input", input);
        m.put("messageStatus", messageStatus);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SendResult)) return false;
        SendResult that = (SendResult) o;
        return Objects.equals(messageId, that.messageId)
                && Objects.equals(waId, that.waId)
                && Objects.equals(input, that.input)
                && Objects.equals(messageStatus, that.messageStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, waId, input, messageStatus);
    }

    @Override
    public String toString() {
        return "SendResult{messageId='" + messageId + "', waId='" + waId
                + "', input='" + input + "', messageStatus='" + messageStatus + "'}";
    }
}
