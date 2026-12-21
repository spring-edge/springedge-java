package com.springedge.whatsapp;

import com.springedge.internal.Values;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Shared package-private helpers for the WhatsApp package. */
final class WhatsAppUtil {
    private static final char[] HEX_LOWER = "0123456789abcdef".toCharArray();
    private static final char[] HEX_UPPER = "0123456789ABCDEF".toCharArray();

    private WhatsAppUtil() {
    }

    static Map<String, Object> obj(Object v) {
        return Values.isMap(v) ? Values.map(v) : Collections.<String, Object>emptyMap();
    }

    static Double toDouble(Object v) {
        return Values.isNumber(v) ? Double.valueOf(((Number) v).doubleValue()) : null;
    }

    static String asRawString(Object v) {
        if (v == null) return "";
        return Values.isNumber(v) ? Values.numberText(v) : String.valueOf(v);
    }

    static String optionalText(String value, String field, int max) {
        return value == null ? null : Values.requireText(value, field, max);
    }

    static List<WebhookError> normalizeErrors(Object v) {
        if (!Values.isList(v)) return Collections.emptyList();
        List<Object> items = Values.list(v);
        List<WebhookError> out = new ArrayList<>();
        for (Object item : items) {
            if (!Values.isMap(item)) continue;
            Map<String, Object> e = Values.map(item);
            Map<String, Object> ed = obj(e.get("error_data"));
            out.add(new WebhookError(
                    Values.toInt(e.get("code")),
                    Values.str(e.get("title")),
                    Values.str(e.get("message")),
                    Values.str(ed.get("details"))));
        }
        return Collections.unmodifiableList(out);
    }

    static String toHex(byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int b = bytes[i] & 0xff;
            out[i * 2] = HEX_LOWER[(b >>> 4) & 0x0f];
            out[i * 2 + 1] = HEX_LOWER[b & 0x0f];
        }
        return new String(out);
    }

    static String enc(String segment) {
        byte[] bytes = segment.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte raw : bytes) {
            int b = raw & 0xff;
            if ((b >= 'A' && b <= 'Z')
                    || (b >= 'a' && b <= 'z')
                    || (b >= '0' && b <= '9')
                    || b == '-' || b == '_' || b == '.' || b == '~') {
                sb.append((char) b);
            } else {
                sb.append('%');
                sb.append(HEX_UPPER[(b >>> 4) & 0x0f]);
                sb.append(HEX_UPPER[b & 0x0f]);
            }
        }
        return sb.toString();
    }

    static <T> List<T> copyList(List<T> src) {
        if (src == null || src.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableList(new ArrayList<>(src));
    }

    static Map<String, Object> copyNullableMap(Map<String, ?> src) {
        if (src == null) return null;
        return Collections.unmodifiableMap(new LinkedHashMap<String, Object>(src));
    }
}
