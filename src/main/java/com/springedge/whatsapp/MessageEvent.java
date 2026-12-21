package com.springedge.whatsapp;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Incoming customer message parsed from a WhatsApp webhook. */
public final class MessageEvent extends WebhookEvent {
    private final String messageId;
    private final String from;
    private final String name;
    private final Long timestamp;
    private final String type;
    private final String text;
    private final ButtonReply button;
    private final MediaRef media;
    private final LocationRef location;
    private final ReactionRef reaction;
    private final String contextMessageId;

    /** Creates an incoming message webhook event. */
    public MessageEvent(String messageId, String from, String name, Long timestamp, String type,
                        String text, ButtonReply button, MediaRef media, LocationRef location,
                        ReactionRef reaction, String contextMessageId,
                        String phoneNumberId, String wabaId, String displayPhoneNumber, Map<String, Object> raw) {
        super("message", phoneNumberId, wabaId, displayPhoneNumber, raw);
        this.messageId = messageId;
        this.from = from;
        this.name = name;
        this.timestamp = timestamp;
        this.type = type;
        this.text = text;
        this.button = button;
        this.media = media;
        this.location = location;
        this.reaction = reaction;
        this.contextMessageId = contextMessageId;
    }

    @Override
    public String getMessageId() {
        return messageId;
    }

    /** Returns the sender's phone number / WhatsApp ID, or null. */
    public String getFrom() {
        return from;
    }

    /** Returns the sender's profile name, or null. */
    public String getName() {
        return name;
    }

    /** Returns the Unix timestamp in seconds, or null. */
    public Long getTimestamp() {
        return timestamp;
    }

    /** Returns the message type (such as "text", "image", "interactive", or "location"), or null. */
    public String getType() {
        return type;
    }

    /** Returns the text body when type is "text", or null. */
    public String getText() {
        return text;
    }

    /** Returns the button or list reply details, or null. */
    public ButtonReply getButton() {
        return button;
    }

    /** Returns the attached media details, or null. */
    public MediaRef getMedia() {
        return media;
    }

    /** Returns the shared location details, or null. */
    public LocationRef getLocation() {
        return location;
    }

    /** Returns the reaction details, or null. */
    public ReactionRef getReaction() {
        return reaction;
    }

    /** Returns the ID of the message this customer replied to, or null. */
    public String getContextMessageId() {
        return contextMessageId;
    }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", getKind());
        m.put("messageId", messageId);
        m.put("from", from);
        m.put("name", name);
        m.put("timestamp", timestamp);
        m.put("type", type);
        m.put("text", text);
        m.put("button", button == null ? null : button.toMap());
        m.put("media", media == null ? null : media.toMap());
        m.put("location", location == null ? null : location.toMap());
        m.put("reaction", reaction == null ? null : reaction.toMap());
        m.put("contextMessageId", contextMessageId);
        m.put("phoneNumberId", getPhoneNumberId());
        m.put("wabaId", getWabaId());
        m.put("displayPhoneNumber", getDisplayPhoneNumber());
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MessageEvent)) return false;
        MessageEvent that = (MessageEvent) o;
        return Objects.equals(messageId, that.messageId)
                && Objects.equals(from, that.from)
                && Objects.equals(name, that.name)
                && Objects.equals(timestamp, that.timestamp)
                && Objects.equals(type, that.type)
                && Objects.equals(text, that.text)
                && Objects.equals(button, that.button)
                && Objects.equals(media, that.media)
                && Objects.equals(location, that.location)
                && Objects.equals(reaction, that.reaction)
                && Objects.equals(contextMessageId, that.contextMessageId)
                && Objects.equals(getPhoneNumberId(), that.getPhoneNumberId())
                && Objects.equals(getWabaId(), that.getWabaId())
                && Objects.equals(getDisplayPhoneNumber(), that.getDisplayPhoneNumber());
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, from, name, timestamp, type, text, button, media, location,
                reaction, contextMessageId, getPhoneNumberId(), getWabaId(), getDisplayPhoneNumber());
    }

    @Override
    public String toString() {
        return "MessageEvent{messageId='" + messageId + "', from='" + from + "', name='" + name
                + "', timestamp=" + timestamp + ", type='" + type + "', text='" + text
                + "', button=" + button + ", media=" + media + ", location=" + location
                + ", reaction=" + reaction + ", contextMessageId='" + contextMessageId + "'}";
    }
}
