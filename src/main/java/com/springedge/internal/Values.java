package com.springedge.internal;

import com.springedge.ValidationException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Value helpers shared by the clients, with the same rules as the SDKs for other languages. Internal. */
public final class Values {
    private Values() {
    }

    private static final Pattern INT = Pattern.compile("^-?\\d+$");

    /** Length in characters (Unicode code points). */
    public static int charLength(String s) {
        return s.codePointCount(0, s.length());
    }

    /** Empty or only ASCII whitespace (space, tab, line breaks, form feed, vertical tab). */
    public static boolean isBlank(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r' && c != '\f' && c != '\u000B') return false;
        }
        return true;
    }

    /** Trims ASCII whitespace (same set as {@link #isBlank}) at both ends. */
    public static String trim(String s) {
        int a = 0;
        int b = s.length();
        while (a < b && isBlank(String.valueOf(s.charAt(a)))) a++;
        while (b > a && isBlank(String.valueOf(s.charAt(b - 1)))) b--;
        return s.substring(a, b);
    }

    public static boolean isMap(Object v) {
        return v instanceof Map;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Object v) {
        return (Map<String, Object>) v;
    }

    public static boolean isList(Object v) {
        return v instanceof List;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> list(Object v) {
        return (List<Object>) v;
    }

    private static boolean isWholeNumberType(Object v) {
        return v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte;
    }

    /** A finite number (Long, Integer, Double, ...), else false. */
    public static boolean isNumber(Object v) {
        if (isWholeNumberType(v)) return true;
        if (v instanceof Double || v instanceof Float) {
            double d = ((Number) v).doubleValue();
            return !Double.isNaN(d) && !Double.isInfinite(d);
        }
        return v instanceof BigDecimal;
    }

    /** Number as text the way JavaScript prints it for the values the API uses: 5 not 5.0, 12.5 as 12.5. */
    public static String numberText(Object v) {
        if (isWholeNumberType(v)) return v.toString();
        BigDecimal d = v instanceof BigDecimal ? (BigDecimal) v : BigDecimal.valueOf(((Number) v).doubleValue());
        d = d.stripTrailingZeros();
        if (d.scale() < 0) d = d.setScale(0);
        return d.toPlainString();
    }

    /** Whole number from a number or a text of digits, else null (decimals are truncated). */
    public static Long toInt(Object v) {
        if (isNumber(v)) {
            if (isWholeNumberType(v)) return ((Number) v).longValue();
            return v instanceof BigDecimal ? ((BigDecimal) v).longValue() : (long) ((Number) v).doubleValue();
        }
        if (v instanceof String) {
            String t = ((String) v).trim();
            if (INT.matcher(t).matches()) {
                try {
                    return Long.parseLong(t);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    /** A text as is, a number as text, else null. */
    public static String str(Object v) {
        if (v instanceof String) return (String) v;
        if (isNumber(v)) return numberText(v);
        return null;
    }

    /** Template values: line breaks and tabs to spaces, repeated spaces collapsed, trimmed; null when empty or not text/number. */
    public static String cleanParam(Object v) {
        if (isNumber(v)) return numberText(v);
        if (!(v instanceof String)) return null;
        String s = ((String) v).replaceAll("[\\r\\n\\t]+", " ").replaceAll(" {2,}", " ").replaceAll("^ +| +$", "");
        return s.isEmpty() ? null : s;
    }

    /** The value as text: must be a String, not blank (unless allowed) and at most max characters. */
    public static String requireText(Object value, String field, int max, boolean allowEmpty) {
        if (!(value instanceof String)) throw new ValidationException(field + " must be text");
        String s = (String) value;
        if (!allowEmpty && isBlank(s)) throw new ValidationException(field + " is empty");
        if (charLength(s) > max) throw new ValidationException(field + " is longer than " + max + " characters");
        return s;
    }

    public static String requireText(Object value, String field, int max) {
        return requireText(value, field, max, false);
    }

    /** First n characters of a text, trimmed; null when empty. */
    public static String clip(String s, int n) {
        String t = s.trim();
        if (t.isEmpty()) return null;
        return t.length() <= n ? t : t.substring(0, n);
    }
}
