package com.springedge.whatsapp;

import com.springedge.internal.Values;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Emoji reaction details in an incoming {@link MessageEvent}. */
public final class ReactionRef {
    private final String messageId;
    private final String emoji;

    /** Creates a reaction reference. */
    public ReactionRef(String messageId, String emoji) {
        this.messageId = messageId;
        this.emoji = emoji;
    }

    static ReactionRef fromMap(Map<String, ?> map) {
        return new ReactionRef(Values.str(map.get("messageId")), Values.str(map.get("emoji")));
    }

    /** Returns the message ID that was reacted to, or null. */
    public String getMessageId() {
        return messageId;
    }

    /** Returns the reaction emoji (empty when a reaction was removed), or null. */
    public String getEmoji() {
        return emoji;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("messageId", messageId);
        m.put("emoji", emoji);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReactionRef)) return false;
        ReactionRef that = (ReactionRef) o;
        return Objects.equals(messageId, that.messageId) && Objects.equals(emoji, that.emoji);
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, emoji);
    }

    @Override
    public String toString() {
        return "ReactionRef{messageId='" + messageId + "', emoji='" + emoji + "'}";
    }
}
