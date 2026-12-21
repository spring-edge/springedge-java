package com.springedge.whatsapp;

import com.springedge.ValidationException;
import com.springedge.internal.Json;
import com.springedge.internal.Values;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Signature verification, event parsing, and deduplication helpers for WhatsApp webhooks. */
public final class Webhooks {
    private static final Pattern HEX64 = Pattern.compile("\\A[0-9a-f]{64}\\z");
    private static final Set<String> MEDIA_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("image", "video", "audio", "document", "sticker")));
    private static final Map<String, Integer> RANK;

    static {
        Map<String, Integer> m = new HashMap<>();
        m.put("accepted", 0);
        m.put("sent", 1);
        m.put("delivered", 2);
        m.put("read", 3);
        m.put("failed", 4);
        RANK = Collections.unmodifiableMap(m);
    }

    private Webhooks() {
    }

    /** Checks the X-Hub-Signature-256 header against the raw request body text before parsing. */
    public static boolean verifySignature(String rawBody, String signatureHeader, String secret) {
        if (rawBody == null) return false;
        return verifySignature(rawBody.getBytes(StandardCharsets.UTF_8), signatureHeader, secret);
    }

    /** Checks the X-Hub-Signature-256 header against the raw request body bytes before parsing. */
    public static boolean verifySignature(byte[] rawBody, String signatureHeader, String secret) {
        if (rawBody == null || secret == null || secret.isEmpty() || signatureHeader == null) {
            return false;
        }
        String header = signatureHeader.trim();
        if (header.length() < 7 || !"sha256=".equals(header.substring(0, 7).toLowerCase(Locale.ROOT))) {
            return false;
        }
        String given = header.substring(7).toLowerCase(Locale.ROOT);
        if (!HEX64.matcher(given).matches()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = WhatsAppUtil.toHex(mac.doFinal(rawBody));
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.US_ASCII),
                    given.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }

    /** Parses a JSON webhook body string into a flat list of status and message events. */
    public static List<WebhookEvent> parse(String rawBody) {
        if (rawBody == null) {
            throw new ValidationException("Webhook body is not valid JSON");
        }
        Object parsed;
        try {
            parsed = Json.parse(rawBody);
        } catch (Json.ParseException e) {
            throw new ValidationException("Webhook body is not valid JSON");
        }
        return parseObject(parsed);
    }

    /** Parses UTF-8 webhook body bytes into a flat list of status and message events. */
    public static List<WebhookEvent> parse(byte[] rawBody) {
        if (rawBody == null) {
            throw new ValidationException("Webhook body is not valid JSON");
        }
        return parse(new String(rawBody, StandardCharsets.UTF_8));
    }

    /** Parses an already-decoded webhook payload object into a flat list of status and message events. */
    public static List<WebhookEvent> parse(Map<String, ?> payload) {
        return parseObject(payload);
    }

    private static List<WebhookEvent> parseObject(Object payload) {
        if (!Values.isMap(payload)) {
            throw new ValidationException("Webhook body is not a JSON object");
        }
        Map<String, Object> root = Values.map(payload);
        List<WebhookEvent> events = new ArrayList<>();
        if (!"whatsapp_business_account".equals(root.get("object")) || !Values.isList(root.get("entry"))) {
            return Collections.unmodifiableList(events);
        }

        for (Object entryObj : Values.list(root.get("entry"))) {
            if (!Values.isMap(entryObj)) continue;
            Map<String, Object> entry = Values.map(entryObj);
            if (!Values.isList(entry.get("changes"))) continue;
            String wabaId = Values.str(entry.get("id"));

            for (Object changeObj : Values.list(entry.get("changes"))) {
                if (!Values.isMap(changeObj)) continue;
                Map<String, Object> change = Values.map(changeObj);
                if (!"messages".equals(change.get("field")) || !Values.isMap(change.get("value"))) continue;
                Map<String, Object> value = Values.map(change.get("value"));
                Map<String, Object> meta = WhatsAppUtil.obj(value.get("metadata"));
                String phoneNumberId = Values.str(meta.get("phone_number_id"));
                String displayPhoneNumber = Values.str(meta.get("display_phone_number"));

                if (Values.isList(value.get("statuses"))) {
                    for (Object stObj : Values.list(value.get("statuses"))) {
                        if (!Values.isMap(stObj)) continue;
                        Map<String, Object> st = Values.map(stObj);
                        Map<String, Object> pricing = WhatsAppUtil.obj(st.get("pricing"));
                        Boolean billable = pricing.get("billable") instanceof Boolean
                                ? (Boolean) pricing.get("billable") : null;
                        events.add(new StatusEvent(
                                Values.str(st.get("id")),
                                Values.str(st.get("status")),
                                Values.toInt(st.get("timestamp")),
                                Values.str(st.get("recipient_id")),
                                Values.str(st.get("biz_opaque_callback_data")),
                                Values.str(pricing.get("category")),
                                billable,
                                WhatsAppUtil.normalizeErrors(st.get("errors")),
                                phoneNumberId,
                                wabaId,
                                displayPhoneNumber,
                                st));
                    }
                }

                List<Map<String, Object>> contacts = new ArrayList<>();
                if (Values.isList(value.get("contacts"))) {
                    for (Object cObj : Values.list(value.get("contacts"))) {
                        if (Values.isMap(cObj)) {
                            contacts.add(Values.map(cObj));
                        }
                    }
                }

                if (Values.isList(value.get("messages"))) {
                    for (Object mObj : Values.list(value.get("messages"))) {
                        if (!Values.isMap(mObj)) continue;
                        Map<String, Object> m = Values.map(mObj);
                        events.add(parseMessage(m, contacts, phoneNumberId, wabaId, displayPhoneNumber));
                    }
                }
            }
        }
        return Collections.unmodifiableList(events);
    }

    private static MessageEvent parseMessage(Map<String, Object> m, List<Map<String, Object>> contacts,
                                             String phoneNumberId, String wabaId, String displayPhoneNumber) {
        String type = Values.str(m.get("type"));
        String from = Values.str(m.get("from"));
        Map<String, Object> contact = null;
        for (Map<String, Object> c : contacts) {
            if (Objects.equals(Values.str(c.get("wa_id")), from)) {
                contact = c;
                break;
            }
        }
        String name = contact != null ? Values.str(WhatsAppUtil.obj(contact.get("profile")).get("name")) : null;
        String text = null;
        ButtonReply button = null;
        MediaRef media = null;
        LocationRef location = null;
        ReactionRef reaction = null;

        if ("text".equals(type)) {
            text = Values.str(WhatsAppUtil.obj(m.get("text")).get("body"));
        } else if (type != null && MEDIA_TYPES.contains(type)) {
            Map<String, Object> md = WhatsAppUtil.obj(m.get(type));
            media = new MediaRef(
                    Values.str(md.get("id")),
                    Values.str(md.get("mime_type")),
                    Values.str(md.get("sha256")),
                    Values.str(md.get("caption")),
                    Values.str(md.get("filename")));
        } else if ("button".equals(type)) {
            Map<String, Object> b = WhatsAppUtil.obj(m.get("button"));
            String id = Values.str(b.get("payload"));
            if (id == null) id = Values.str(b.get("text"));
            String title = Values.str(b.get("text"));
            if (title == null) title = Values.str(b.get("payload"));
            button = new ButtonReply(id, title);
        } else if ("interactive".equals(type)) {
            Map<String, Object> it = WhatsAppUtil.obj(m.get("interactive"));
            Map<String, Object> reply = Values.isMap(it.get("button_reply"))
                    ? Values.map(it.get("button_reply"))
                    : (Values.isMap(it.get("list_reply")) ? Values.map(it.get("list_reply")) : null);
            if (reply != null) {
                button = new ButtonReply(Values.str(reply.get("id")), Values.str(reply.get("title")));
            }
        } else if ("location".equals(type)) {
            Map<String, Object> l = WhatsAppUtil.obj(m.get("location"));
            location = new LocationRef(
                    WhatsAppUtil.toDouble(l.get("latitude")),
                    WhatsAppUtil.toDouble(l.get("longitude")),
                    Values.str(l.get("name")),
                    Values.str(l.get("address")));
        } else if ("reaction".equals(type)) {
            Map<String, Object> r = WhatsAppUtil.obj(m.get("reaction"));
            reaction = new ReactionRef(Values.str(r.get("message_id")), Values.str(r.get("emoji")));
        }

        String contextMessageId = Values.str(WhatsAppUtil.obj(m.get("context")).get("id"));
        return new MessageEvent(
                Values.str(m.get("id")),
                from,
                name,
                Values.toInt(m.get("timestamp")),
                type,
                text,
                button,
                media,
                location,
                reaction,
                contextMessageId,
                phoneNumberId,
                wabaId,
                displayPhoneNumber,
                m);
    }

    /** Verifies the webhook signature and then parses the body text into events. */
    public static List<WebhookEvent> handle(String rawBody, String signatureHeader, String secret) {
        if (!verifySignature(rawBody, signatureHeader, secret)) {
            throw new ValidationException("Webhook signature does not match");
        }
        return parse(rawBody);
    }

    /** Verifies the webhook signature and then parses the body bytes into events. */
    public static List<WebhookEvent> handle(byte[] rawBody, String signatureHeader, String secret) {
        if (!verifySignature(rawBody, signatureHeader, secret)) {
            throw new ValidationException("Webhook signature does not match");
        }
        return parse(rawBody);
    }

    /** Returns true if an incoming status moves the message forward compared to its current status. */
    public static boolean shouldApplyStatus(String current, String incoming) {
        Integer inc = incoming == null ? null : RANK.get(incoming.toLowerCase(Locale.ROOT));
        if (inc == null) return false;
        Integer curObj = current == null ? null : RANK.get(current.toLowerCase(Locale.ROOT));
        int cur = curObj == null ? 0 : curObj;
        return inc > cur;
    }

    /** Returns a deduplication key: "&lt;messageId&gt;:&lt;status&gt;" for status events or the message ID for messages. */
    public static String eventKey(WebhookEvent event) {
        if (event == null) {
            throw new ValidationException("Webhook event is missing");
        }
        if (event instanceof StatusEvent) {
            StatusEvent st = (StatusEvent) event;
            return st.getMessageId() + ":" + st.getStatus();
        }
        return String.valueOf(event.getMessageId());
    }
}
