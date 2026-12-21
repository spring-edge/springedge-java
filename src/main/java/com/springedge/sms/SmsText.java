package com.springedge.sms;

import com.springedge.Phone;
import com.springedge.SpringEdgeException.SmsErrorReason;
import com.springedge.ValidationException;
import com.springedge.internal.Values;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure local helpers for SMS text inspection, part counting, template filling, recipient cleaning, and error mapping.
 */
public final class SmsText {
    private static final String GSM_BASIC =
            "@£$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà";
    private static final String GSM_EXT = "\f^{}\\[~]|€";
    private static final String PLACEHOLDER = "{#var#}";
    private static final int MAX_TEMPLATE_VAR_CHARS = 30;
    private static final Pattern RECIPIENT_SPLIT = Pattern.compile("[,;\\r\\n]+");
    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");

    private static final List<String> ACCOUNT_ERRORS = Arrays.asList(
            "invalid api key",
            "invalid credentials or inactive account",
            "insufficent funds",
            "insufficient funds",
            "insufficient credits",
            "invalid sender id"
    );

    private SmsText() {
    }

    /** Returns true if the message contains any character outside the GSM 03.38 basic and extension sets. */
    public static boolean needsUnicode(String text) {
        if (text == null) {
            throw new ValidationException("Message must be text");
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (GSM_BASIC.indexOf(c) == -1 && GSM_EXT.indexOf(c) == -1) {
                return true;
            }
        }
        return false;
    }

    /** Counts characters (GSM septets or UTF-16 code units) and SMS segments for the given text. */
    public static SmsParts countParts(String text) {
        if (text == null) {
            throw new ValidationException("Message must be text");
        }
        int septets = 0;
        boolean unicode = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (GSM_EXT.indexOf(c) != -1) {
                septets += 2;
            } else if (GSM_BASIC.indexOf(c) != -1) {
                septets += 1;
            } else {
                unicode = true;
                break;
            }
        }
        if (unicode) {
            int chars = text.length();
            int parts = chars == 0 ? 0 : (chars <= 70 ? 1 : (chars + 66) / 67);
            return new SmsParts(true, chars, parts);
        }
        int parts = septets == 0 ? 0 : (septets <= 160 ? 1 : (septets + 152) / 153);
        return new SmsParts(false, septets, parts);
    }

    /** Replaces each {@code {#var#}} placeholder in order, checking the DLT 30-character variable limit. */
    public static String fillTemplate(String template, Object... values) {
        if (values == null) {
            throw new ValidationException("Template values are missing");
        }
        return fillTemplate(template, Arrays.asList(values));
    }

    /** Replaces each {@code {#var#}} placeholder in order, checking the DLT 30-character variable limit. */
    public static String fillTemplate(String template, List<?> values) {
        if (template == null) {
            throw new ValidationException("Template text is missing");
        }
        if (values == null) {
            throw new ValidationException("Template values are missing");
        }
        int count = countVariables(template);
        List<String> problems = new ArrayList<>();
        if (values.size() != count) {
            problems.add("expected " + count + " value(s), got " + values.size());
        }
        List<String> cleaned = new ArrayList<>(values.size());
        for (int i = 0; i < values.size(); i++) {
            String s = Values.str(values.get(i));
            int pos = i + 1;
            if (s == null) {
                problems.add("value " + pos + " must be text or a number");
            } else if (Values.isBlank(s)) {
                problems.add("value " + pos + " is empty");
            } else if (hasLineBreak(s)) {
                problems.add("value " + pos + " contains a line break");
            } else if (Values.charLength(s) > MAX_TEMPLATE_VAR_CHARS) {
                problems.add("value " + pos + " is longer than " + MAX_TEMPLATE_VAR_CHARS + " characters");
            } else {
                cleaned.add(s);
            }
        }
        if (!problems.isEmpty()) {
            throw new ValidationException("Invalid template values: " + String.join("; ", problems));
        }
        if (count == 0) {
            return template;
        }
        StringBuilder out = new StringBuilder(template.length() + count * 16);
        int pos = 0;
        for (int i = 0; i < count; i++) {
            int next = template.indexOf(PLACEHOLDER, pos);
            out.append(template, pos, next);
            out.append(cleaned.get(i));
            pos = next + PLACEHOLDER.length();
        }
        out.append(template, pos, template.length());
        return out.toString();
    }

    /** Splits a recipient string on commas, semicolons, and line breaks, normalizes Indian mobile numbers, and deduplicates. */
    public static List<String> recipients(String to) {
        if (to == null) {
            throw new ValidationException("Phone number is missing");
        }
        String[] parts = RECIPIENT_SPLIT.split(to, -1);
        return cleanRecipients(Arrays.asList(parts));
    }

    /** Normalizes a list of Indian mobile numbers, ignoring blank entries and deduplicating while keeping order. */
    public static List<String> recipients(List<String> to) {
        if (to == null) {
            throw new ValidationException("Phone number is missing");
        }
        return cleanRecipients(to);
    }

    /** Classifies a SpringEdge SMS API error message into account, promo_hours, or message. */
    public static SmsErrorReason reasonFor(String apiErrorText) {
        if (apiErrorText == null) {
            return null;
        }
        String norm = WHITESPACE_RUN.matcher(apiErrorText).replaceAll(" ").trim();
        while (norm.endsWith(".")) {
            norm = norm.substring(0, norm.length() - 1);
        }
        norm = norm.toLowerCase(Locale.ROOT);
        for (String prefix : ACCOUNT_ERRORS) {
            if (matchesPrefix(norm, prefix)) {
                return SmsErrorReason.ACCOUNT;
            }
        }
        if (matchesPrefix(norm, "promo time exceeded")) {
            return SmsErrorReason.PROMO_HOURS;
        }
        return SmsErrorReason.MESSAGE;
    }

    static int countVariables(String template) {
        int count = 0;
        int idx = 0;
        while ((idx = template.indexOf(PLACEHOLDER, idx)) != -1) {
            count++;
            idx += PLACEHOLDER.length();
        }
        return count;
    }

    private static boolean hasLineBreak(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r' || c == '\u0085' || c == '\u2028' || c == '\u2029') {
                return true;
            }
        }
        return false;
    }

    private static List<String> cleanRecipients(List<String> items) {
        Set<String> seen = new LinkedHashSet<>();
        for (String item : items) {
            if (item != null && Values.isBlank(item)) {
                continue;
            }
            seen.add(Phone.normalizeIndianMobile(item));
        }
        if (seen.isEmpty()) {
            throw new ValidationException("At least one recipient phone number is required");
        }
        return Collections.unmodifiableList(new ArrayList<>(seen));
    }

    private static boolean matchesPrefix(String normalized, String prefix) {
        if (normalized.equals(prefix)) {
            return true;
        }
        if (normalized.length() > prefix.length() && normalized.startsWith(prefix)) {
            char next = normalized.charAt(prefix.length());
            return next == ' ' || next == ':';
        }
        return false;
    }
}
