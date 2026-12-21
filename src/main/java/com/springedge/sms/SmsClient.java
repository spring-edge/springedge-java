package com.springedge.sms;

import com.springedge.SpringEdgeException;
import com.springedge.SpringEdgeException.ErrorKind;
import com.springedge.SpringEdgeException.SmsErrorReason;
import com.springedge.ValidationException;
import com.springedge.http.HttpResponse;
import com.springedge.internal.Http;
import com.springedge.internal.Json;
import com.springedge.internal.Values;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Client for sending Indian DLT SMS and querying balances, senders, templates, and delivery status via SpringEdge.
 */
public final class SmsClient {
    private static final int MAX_GSM_CHARS = 2800;
    private static final int MAX_UNICODE_CHARS = 1400;
    private static final Pattern URL_PATTERN = Pattern.compile("\\Ahttps?://\\S+\\z", Pattern.CASE_INSENSITIVE);
    private static final Pattern LABEL_PATTERN = Pattern.compile("\\A[A-Za-z0-9_-]{1,100}\\z");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile("\\A-?\\d+(?:\\.\\d+)?\\z");
    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");

    private final SmsConfig config;
    private final Http http;

    /** Creates an SMS client with default settings for the given API key. */
    public SmsClient(String apiKey) {
        this(SmsConfig.builder(apiKey).build());
    }

    /** Creates an SMS client with the given configuration. */
    public SmsClient(SmsConfig config) {
        if (config == null) {
            throw new ValidationException("Config is missing");
        }
        this.config = config;
        this.http = new Http(config.getTransport(), config.getSleeper(), config.getTimeoutMs(), config.getMaxRetries());
    }

    /** Default sender ID configured on this client, or null. */
    public String getSender() {
        return config.getSender();
    }

    /** Sends an SMS to one or more comma/semicolon/line-separated Indian mobile numbers. */
    public SmsSendResult send(String to, String message) {
        return send(to, message, null);
    }

    /** Sends an SMS to one or more comma/semicolon/line-separated Indian mobile numbers with options. */
    public SmsSendResult send(String to, String message, SmsOptions options) {
        return sendCleaned(SmsText.recipients(to), message, options);
    }

    /** Sends an SMS to a list of Indian mobile numbers. */
    public SmsSendResult send(List<String> to, String message) {
        return send(to, message, null);
    }

    /** Sends an SMS to a list of Indian mobile numbers with options. */
    public SmsSendResult send(List<String> to, String message, SmsOptions options) {
        return sendCleaned(SmsText.recipients(to), message, options);
    }

    /** Checks delivery status for a single message ID. */
    public SmsStatus getStatus(String messageId) {
        if (messageId == null || Values.isBlank(messageId)) {
            throw new ValidationException("Message ID is missing");
        }
        String cleanId = Values.trim(messageId);
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("messageid", cleanId);
        HttpResponse res = post("status/message", fields, false);
        Object json = parseCheckedReply(res, false);
        if (!Values.isMap(json)) {
            throw unexpectedReply(false, res);
        }
        return parseStatusRow(Values.map(json), cleanId);
    }

    /** Checks delivery status for all messages in a batch group ID. */
    public List<SmsStatus> getGroupStatus(String groupId) {
        if (groupId == null || Values.isBlank(groupId)) {
            throw new ValidationException("Group ID is missing");
        }
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("messagegid", Values.trim(groupId));
        HttpResponse res = post("status/group", fields, false);
        Object json = parseCheckedReply(res, false);
        if (Values.isList(json)) {
            List<Object> rows = Values.list(json);
            List<SmsStatus> out = new ArrayList<>(rows.size());
            for (Object item : rows) {
                if (!Values.isMap(item)) {
                    throw unexpectedReply(false, res);
                }
                out.add(parseStatusRow(Values.map(item), null));
            }
            return Collections.unmodifiableList(out);
        }
        if (Values.isMap(json)) {
            Map<String, Object> m = Values.map(json);
            if (nonBlankStr(m.get("id")) != null) {
                return Collections.singletonList(parseStatusRow(m, null));
            }
        }
        throw unexpectedReply(false, res);
    }

    /** Checks delivery status for all messages in a numeric batch group ID. */
    public List<SmsStatus> getGroupStatus(long groupId) {
        return getGroupStatus(Long.toString(groupId));
    }

    /** Returns the remaining SMS credit balance on the SpringEdge account. */
    public double getBalance() {
        HttpResponse res = post("status/credit", Collections.<String, String>emptyMap(), false);
        Object json = parseCheckedReply(res, false);
        if (!Values.isMap(json)) {
            throw unexpectedReply(false, res);
        }
        Object raw = Values.map(json).get("credits");
        if (Values.isNumber(raw)) {
            return ((Number) raw).doubleValue();
        }
        if (raw instanceof String) {
            String t = ((String) raw).trim();
            if (DECIMAL_PATTERN.matcher(t).matches()) {
                try {
                    double d = Double.parseDouble(t);
                    if (!Double.isNaN(d) && !Double.isInfinite(d)) {
                        return d;
                    }
                } catch (NumberFormatException ignored) {
                    // fall through to unexpectedReply
                }
            }
        }
        throw unexpectedReply(false, res);
    }

    /** Lists approved sender IDs (headers) on the SpringEdge account. */
    public List<SmsSender> listSenders() {
        HttpResponse res = post("web/get_headers", Collections.<String, String>emptyMap(), false);
        Object json = parseCheckedReply(res, false);
        if (!Values.isMap(json)) {
            throw unexpectedReply(false, res);
        }
        Object rawHeaders = Values.map(json).get("headers");
        if (!Values.isList(rawHeaders)) {
            throw unexpectedReply(false, res);
        }
        List<Object> rows = Values.list(rawHeaders);
        List<SmsSender> out = new ArrayList<>(rows.size());
        for (Object item : rows) {
            if (!Values.isMap(item)) {
                throw unexpectedReply(false, res);
            }
            Map<String, Object> row = Values.map(item);
            String name = Values.str(row.get("header_name"));
            String type = Values.str(row.get("type"));
            Long count = Values.toInt(row.get("templates"));
            Integer templateCount = count == null ? null : Integer.valueOf(count.intValue());
            out.add(new SmsSender(name, type, templateCount));
        }
        return Collections.unmodifiableList(out);
    }

    /** Lists approved DLT templates for the default sender ID configured on {@link SmsConfig}. */
    public List<SmsTemplate> listTemplates() {
        return listTemplates(null);
    }

    /** Lists approved DLT templates for the given sender ID (or the default sender if null). */
    public List<SmsTemplate> listTemplates(String sender) {
        String rawSender = sender != null ? sender : config.getSender();
        if (rawSender == null || Values.isBlank(rawSender)) {
            throw new ValidationException("Sender ID is missing");
        }
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("sender", Values.trim(rawSender));
        HttpResponse res = post("web/get_templates", fields, false);
        Object json = parseCheckedReply(res, false);
        if (!Values.isMap(json)) {
            throw unexpectedReply(false, res);
        }
        Object rawTemplates = Values.map(json).get("templates");
        if (!Values.isList(rawTemplates)) {
            throw unexpectedReply(false, res);
        }
        List<Object> rows = Values.list(rawTemplates);
        List<SmsTemplate> out = new ArrayList<>(rows.size());
        for (Object item : rows) {
            if (!Values.isMap(item)) {
                throw unexpectedReply(false, res);
            }
            Map<String, Object> row = Values.map(item);
            String text = Values.str(row.get("template_text"));
            if (text == null) {
                throw unexpectedReply(false, res);
            }
            out.add(new SmsTemplate(text, SmsText.countVariables(text)));
        }
        return Collections.unmodifiableList(out);
    }

    private SmsSendResult sendCleaned(List<String> recipients, String message, SmsOptions options) {
        String rawSender = (options != null && options.getSender() != null) ? options.getSender() : config.getSender();
        if (rawSender == null || Values.isBlank(rawSender)) {
            throw new ValidationException("Sender ID is missing");
        }
        String sender = Values.trim(rawSender);

        if (message == null) {
            throw new ValidationException("Message must be text");
        }
        if (Values.isBlank(message)) {
            throw new ValidationException("Message is empty");
        }

        boolean needsUnicode = SmsText.needsUnicode(message);
        Boolean unicodeOpt = options == null ? null : options.getUnicode();
        if (Boolean.FALSE.equals(unicodeOpt) && needsUnicode) {
            throw new ValidationException("Message contains non-GSM characters and requires Unicode");
        }
        boolean useUnicode = unicodeOpt != null ? unicodeOpt.booleanValue() : needsUnicode;
        int maxLen = useUnicode ? MAX_UNICODE_CHARS : MAX_GSM_CHARS;
        if (Values.charLength(message) > maxLen) {
            throw new ValidationException("Message is longer than " + maxLen + " characters");
        }

        String callbackUrl = options == null ? null : options.getCallbackUrl();
        String label = options == null ? null : options.getLabel();
        if (callbackUrl != null && !URL_PATTERN.matcher(callbackUrl).matches()) {
            throw new ValidationException("Callback URL must start with http:// or https://");
        }
        if (label != null && !LABEL_PATTERN.matcher(label).matches()) {
            throw new ValidationException("Label must be 1 to 100 letters, digits, underscores, or hyphens");
        }
        if (callbackUrl != null && label == null) {
            throw new ValidationException("A label is required when callbackUrl is given");
        }

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("sender", sender);
        fields.put("to", String.join(",", recipients));
        fields.put("message", message);
        if (useUnicode) {
            fields.put("unicode", "1");
        }
        if (callbackUrl != null) {
            fields.put("callbackurl", callbackUrl);
        }
        if (label != null) {
            fields.put("label", label);
        }

        HttpResponse res = post("web/send", fields, true);
        Object json = parseCheckedReply(res, true);
        if (!Values.isMap(json)) {
            throw unexpectedReply(true, res);
        }
        Map<String, Object> m = Values.map(json);
        String groupId = nonBlankStr(m.get("groupID"));
        List<String> messageIds = parseMessageIds(m.get("MessageIDs"));
        if (groupId == null && messageIds.isEmpty()) {
            throw unexpectedReply(true, res);
        }
        String status = nonBlankStr(m.get("status"));
        return new SmsSendResult(groupId, messageIds, status, recipients);
    }

    private HttpResponse post(String endpoint, Map<String, String> fields, boolean isSend) {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("apikey", config.getApiKey());
        form.putAll(fields);
        form.put("format", "json");

        StringBuilder body = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : form.entrySet()) {
            if (!first) {
                body.append('&');
            }
            first = false;
            body.append(urlEncode(entry.getKey())).append('=').append(urlEncode(entry.getValue()));
        }

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("content-type", "application/x-www-form-urlencoded; charset=utf-8");
        headers.put("accept", "application/json");
        if (config.getUserAgent() != null) {
            headers.put("user-agent", config.getUserAgent());
        }

        String url = config.getBaseUrl() + "/" + endpoint;
        byte[] bodyBytes = body.toString().getBytes(StandardCharsets.UTF_8);
        try {
            return http.execute("POST", url, headers, bodyBytes);
        } catch (Http.NoAnswer e) {
            String reason = redact(e.getMessage());
            if (reason == null || Values.isBlank(reason)) {
                reason = "network error";
            }
            String msg = isSend
                    ? "No answer from SpringEdge (" + reason + "): the SMS may or may not have been sent"
                    : "No answer from SpringEdge (" + reason + ")";
            throw new SpringEdgeException(msg, ErrorKind.UNKNOWN, null, null, reason, null, null, e.getCause());
        }
    }

    private Object parseCheckedReply(HttpResponse res, boolean isSend) {
        int status = res.getStatus();
        String bodyText = res.bodyText();

        if (status == 429) {
            throw new SpringEdgeException(
                    "Too many requests (HTTP 429): try again later",
                    ErrorKind.RETRY,
                    null,
                    Integer.valueOf(status),
                    clipDetails(bodyText),
                    Http.retryAfterSeconds(res),
                    null
            );
        }
        if (status >= 500) {
            String msg = isSend
                    ? "SpringEdge server error (HTTP " + status + "): the SMS may or may not have been sent"
                    : "SpringEdge server error (HTTP " + status + ")";
            throw new SpringEdgeException(
                    msg,
                    ErrorKind.UNKNOWN,
                    null,
                    Integer.valueOf(status),
                    clipDetails(bodyText),
                    null,
                    null
            );
        }

        Object json = Json.parseOrInvalid(bodyText);
        boolean is2xx = status >= 200 && status < 300;

        String rawError = null;
        if (Values.isMap(json)) {
            Object errVal = Values.map(json).get("error");
            if (errVal instanceof String && !Values.isBlank((String) errVal)) {
                rawError = (String) errVal;
            }
        } else if (json instanceof String && !Values.isBlank((String) json)) {
            rawError = (String) json;
        } else if (json == Json.INVALID && !is2xx && !Values.isBlank(bodyText)) {
            rawError = bodyText;
        }

        if (rawError != null) {
            String cleaned = cleanErrorText(rawError);
            SmsErrorReason reason = SmsText.reasonFor(cleaned);
            throw new SpringEdgeException(
                    cleaned,
                    ErrorKind.REFUSED,
                    null,
                    Integer.valueOf(status),
                    cleaned,
                    null,
                    reason
            );
        }

        if (!is2xx) {
            String msg = "HTTP " + status;
            throw new SpringEdgeException(
                    msg,
                    ErrorKind.REFUSED,
                    null,
                    Integer.valueOf(status),
                    msg,
                    null,
                    null
            );
        }

        return json;
    }

    private SpringEdgeException unexpectedReply(boolean isSend, HttpResponse res) {
        String msg = isSend
                ? "Unexpected reply from SpringEdge: the SMS may or may not have been sent"
                : "Unexpected reply from SpringEdge";
        return new SpringEdgeException(
                msg,
                ErrorKind.UNKNOWN,
                null,
                Integer.valueOf(res.getStatus()),
                clipDetails(res.bodyText()),
                null,
                null
        );
    }

    private static SmsStatus parseStatusRow(Map<String, Object> row, String fallbackMessageId) {
        String id = nonBlankStr(row.get("id"));
        if (id == null) {
            id = fallbackMessageId;
        }
        String recipient = nonBlankStr(row.get("Recipient"));
        String status = nonBlankStr(row.get("status"));
        String updatedAt = nonBlankStr(row.get("UpdatedTime"));
        return new SmsStatus(id, recipient, status, updatedAt);
    }

    private static List<String> parseMessageIds(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof String) {
            String[] parts = ((String) raw).split(",");
            for (String p : parts) {
                String t = Values.trim(p);
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
        } else if (Values.isList(raw)) {
            for (Object item : Values.list(raw)) {
                String s = nonBlankStr(item);
                if (s != null) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    private static String nonBlankStr(Object v) {
        String s = Values.str(v);
        if (s == null || Values.isBlank(s)) {
            return null;
        }
        return Values.trim(s);
    }

    private String cleanErrorText(String raw) {
        String s = redact(raw);
        s = WHITESPACE_RUN.matcher(s).replaceAll(" ").trim();
        return s.length() <= 500 ? s : s.substring(0, 500);
    }

    private String clipDetails(String raw) {
        if (raw == null) {
            return null;
        }
        return Values.clip(redact(raw), 500);
    }

    private String redact(String text) {
        if (text == null) {
            return null;
        }
        String key = config.getApiKey();
        String result = text.replace(key, "***");
        String encodedKey = urlEncode(key);
        if (!encodedKey.equals(key)) {
            result = result.replace(encodedKey, "***");
        }
        return result;
    }

    private static String urlEncode(String s) {
        try {
            return URLEncoder.encode(s, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }
}
