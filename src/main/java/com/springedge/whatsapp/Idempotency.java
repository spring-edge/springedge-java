package com.springedge.whatsapp;

import com.springedge.ValidationException;
import com.springedge.internal.Values;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/** Builds Idempotency-Key header values so retries never send or charge twice. */
public final class Idempotency {
    private static final Pattern DISALLOWED = Pattern.compile("[^A-Za-z0-9._:-]");

    private Idempotency() {
    }

    /**
     * Builds an Idempotency-Key from non-empty parts joined by "-".
     * Characters outside A-Z, a-z, 0-9, '.', '_', ':', and '-' become "_".
     * Keys longer than 100 characters are shortened with an FNV-1a 32-bit hash suffix.
     */
    public static String key(Object... parts) {
        if (parts == null || parts.length == 0) {
            throw new ValidationException("Idempotency key needs at least one non-empty part");
        }
        String[] clean = new String[parts.length];
        for (int i = 0; i < parts.length; i++) {
            Object part = parts[i];
            if (part == null) {
                throw new ValidationException("Idempotency key needs at least one non-empty part");
            }
            String raw = Values.isNumber(part) ? Values.numberText(part) : String.valueOf(part);
            String c = DISALLOWED.matcher(raw).replaceAll("_");
            if (c.isEmpty()) {
                throw new ValidationException("Idempotency key needs at least one non-empty part");
            }
            clean[i] = c;
        }
        String joined = String.join("-", clean);
        if (joined.length() <= 100) {
            return joined;
        }
        return joined.substring(0, 91) + "-" + fnv1a32(joined);
    }

    private static String fnv1a32(String s) {
        int h = 0x811c9dc5;
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            h ^= (b & 0xff);
            h *= 0x01000193;
        }
        return String.format(Locale.ROOT, "%08x", h & 0xffffffffL);
    }
}
