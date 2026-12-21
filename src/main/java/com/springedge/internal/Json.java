package com.springedge.internal;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small JSON reader and writer, so the SDK has no dependencies (no version clashes with the application's own JSON
 * library). Objects read as {@code LinkedHashMap<String, Object>}, arrays as {@code ArrayList<Object>}, numbers as
 * {@link Long} when whole and in range, otherwise {@link Double}, plus String, Boolean and null.
 * Internal: not part of the public API.
 */
public final class Json {
    private Json() {
    }

    /** Thrown for text that is not valid JSON. */
    public static final class ParseException extends Exception {
        private static final long serialVersionUID = 1L;

        ParseException(String message) {
            super(message);
        }
    }

    // ------------------------------------------------------------------ reading

    public static Object parse(String text) throws ParseException {
        Reader r = new Reader(text);
        r.skipWs();
        Object v = r.value(0);
        r.skipWs();
        if (r.pos != text.length()) throw new ParseException("Unexpected text after JSON at " + r.pos);
        return v;
    }

    /** Parses, or returns {@link #INVALID} when the text is not JSON. */
    public static Object parseOrInvalid(String text) {
        try {
            return parse(text);
        } catch (ParseException e) {
            return INVALID;
        }
    }

    /** Marker for "not valid JSON" (distinct from a JSON null). */
    public static final Object INVALID = new Object() {
        @Override
        public String toString() {
            return "INVALID_JSON";
        }
    };

    private static final class Reader {
        private static final int MAX_DEPTH = 512;
        private final String s;
        private int pos;

        Reader(String s) {
            this.s = s;
        }

        void skipWs() {
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') pos++;
                else break;
            }
        }

        Object value(int depth) throws ParseException {
            if (depth > MAX_DEPTH) throw new ParseException("JSON nested too deeply");
            if (pos >= s.length()) throw new ParseException("Unexpected end of JSON");
            char c = s.charAt(pos);
            switch (c) {
                case '{':
                    return object(depth);
                case '[':
                    return array(depth);
                case '"':
                    return string();
                case 't':
                    return literal("true", Boolean.TRUE);
                case 'f':
                    return literal("false", Boolean.FALSE);
                case 'n':
                    return literal("null", null);
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) return number();
                    throw new ParseException("Unexpected character at " + pos);
            }
        }

        private Object literal(String word, Object v) throws ParseException {
            if (!s.startsWith(word, pos)) throw new ParseException("Unexpected text at " + pos);
            pos += word.length();
            return v;
        }

        private Map<String, Object> object(int depth) throws ParseException {
            Map<String, Object> m = new LinkedHashMap<>();
            pos++;
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '}') {
                pos++;
                return m;
            }
            while (true) {
                skipWs();
                if (pos >= s.length() || s.charAt(pos) != '"') throw new ParseException("Expected a key at " + pos);
                String k = string();
                skipWs();
                expect(':');
                skipWs();
                m.put(k, value(depth + 1));
                skipWs();
                if (pos >= s.length()) throw new ParseException("Unexpected end of JSON");
                char c = s.charAt(pos++);
                if (c == '}') return m;
                if (c != ',') throw new ParseException("Expected , or } at " + (pos - 1));
            }
        }

        private List<Object> array(int depth) throws ParseException {
            List<Object> a = new ArrayList<>();
            pos++;
            skipWs();
            if (pos < s.length() && s.charAt(pos) == ']') {
                pos++;
                return a;
            }
            while (true) {
                skipWs();
                a.add(value(depth + 1));
                skipWs();
                if (pos >= s.length()) throw new ParseException("Unexpected end of JSON");
                char c = s.charAt(pos++);
                if (c == ']') return a;
                if (c != ',') throw new ParseException("Expected , or ] at " + (pos - 1));
            }
        }

        private void expect(char c) throws ParseException {
            if (pos >= s.length() || s.charAt(pos) != c) throw new ParseException("Expected " + c + " at " + pos);
            pos++;
        }

        private String string() throws ParseException {
            pos++; // opening quote
            StringBuilder b = new StringBuilder();
            while (true) {
                if (pos >= s.length()) throw new ParseException("Unterminated string");
                char c = s.charAt(pos++);
                if (c == '"') return b.toString();
                if (c < 0x20) throw new ParseException("Control character in string at " + (pos - 1));
                if (c != '\\') {
                    b.append(c);
                    continue;
                }
                if (pos >= s.length()) throw new ParseException("Unterminated string");
                char e = s.charAt(pos++);
                switch (e) {
                    case '"': b.append('"'); break;
                    case '\\': b.append('\\'); break;
                    case '/': b.append('/'); break;
                    case 'b': b.append('\b'); break;
                    case 'f': b.append('\f'); break;
                    case 'n': b.append('\n'); break;
                    case 'r': b.append('\r'); break;
                    case 't': b.append('\t'); break;
                    case 'u':
                        if (pos + 4 > s.length()) throw new ParseException("Bad \\u escape");
                        int cp = 0;
                        for (int i = 0; i < 4; i++) {
                            int d = Character.digit(s.charAt(pos + i), 16);
                            if (d < 0) throw new ParseException("Bad \\u escape");
                            cp = cp * 16 + d;
                        }
                        pos += 4;
                        b.append((char) cp);
                        break;
                    default:
                        throw new ParseException("Bad escape at " + (pos - 1));
                }
            }
        }

        private Object number() throws ParseException {
            int start = pos;
            if (s.charAt(pos) == '-') pos++;
            if (pos >= s.length()) throw new ParseException("Bad number");
            if (s.charAt(pos) == '0') {
                pos++;
            } else if (s.charAt(pos) >= '1' && s.charAt(pos) <= '9') {
                while (pos < s.length() && Character.isDigit(s.charAt(pos)) && s.charAt(pos) < 128) pos++;
            } else {
                throw new ParseException("Bad number at " + start);
            }
            boolean whole = true;
            if (pos < s.length() && s.charAt(pos) == '.') {
                whole = false;
                pos++;
                int d = pos;
                while (pos < s.length() && s.charAt(pos) >= '0' && s.charAt(pos) <= '9') pos++;
                if (pos == d) throw new ParseException("Bad number at " + start);
            }
            if (pos < s.length() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
                whole = false;
                pos++;
                if (pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) pos++;
                int d = pos;
                while (pos < s.length() && s.charAt(pos) >= '0' && s.charAt(pos) <= '9') pos++;
                if (pos == d) throw new ParseException("Bad number at " + start);
            }
            String t = s.substring(start, pos);
            if (whole) {
                BigInteger bi = new BigInteger(t);
                if (bi.bitLength() < 64) return bi.longValue();
            }
            return Double.parseDouble(t);
        }
    }

    // ------------------------------------------------------------------ writing

    public static String stringify(Object v) {
        StringBuilder b = new StringBuilder();
        write(b, v);
        return b.toString();
    }

    private static void write(StringBuilder b, Object v) {
        if (v == null) {
            b.append("null");
        } else if (v instanceof String || v instanceof Character || v instanceof Enum) {
            quote(b, v.toString());
        } else if (v instanceof Boolean) {
            b.append(v.toString());
        } else if (v instanceof Double || v instanceof Float) {
            double d = ((Number) v).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) throw new IllegalArgumentException("JSON can't hold NaN or Infinity");
            if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d);
            else b.append(BigDecimal.valueOf(d).stripTrailingZeros().toString());
        } else if (v instanceof BigDecimal) {
            b.append(((BigDecimal) v).toString());
        } else if (v instanceof Number) {
            b.append(v.toString());
        } else if (v instanceof Map) {
            b.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!first) b.append(',');
                first = false;
                quote(b, String.valueOf(e.getKey()));
                b.append(':');
                write(b, e.getValue());
            }
            b.append('}');
        } else if (v instanceof Collection) {
            b.append('[');
            boolean first = true;
            for (Object x : (Collection<?>) v) {
                if (!first) b.append(',');
                first = false;
                write(b, x);
            }
            b.append(']');
        } else if (v instanceof Object[]) {
            List<Object> list = new ArrayList<>();
            for (Object x : (Object[]) v) list.add(x);
            write(b, list);
        } else {
            throw new IllegalArgumentException("Can't write " + v.getClass().getName() + " as JSON");
        }
    }

    private static void quote(StringBuilder b, String s) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                case '\b': b.append("\\b"); break;
                case '\f': b.append("\\f"); break;
                default:
                    if (c < 0x20 || c == ' ' || c == ' ') b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        b.append('"');
    }
}
