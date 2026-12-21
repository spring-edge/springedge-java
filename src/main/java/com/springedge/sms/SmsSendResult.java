package com.springedge.sms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The result of sending an SMS through SpringEdge.
 */
public final class SmsSendResult {
    private final String groupId;
    private final List<String> messageIds;
    private final String status;
    private final List<String> recipients;

    /** Creates an SMS send result. */
    public SmsSendResult(String groupId, List<String> messageIds, String status, List<String> recipients) {
        this.groupId = groupId;
        this.messageIds = messageIds == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(messageIds));
        this.status = status;
        this.recipients = recipients == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(recipients));
    }

    /** SpringEdge group ID for the batch, or null if omitted. */
    public String getGroupId() {
        return groupId;
    }

    /** Individual message IDs returned by SpringEdge. */
    public List<String> getMessageIds() {
        return messageIds;
    }

    /** Initial status returned by SpringEdge (often {@code AWAITED-DLR}), or null. */
    public String getStatus() {
        return status;
    }

    /** Cleaned recipient numbers that the SMS was sent to. */
    public List<String> getRecipients() {
        return recipients;
    }

    /** Returns a map with the canonical field names ({@code groupId}, {@code messageIds}, {@code status}, {@code recipients}). */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("groupId", groupId);
        m.put("messageIds", new ArrayList<>(messageIds));
        m.put("status", status);
        m.put("recipients", new ArrayList<>(recipients));
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SmsSendResult)) return false;
        SmsSendResult other = (SmsSendResult) o;
        return Objects.equals(groupId, other.groupId)
                && Objects.equals(messageIds, other.messageIds)
                && Objects.equals(status, other.status)
                && Objects.equals(recipients, other.recipients);
    }

    @Override
    public int hashCode() {
        return Objects.hash(groupId, messageIds, status, recipients);
    }

    @Override
    public String toString() {
        return "SmsSendResult{groupId='" + groupId + '\''
                + ", messageIds=" + messageIds
                + ", status='" + status + '\''
                + ", recipients=" + recipients + '}';
    }
}
