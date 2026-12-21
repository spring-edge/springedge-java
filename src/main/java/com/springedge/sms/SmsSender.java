package com.springedge.sms;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * An approved DLT sender ID (header) configured on the SpringEdge account.
 */
public final class SmsSender {
    private final String name;
    private final String type;
    private final Integer templateCount;

    /** Creates an SMS sender summary. */
    public SmsSender(String name, String type, Integer templateCount) {
        this.name = name;
        this.type = type;
        this.templateCount = templateCount;
    }

    /** Sender ID / header name (for example {@code SEDEMO}). */
    public String getName() {
        return name;
    }

    /** Route type (for example {@code Transactional} or {@code Promotional}), or null. */
    public String getType() {
        return type;
    }

    /** Number of templates registered for this sender, or null if omitted. */
    public Integer getTemplateCount() {
        return templateCount;
    }

    /** Returns a map with the canonical field names ({@code name}, {@code type}, {@code templateCount}). */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("type", type);
        m.put("templateCount", templateCount);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SmsSender)) return false;
        SmsSender other = (SmsSender) o;
        return Objects.equals(name, other.name)
                && Objects.equals(type, other.type)
                && Objects.equals(templateCount, other.templateCount);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, type, templateCount);
    }

    @Override
    public String toString() {
        return "SmsSender{name='" + name + '\''
                + ", type='" + type + '\''
                + ", templateCount=" + templateCount + '}';
    }
}
