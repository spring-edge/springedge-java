package com.springedge.whatsapp;

import com.springedge.Phone;
import com.springedge.SpringEdgeException;
import com.springedge.ValidationException;
import com.springedge.http.HttpResponse;
import com.springedge.internal.Http;
import com.springedge.internal.Json;
import com.springedge.internal.Values;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Client for the SpringEdge WhatsApp Cloud API. */
public final class WhatsAppClient {
    /** Default base URL for the SpringEdge WhatsApp API. */
    public static final String DEFAULT_BASE_URL = "https://web.springedge.com/api/whatsapp/v1";
    /** Maximum media upload size in bytes (10 MB). */
    public static final int MAX_UPLOAD_BYTES = 10 * 1024 * 1024;
    /** Supported media message types for {@link #sendMedia(String, String, Media)}. */
    public static final List<String> MEDIA_TYPES = Collections.unmodifiableList(
            Arrays.asList("image", "document", "video", "audio", "sticker"));
    /** Supported MIME types for {@link #uploadMedia(byte[], String, String)}. */
    public static final List<String> UPLOAD_MIME_TYPES = Collections.unmodifiableList(Arrays.asList(
            "image/jpeg", "image/png", "application/pdf", "text/plain",
            "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "video/mp4", "video/3gpp", "audio/mpeg", "audio/mp4", "audio/aac", "audio/amr", "audio/ogg"));

    private static final List<String> TEMPLATE_STATUSES = Collections.unmodifiableList(
            Arrays.asList("APPROVED", "PENDING", "REJECTED", "PAUSED"));
    private static final Pattern HTTPS_URL = Pattern.compile("\\Ahttps://\\S+\\z", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTTP_URL = Pattern.compile("\\Ahttps?://\\S+\\z", Pattern.CASE_INSENSITIVE);
    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("\\A[\\x21-\\x7E]{1,100}\\z");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String apiKey;
    private final String phoneNumberId;
    private final String wabaId;
    private final String baseUrl;
    private final Http http;
    private final String userAgent;

    /** Creates a WhatsApp client from the given configuration. */
    public WhatsAppClient(WhatsAppConfig config) {
        if (config == null) {
            throw new ValidationException("API key is missing");
        }
        this.apiKey = config.getApiKey();
        this.phoneNumberId = config.getPhoneNumberId();
        this.wabaId = config.getWabaId();
        this.baseUrl = config.getBaseUrl();
        this.http = new Http(config.getTransport(), config.getSleeper(), config.getTimeoutMs(), config.getMaxRetries());
        this.userAgent = config.getUserAgent();
    }

    /** Returns the configured WhatsApp phone number ID, or null if not set. */
    public String getPhoneNumberId() {
        return phoneNumberId;
    }

    /** Returns the configured WhatsApp Business Account ID, or null if not set. */
    public String getWabaId() {
        return wabaId;
    }

    // ------------------------------------------------------------------ sending

    /** Sends a raw Meta-format message payload. */
    public SendResult send(Map<String, Object> payload) {
        return send(payload, null);
    }

    /** Sends a raw Meta-format message payload with optional idempotency, reference, and reply settings. */
    public SendResult send(Map<String, Object> payload, SendOptions options) {
        String pnid = needPhoneNumberId();
        if (payload == null) {
            throw new ValidationException("Message must be an object");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("messaging_product", "whatsapp");
        body.put("to", Phone.normalize(payload.get("to")));
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String key = entry.getKey();
            if (!"messaging_product".equals(key) && !"to".equals(key)) {
                body.put(key, entry.getValue());
            }
        }
        String idem = applyOptions(body, options);
        HttpResponse res = request("POST", "/" + WhatsAppUtil.enc(pnid) + "/messages", body, null, null, idem, null);
        Object json = Json.parseOrInvalid(res.bodyText());
        Map<String, Object> msg = null;
        if (Values.isMap(json) && Values.isList(Values.map(json).get("messages"))) {
            List<Object> msgs = Values.list(Values.map(json).get("messages"));
            if (!msgs.isEmpty() && Values.isMap(msgs.get(0))) {
                msg = Values.map(msgs.get(0));
            }
        }
        String id = msg != null ? Values.str(msg.get("id")) : null;
        if (msg == null || id == null || id.isEmpty()) {
            throw new SpringEdgeException(
                    "The reply had no message ID: the message may or may not have been sent",
                    SpringEdgeException.ErrorKind.UNKNOWN,
                    null,
                    res.getStatus(),
                    null,
                    null,
                    null);
        }
        Map<String, Object> contact = Collections.emptyMap();
        if (Values.isList(Values.map(json).get("contacts"))) {
            List<Object> contacts = Values.list(Values.map(json).get("contacts"));
            if (!contacts.isEmpty() && Values.isMap(contacts.get(0))) {
                contact = Values.map(contacts.get(0));
            }
        }
        return new SendResult(
                id,
                Values.str(contact.get("wa_id")),
                Values.str(contact.get("input")),
                Values.str(msg.get("message_status")));
    }

    /** Sends an approved template message without dynamic components. */
    public SendResult sendTemplate(String to, String name, String language) {
        return sendTemplate(to, name, language, null, null);
    }

    /** Sends an approved template message without dynamic components using send options. */
    public SendResult sendTemplate(String to, String name, String language, SendOptions options) {
        return sendTemplate(to, name, language, null, options);
    }

    /** Sends an approved template message with prebuilt components. */
    public SendResult sendTemplate(String to, String name, String language, List<Map<String, Object>> components) {
        return sendTemplate(to, name, language, components, null);
    }

    /** Sends an approved template message with prebuilt components and send options. */
    public SendResult sendTemplate(String to, String name, String language,
                                   List<Map<String, Object>> components, SendOptions options) {
        Values.requireText(name, "Template name", 512);
        Values.requireText(language, "Template language", 20);
        Map<String, Object> lang = new LinkedHashMap<>();
        lang.put("code", language.trim());
        Map<String, Object> template = new LinkedHashMap<>();
        template.put("name", name.trim());
        template.put("language", lang);
        if (components != null && !components.isEmpty()) {
            template.put("components", components);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "template");
        payload.put("template", template);
        return send(payload, options);
    }

    /** Validates template values against a template definition and sends the message. */
    public SendResult sendTemplateWithValues(String to, Map<String, Object> template, TemplateValues values) {
        return sendTemplateWithValues(to, template, values, null);
    }

    /** Validates template values against a template definition and sends the message with options. */
    public SendResult sendTemplateWithValues(String to, Map<String, Object> template,
                                             TemplateValues values, SendOptions options) {
        if (template != null && template.get("status") != null) {
            String status = WhatsAppUtil.asRawString(template.get("status"));
            if (!"APPROVED".equals(status.toUpperCase(Locale.ROOT))) {
                throw new ValidationException(
                        "Template \"" + template.get("name") + "\" is " + status + ", not APPROVED");
            }
        }
        Phone.normalize(to);
        List<Map<String, Object>> components = Templates.buildComponents(template, values);
        String name = String.valueOf(template.get("name"));
        String lang = Values.str(template.get("language"));
        if (lang == null) lang = "";
        return sendTemplate(to, name, lang, components, options);
    }

    /** Sends a free-form text message within the 24-hour customer care window. */
    public SendResult sendText(String to, String body) {
        return sendText(to, body, null);
    }

    /** Sends a free-form text message with send options within the 24-hour customer care window. */
    public SendResult sendText(String to, String body, SendOptions options) {
        Values.requireText(body, "Text", 4096);
        Map<String, Object> text = new LinkedHashMap<>();
        text.put("body", body);
        if (options != null && options.getPreviewUrl() != null) {
            text.put("preview_url", options.getPreviewUrl());
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "text");
        payload.put("text", text);
        return send(payload, options);
    }

    /** Sends an image, document, video, audio, or sticker message by HTTPS link or uploaded media ID. */
    public SendResult sendMedia(String to, String type, Media media) {
        return sendMedia(to, type, media, null);
    }

    /** Sends a media message with send options. */
    public SendResult sendMedia(String to, String type, Media media, SendOptions options) {
        if (type == null || !MEDIA_TYPES.contains(type)) {
            throw new ValidationException("Media type must be one of " + String.join(", ", MEDIA_TYPES));
        }
        if (media == null) {
            throw new ValidationException("Media must be an object");
        }
        boolean hasLink = media.getLink() != null;
        boolean hasId = media.getId() != null;
        if (hasLink == hasId) {
            throw new ValidationException("Give exactly one of link or id");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        if (hasLink) {
            if (!HTTPS_URL.matcher(media.getLink()).matches()) {
                throw new ValidationException("Media link must be a public https:// address");
            }
            out.put("link", media.getLink());
        } else {
            if ("sticker".equals(type)) {
                throw new ValidationException("Send stickers by link");
            }
            String id = media.getId();
            if (id.trim().isEmpty()) {
                throw new ValidationException("Media id is empty");
            }
            out.put("id", id);
        }
        if (media.getFilename() != null) {
            if (!"document".equals(type)) {
                throw new ValidationException("filename is only for documents");
            }
            out.put("filename", Values.requireText(media.getFilename(), "filename", 240));
        }
        if (media.getCaption() != null) {
            if ("audio".equals(type) || "sticker".equals(type)) {
                throw new ValidationException("A caption can't be sent with " + type);
            }
            out.put("caption", Values.requireText(media.getCaption(), "Caption", 1024));
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", type);
        payload.put(type, out);
        return send(payload, options);
    }

    /** Sends an interactive message with 1 to 3 quick-reply buttons. */
    public SendResult sendButtons(String to, String body, List<Button> buttons) {
        return sendButtons(to, body, buttons, null);
    }

    /** Sends an interactive message with 1 to 3 quick-reply buttons and send options. */
    public SendResult sendButtons(String to, String body, List<Button> buttons, SendOptions options) {
        Values.requireText(body, "Text", 1024);
        if (buttons == null || buttons.isEmpty() || buttons.size() > 3) {
            throw new ValidationException("Give 1 to 3 buttons");
        }
        Set<String> ids = new HashSet<>();
        Set<String> titles = new HashSet<>();
        List<Map<String, Object>> list = new ArrayList<>(buttons.size());
        for (int i = 0; i < buttons.size(); i++) {
            Button b = buttons.get(i);
            if (b == null) {
                throw new ValidationException("Button " + (i + 1) + " must be {id, title}");
            }
            String id = Values.requireText(b.getId(), "Button " + (i + 1) + " id", 256);
            String title = Values.requireText(b.getTitle(), "Button " + (i + 1) + " title", 20);
            if (!ids.add(id)) {
                throw new ValidationException("Button id \"" + id + "\" is used twice");
            }
            if (!titles.add(title)) {
                throw new ValidationException("Button title \"" + title + "\" is used twice");
            }
            Map<String, Object> reply = new LinkedHashMap<>();
            reply.put("id", id);
            reply.put("title", title);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", "reply");
            item.put("reply", reply);
            list.add(item);
        }
        String[] hf = validateHeaderFooter(options);
        Map<String, Object> interactive = new LinkedHashMap<>();
        interactive.put("type", "button");
        putHeader(interactive, hf[0]);
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("text", body);
        interactive.put("body", bodyMap);
        putFooter(interactive, hf[1]);
        Map<String, Object> action = new LinkedHashMap<>();
        action.put("buttons", list);
        interactive.put("action", action);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "interactive");
        payload.put("interactive", interactive);
        return send(payload, options);
    }

    /** Sends an interactive list menu with up to 10 rows in total. */
    public SendResult sendList(String to, String body, String buttonLabel, List<ListSection> sections) {
        return sendList(to, body, buttonLabel, sections, null);
    }

    /** Sends an interactive list menu with send options. */
    public SendResult sendList(String to, String body, String buttonLabel,
                               List<ListSection> sections, SendOptions options) {
        Values.requireText(body, "Text", 4096);
        Values.requireText(buttonLabel, "List button label", 20);
        if (sections == null || sections.isEmpty() || sections.size() > 10) {
            throw new ValidationException("Give 1 to 10 sections");
        }
        Set<String> ids = new HashSet<>();
        int total = 0;
        List<Map<String, Object>> out = new ArrayList<>(sections.size());
        for (int si = 0; si < sections.size(); si++) {
            ListSection sec = sections.get(si);
            if (sec == null || sec.getRows() == null || sec.getRows().isEmpty()) {
                throw new ValidationException("Section " + (si + 1) + " needs rows");
            }
            Map<String, Object> section = new LinkedHashMap<>();
            String title = WhatsAppUtil.optionalText(sec.getTitle(), "Section " + (si + 1) + " title", 24);
            if (title != null) {
                section.put("title", title);
            } else if (sections.size() > 1) {
                throw new ValidationException("Every section needs a title when there is more than one");
            }
            List<Map<String, Object>> rowsOut = new ArrayList<>(sec.getRows().size());
            for (int ri = 0; ri < sec.getRows().size(); ri++) {
                total++;
                ListRow r = sec.getRows().get(ri);
                if (r == null) {
                    throw new ValidationException("Row " + (ri + 1) + " must be {id, title}");
                }
                String id = Values.requireText(r.getId(), "Row " + (ri + 1) + " id", 200);
                if (!ids.add(id)) {
                    throw new ValidationException("Row id \"" + id + "\" is used twice");
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", id);
                row.put("title", Values.requireText(r.getTitle(), "Row " + (ri + 1) + " title", 24));
                String d = WhatsAppUtil.optionalText(r.getDescription(), "Row " + (ri + 1) + " description", 72);
                if (d != null) {
                    row.put("description", d);
                }
                rowsOut.add(row);
            }
            section.put("rows", rowsOut);
            out.add(section);
        }
        if (total > 10) {
            throw new ValidationException("A list can have at most 10 rows in all");
        }
        String[] hf = validateHeaderFooter(options);
        Map<String, Object> interactive = new LinkedHashMap<>();
        interactive.put("type", "list");
        putHeader(interactive, hf[0]);
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("text", body);
        interactive.put("body", bodyMap);
        putFooter(interactive, hf[1]);
        Map<String, Object> action = new LinkedHashMap<>();
        action.put("button", buttonLabel);
        action.put("sections", out);
        interactive.put("action", action);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "interactive");
        payload.put("interactive", interactive);
        return send(payload, options);
    }

    /** Sends a message with a single call-to-action URL button. */
    public SendResult sendLinkButton(String to, String body, String displayText, String url) {
        return sendLinkButton(to, body, displayText, url, null);
    }

    /** Sends a message with a single call-to-action URL button and send options. */
    public SendResult sendLinkButton(String to, String body, String displayText, String url, SendOptions options) {
        Values.requireText(body, "Text", 1024);
        Values.requireText(displayText, "Button text", 20);
        if (url == null || !HTTP_URL.matcher(url).matches()) {
            throw new ValidationException("Button link must start with https://");
        }
        String[] hf = validateHeaderFooter(options);
        Map<String, Object> interactive = new LinkedHashMap<>();
        interactive.put("type", "cta_url");
        putHeader(interactive, hf[0]);
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("text", body);
        interactive.put("body", bodyMap);
        putFooter(interactive, hf[1]);
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("display_text", displayText);
        parameters.put("url", url);
        Map<String, Object> action = new LinkedHashMap<>();
        action.put("name", "cta_url");
        action.put("parameters", parameters);
        interactive.put("action", action);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "interactive");
        payload.put("interactive", interactive);
        return send(payload, options);
    }

    /** Sends a geographic location pin. */
    public SendResult sendLocation(String to, Location location) {
        return sendLocation(to, location, null);
    }

    /** Sends a geographic location pin with send options. */
    public SendResult sendLocation(String to, Location location, SendOptions options) {
        if (location == null) {
            throw new ValidationException("Location must be an object");
        }
        double latitude = location.getLatitude();
        double longitude = location.getLongitude();
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new ValidationException("Latitude must be between -90 and 90");
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new ValidationException("Longitude must be between -180 and 180");
        }
        Map<String, Object> loc = new LinkedHashMap<>();
        loc.put("latitude", latitude);
        loc.put("longitude", longitude);
        String name = WhatsAppUtil.optionalText(location.getName(), "Location name", 1000);
        String address = WhatsAppUtil.optionalText(location.getAddress(), "Location address", 1000);
        if (name != null) loc.put("name", name);
        if (address != null) loc.put("address", address);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "location");
        payload.put("location", loc);
        return send(payload, options);
    }

    /** Sends one or more contact cards in WhatsApp contacts format. */
    public SendResult sendContacts(String to, List<Map<String, Object>> contacts) {
        return sendContacts(to, contacts, null);
    }

    /** Sends one or more contact cards with send options. */
    public SendResult sendContacts(String to, List<Map<String, Object>> contacts, SendOptions options) {
        if (contacts == null || contacts.isEmpty()) {
            throw new ValidationException("Give at least one contact");
        }
        for (int i = 0; i < contacts.size(); i++) {
            Map<String, Object> c = contacts.get(i);
            if (c == null || !Values.isMap(c.get("name"))) {
                throw new ValidationException("Contact " + (i + 1) + " needs name.formatted_name");
            }
            Object formatted = Values.map(c.get("name")).get("formatted_name");
            if (!(formatted instanceof String) || ((String) formatted).trim().isEmpty()) {
                throw new ValidationException("Contact " + (i + 1) + " needs name.formatted_name");
            }
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "contacts");
        payload.put("contacts", contacts);
        return send(payload, options);
    }

    /** Sends an emoji reaction to a customer's message, or an empty string to remove a reaction. */
    public SendResult sendReaction(String to, String messageId, String emoji) {
        return sendReaction(to, messageId, emoji, null);
    }

    /** Sends an emoji reaction to a customer's message with send options. */
    public SendResult sendReaction(String to, String messageId, String emoji, SendOptions options) {
        Values.requireText(messageId, "Message id", 512);
        Values.requireText(emoji, "Emoji", 10, true);
        Map<String, Object> reaction = new LinkedHashMap<>();
        reaction.put("message_id", messageId);
        reaction.put("emoji", emoji);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("type", "reaction");
        payload.put("reaction", reaction);
        return send(payload, options);
    }

    /** Marks a customer's message (and earlier messages) as read. */
    public boolean markRead(String messageId) {
        String pnid = needPhoneNumberId();
        Values.requireText(messageId, "Message id", 512);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("messaging_product", "whatsapp");
        body.put("status", "read");
        body.put("message_id", messageId);
        HttpResponse res = request("POST", "/" + WhatsAppUtil.enc(pnid) + "/messages", body, null, null, null, null);
        Object json = Json.parseOrInvalid(res.bodyText());
        return Values.isMap(json) && Boolean.TRUE.equals(Values.map(json).get("success"));
    }

    // ------------------------------------------------------------------ files

    /** Uploads a media file (up to 10 MB) and returns a media ID valid for 30 days. */
    public String uploadMedia(byte[] data, String filename, String mimeType) {
        String pnid = needPhoneNumberId();
        if (data == null || data.length == 0) {
            throw new ValidationException("The file is empty");
        }
        if (data.length > MAX_UPLOAD_BYTES) {
            throw new ValidationException("Files can be up to 10 MB");
        }
        Values.requireText(filename, "File name", 240);
        for (int i = 0; i < filename.length(); i++) {
            char c = filename.charAt(i);
            if (c == '"' || c == '\r' || c == '\n' || c == '\\') {
                throw new ValidationException("File name has a character that is not allowed (\" \\ or a line break)");
            }
        }
        String mime = "";
        if (mimeType != null) {
            int semi = mimeType.indexOf(';');
            mime = (semi >= 0 ? mimeType.substring(0, semi) : mimeType).trim().toLowerCase(Locale.ROOT);
        }
        if (!UPLOAD_MIME_TYPES.contains(mime)) {
            throw new ValidationException("File type \"" + mimeType + "\" can't be uploaded (stickers go by link)");
        }

        byte[] rnd = new byte[16];
        RANDOM.nextBytes(rnd);
        String boundary = "----SpringEdgeWhatsApp" + WhatsAppUtil.toHex(rnd);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeUtf8(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"messaging_product\"\r\n\r\nwhatsapp\r\n");
        writeUtf8(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"type\"\r\n\r\n" + mime + "\r\n");
        writeUtf8(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                + filename + "\"\r\nContent-Type: " + mime + "\r\n\r\n");
        out.write(data, 0, data.length);
        writeUtf8(out, "\r\n--" + boundary + "--\r\n");

        HttpResponse res = request(
                "POST",
                "/" + WhatsAppUtil.enc(pnid) + "/media",
                null,
                out.toByteArray(),
                "multipart/form-data; boundary=" + boundary,
                null,
                null);
        Object json = Json.parseOrInvalid(res.bodyText());
        String id = Values.isMap(json) ? Values.str(Values.map(json).get("id")) : null;
        if (id == null || id.isEmpty()) {
            throw new SpringEdgeException(
                    "The upload reply had no file id",
                    SpringEdgeException.ErrorKind.UNKNOWN,
                    null,
                    res.getStatus(),
                    null,
                    null,
                    null);
        }
        return id;
    }

    /** Retrieves metadata for an uploaded or received media file. */
    public MediaInfo getMedia(String mediaId) {
        Values.requireText(mediaId, "Media id", 256);
        HttpResponse res = request("GET", "/" + WhatsAppUtil.enc(mediaId), null, null, null, null, null);
        Map<String, Object> o = WhatsAppUtil.obj(Json.parseOrInvalid(res.bodyText()));
        String id = Values.str(o.get("id"));
        return new MediaInfo(
                id == null ? mediaId : id,
                Values.str(o.get("url")),
                Values.str(o.get("mime_type")),
                Values.str(o.get("sha256")),
                Values.toInt(o.get("file_size")));
    }

    /** Downloads the raw bytes of a media file sent by a customer. */
    public byte[] downloadMedia(String mediaId) {
        Values.requireText(mediaId, "Media id", 256);
        HttpResponse res = request("GET", "/media/" + WhatsAppUtil.enc(mediaId), null, null, null, null, "*/*");
        return res.getBody();
    }

    // ------------------------------------------------------------------ look-ups

    /** Fetches the delivery status of a sent message. */
    public MessageStatus getStatus(String messageId) {
        Values.requireText(messageId, "Message id", 512);
        HttpResponse res = request("GET", "/messages/" + WhatsAppUtil.enc(messageId), null, null, null, null, null);
        Map<String, Object> o = WhatsAppUtil.obj(Json.parseOrInvalid(res.bodyText()));
        Map<String, Object> pricing = WhatsAppUtil.obj(o.get("pricing"));
        String id = Values.str(o.get("id"));
        return new MessageStatus(
                id == null ? messageId : id,
                Values.str(o.get("status")),
                Values.toInt(o.get("timestamp")),
                Values.str(o.get("recipient_id")),
                Values.str(o.get("biz_opaque_callback_data")),
                Values.str(pricing.get("category")),
                WhatsAppUtil.normalizeErrors(o.get("errors")));
    }

    /** Lists all templates on the configured WhatsApp Business Account. */
    public List<Map<String, Object>> listTemplates() {
        return listTemplates(null, null);
    }

    /** Lists templates on the configured WhatsApp Business Account matching optional name and status filters. */
    public List<Map<String, Object>> listTemplates(String name, String status) {
        String waba = needWabaId();
        List<String> q = new ArrayList<>();
        if (name != null) {
            q.add("name=" + WhatsAppUtil.enc(Values.requireText(name, "Template name", 512)));
        }
        if (status != null) {
            String st = status.toUpperCase(Locale.ROOT);
            if (!TEMPLATE_STATUSES.contains(st)) {
                throw new ValidationException("Template status must be one of " + String.join(", ", TEMPLATE_STATUSES));
            }
            q.add("status=" + st);
        }
        String query = q.isEmpty() ? "" : "?" + String.join("&", q);
        HttpResponse res = request("GET", "/" + WhatsAppUtil.enc(waba) + "/message_templates" + query,
                null, null, null, null, null);
        return dataList(res);
    }

    /** Lists all phone numbers registered under the configured WhatsApp Business Account. */
    public List<Map<String, Object>> listNumbers() {
        String waba = needWabaId();
        HttpResponse res = request("GET", "/" + WhatsAppUtil.enc(waba) + "/phone_numbers",
                null, null, null, null, null);
        return dataList(res);
    }

    /** Verifies the API key and configured IDs without sending any message. */
    public ConnectionResult testConnection() {
        List<Map<String, Object>> numbers = listNumbers();
        Map<String, Object> match = null;
        if (phoneNumberId != null) {
            for (Map<String, Object> n : numbers) {
                if (phoneNumberId.equals(Values.str(n.get("id")))) {
                    match = n;
                    break;
                }
            }
        }
        boolean ok = phoneNumberId != null ? match != null : !numbers.isEmpty();
        return new ConnectionResult(
                ok,
                match != null,
                match != null ? Values.str(match.get("display_phone_number")) : null,
                match != null ? Values.str(match.get("verified_name")) : null,
                match != null ? Values.str(match.get("quality_rating")) : null,
                numbers.size());
    }

    // ------------------------------------------------------------------ internals

    private List<Map<String, Object>> dataList(HttpResponse res) {
        Object json = Json.parseOrInvalid(res.bodyText());
        if (!Values.isMap(json) || !Values.isList(Values.map(json).get("data"))) {
            throw new SpringEdgeException(
                    "Unexpected reply: no data list",
                    SpringEdgeException.ErrorKind.UNKNOWN,
                    null,
                    res.getStatus(),
                    null,
                    null,
                    null);
        }
        List<Object> raw = Values.list(Values.map(json).get("data"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : raw) {
            if (Values.isMap(item)) {
                out.add(Values.map(item));
            }
        }
        return Collections.unmodifiableList(out);
    }

    private String needPhoneNumberId() {
        if (phoneNumberId == null) {
            throw new ValidationException("Phone number ID is not set");
        }
        return phoneNumberId;
    }

    private String needWabaId() {
        if (wabaId == null) {
            throw new ValidationException("WhatsApp Business Account ID (WABA ID) is not set");
        }
        return wabaId;
    }

    private static String[] validateHeaderFooter(SendOptions options) {
        if (options == null) return new String[]{null, null};
        String header = WhatsAppUtil.optionalText(options.getHeader(), "Header", 60);
        String footer = WhatsAppUtil.optionalText(options.getFooter(), "Footer", 60);
        return new String[]{header, footer};
    }

    private static void putHeader(Map<String, Object> interactive, String header) {
        if (header != null) {
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("type", "text");
            h.put("text", header);
            interactive.put("header", h);
        }
    }

    private static void putFooter(Map<String, Object> interactive, String footer) {
        if (footer != null) {
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("text", footer);
            interactive.put("footer", f);
        }
    }

    private static String applyOptions(Map<String, Object> body, SendOptions options) {
        if (options == null) return null;
        String ref = options.getReference();
        if (ref != null) {
            if (ref.isEmpty() || Values.charLength(ref) > 512) {
                throw new ValidationException("Reference must be 1 to 512 characters");
            }
            body.put("biz_opaque_callback_data", ref);
        }
        String replyTo = options.getReplyTo();
        if (replyTo != null) {
            Map<String, Object> ctx = new LinkedHashMap<>();
            ctx.put("message_id", Values.requireText(replyTo, "replyTo", 512));
            body.put("context", ctx);
        }
        String idem = options.getIdempotencyKey();
        if (idem != null) {
            if (!IDEMPOTENCY_KEY.matcher(idem).matches()) {
                throw new ValidationException("Idempotency key must be 1 to 100 printable characters without spaces");
            }
            return idem;
        }
        return null;
    }

    private HttpResponse request(String method, String path, Object jsonBody, byte[] rawBody,
                                 String contentType, String idempotencyKey, String accept) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("apikey", apiKey);
        headers.put("accept", accept == null ? "application/json" : accept);
        byte[] body = null;
        if (jsonBody != null) {
            body = Json.stringify(jsonBody).getBytes(StandardCharsets.UTF_8);
            headers.put("content-type", "application/json");
        } else if (rawBody != null) {
            body = rawBody;
            headers.put("content-type", contentType == null ? "application/octet-stream" : contentType);
        }
        if (idempotencyKey != null) {
            headers.put("idempotency-key", idempotencyKey);
        }
        if (userAgent != null) {
            headers.put("user-agent", userAgent);
        }
        String url = baseUrl + path;

        HttpResponse res;
        try {
            res = http.execute(method, url, headers, body);
        } catch (Http.NoAnswer e) {
            String reason = sanitize(e.getMessage());
            throw new SpringEdgeException(
                    "No answer from SpringEdge (" + reason + "): the message may or may not have been sent",
                    SpringEdgeException.ErrorKind.UNKNOWN,
                    null,
                    null,
                    reason,
                    null,
                    null,
                    e.getCause());
        }
        if (res.getStatus() >= 200 && res.getStatus() < 300) {
            return res;
        }
        throw errorFromResponse(res);
    }

    private SpringEdgeException errorFromResponse(HttpResponse res) {
        int status = res.getStatus();
        Object json = Json.parseOrInvalid(res.bodyText());
        Integer code = null;
        String details = null;
        String message = "HTTP " + status;
        if (Values.isMap(json) && Values.isMap(Values.map(json).get("error"))) {
            Map<String, Object> e = Values.map(Values.map(json).get("error"));
            Long codeVal = Values.toInt(e.get("code"));
            if (codeVal != null && codeVal >= Integer.MIN_VALUE && codeVal <= Integer.MAX_VALUE) {
                code = Integer.valueOf(codeVal.intValue());
            }
            String emsg = Values.str(e.get("message"));
            if (emsg != null) {
                message = emsg;
            }
            Map<String, Object> ed = WhatsAppUtil.obj(e.get("error_data"));
            details = Values.str(ed.get("details"));
            if (details == null) {
                details = emsg;
            }
        } else {
            details = Values.clip(res.bodyText(), 500);
        }

        SpringEdgeException.ErrorKind kind;
        if (status == 429) {
            kind = SpringEdgeException.ErrorKind.RETRY;
        } else if (status == 409 || status >= 500 || (code != null && code.intValue() == 131000)) {
            kind = SpringEdgeException.ErrorKind.UNKNOWN;
        } else if (status >= 400) {
            kind = SpringEdgeException.ErrorKind.REFUSED;
        } else {
            kind = SpringEdgeException.ErrorKind.UNKNOWN;
        }

        String safeDetails = sanitize(details);
        String safeMessage = sanitize(details != null ? details : message);
        return new SpringEdgeException(
                safeMessage,
                kind,
                code,
                Integer.valueOf(status),
                safeDetails,
                Http.retryAfterSeconds(res),
                null);
    }

    private String sanitize(String s) {
        if (s == null || apiKey.isEmpty()) return s;
        return s.contains(apiKey) ? s.replace(apiKey, "***") : s;
    }

    private static void writeUtf8(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.write(bytes, 0, bytes.length);
    }
}
