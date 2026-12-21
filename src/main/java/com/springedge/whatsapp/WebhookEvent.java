package com.springedge.whatsapp;

import com.springedge.ValidationException;
import com.springedge.internal.Values;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Base type for events parsed from a WhatsApp webhook ({@link StatusEvent} or {@link MessageEvent}). */
public abstract class WebhookEvent {
    private final String kind;
    private final String phoneNumberId;
    private final String wabaId;
    private final String displayPhoneNumber;
    private final Map<String, Object> raw;

    WebhookEvent(String kind, String phoneNumberId, String wabaId, String displayPhoneNumber, Map<String, Object> raw) {
        this.kind = kind;
        this.phoneNumberId = phoneNumberId;
        this.wabaId = wabaId;
        this.displayPhoneNumber = displayPhoneNumber;
        this.raw = WhatsAppUtil.copyNullableMap(raw);
    }

    /** Builds a {@link StatusEvent} or {@link MessageEvent} from a map using the SDK's field names. */
    public static WebhookEvent fromMap(Map<String, ?> map) {
        if (map == null) {
            throw new ValidationException("Webhook event map is missing");
        }
        String kind = Values.str(map.get("kind"));
        String phoneNumberId = Values.str(map.get("phoneNumberId"));
        String wabaId = Values.str(map.get("wabaId"));
        String displayPhoneNumber = Values.str(map.get("displayPhoneNumber"));
        Object rawObj = map.get("raw");
        Map<String, Object> raw = Values.isMap(rawObj) ? Values.map(rawObj) : null;

        if ("status".equals(kind)) {
            List<WebhookError> errors = new ArrayList<>();
            Object errObj = map.get("errors");
            if (Values.isList(errObj)) {
                for (Object item : Values.list(errObj)) {
                    if (Values.isMap(item)) {
                        errors.add(WebhookError.fromMap(Values.map(item)));
                    }
                }
            }
            Boolean billable = map.get("billable") instanceof Boolean ? (Boolean) map.get("billable") : null;
            return new StatusEvent(
                    Values.str(map.get("messageId")),
                    Values.str(map.get("status")),
                    Values.toInt(map.get("timestamp")),
                    Values.str(map.get("recipient")),
                    Values.str(map.get("reference")),
                    Values.str(map.get("category")),
                    billable,
                    errors,
                    phoneNumberId,
                    wabaId,
                    displayPhoneNumber,
                    raw);
        }
        if ("message".equals(kind)) {
            Object buttonObj = map.get("button");
            Object mediaObj = map.get("media");
            Object locObj = map.get("location");
            Object reactObj = map.get("reaction");
            return new MessageEvent(
                    Values.str(map.get("messageId")),
                    Values.str(map.get("from")),
                    Values.str(map.get("name")),
                    Values.toInt(map.get("timestamp")),
                    Values.str(map.get("type")),
                    Values.str(map.get("text")),
                    Values.isMap(buttonObj) ? ButtonReply.fromMap(Values.map(buttonObj)) : null,
                    Values.isMap(mediaObj) ? MediaRef.fromMap(Values.map(mediaObj)) : null,
                    Values.isMap(locObj) ? LocationRef.fromMap(Values.map(locObj)) : null,
                    Values.isMap(reactObj) ? ReactionRef.fromMap(Values.map(reactObj)) : null,
                    Values.str(map.get("contextMessageId")),
                    phoneNumberId,
                    wabaId,
                    displayPhoneNumber,
                    raw);
        }
        throw new ValidationException("Unknown webhook event kind: " + kind);
    }

    /** Returns "status" or "message". */
    public String getKind() {
        return kind;
    }

    /** Returns the WhatsApp message ID associated with this event, or null. */
    public abstract String getMessageId();

    /** Returns the receiving business phone number ID, or null. */
    public String getPhoneNumberId() {
        return phoneNumberId;
    }

    /** Returns the WhatsApp Business Account ID, or null. */
    public String getWabaId() {
        return wabaId;
    }

    /** Returns the receiving display phone number, or null. */
    public String getDisplayPhoneNumber() {
        return displayPhoneNumber;
    }

    /** Returns the raw webhook object for this event, or null when constructed from a map. */
    public Map<String, Object> getRaw() {
        return raw;
    }

    /** Returns a map representation using the SDK's standard field names without {@code raw}. */
    public abstract Map<String, Object> toMap();
}
