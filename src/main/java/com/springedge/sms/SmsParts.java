package com.springedge.sms;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Character encoding and SMS part count for a message, calculated by {@link SmsText#countParts(String)}.
 */
public final class SmsParts {
    private final boolean unicode;
    private final int characters;
    private final int parts;

    /** Creates an SMS part count summary. */
    public SmsParts(boolean unicode, int characters, int parts) {
        this.unicode = unicode;
        this.characters = characters;
        this.parts = parts;
    }

    /** True when the message requires Unicode (UCS-2) encoding rather than GSM 03.38. */
    public boolean isUnicode() {
        return unicode;
    }

    /** Character count in GSM septets (if GSM) or UTF-16 code units (if Unicode). */
    public int getCharacters() {
        return characters;
    }

    /** Number of SMS segments required to send the message. */
    public int getParts() {
        return parts;
    }

    /** Returns a map with the canonical field names ({@code unicode}, {@code characters}, {@code parts}). */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("unicode", unicode);
        m.put("characters", characters);
        m.put("parts", parts);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SmsParts)) return false;
        SmsParts other = (SmsParts) o;
        return unicode == other.unicode && characters == other.characters && parts == other.parts;
    }

    @Override
    public int hashCode() {
        return Objects.hash(unicode, characters, parts);
    }

    @Override
    public String toString() {
        return "SmsParts{unicode=" + unicode + ", characters=" + characters + ", parts=" + parts + '}';
    }
}
