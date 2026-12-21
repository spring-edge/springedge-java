package com.springedge.sms;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * An approved DLT SMS template for a sender ID.
 */
public final class SmsTemplate {
    private final String text;
    private final int variables;

    /** Creates an SMS template summary. */
    public SmsTemplate(String text, int variables) {
        this.text = text;
        this.variables = variables;
    }

    /** Template body containing zero or more {@code {#var#}} placeholders. */
    public String getText() {
        return text;
    }

    /** Number of {@code {#var#}} placeholders in the template. */
    public int getVariables() {
        return variables;
    }

    /** Fills each {@code {#var#}} placeholder in order with the given values. */
    public String fill(Object... values) {
        return SmsText.fillTemplate(text, values);
    }

    /** Returns a map with the canonical field names ({@code text}, {@code variables}). */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("text", text);
        m.put("variables", variables);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SmsTemplate)) return false;
        SmsTemplate other = (SmsTemplate) o;
        return variables == other.variables && Objects.equals(text, other.text);
    }

    @Override
    public int hashCode() {
        return Objects.hash(text, variables);
    }

    @Override
    public String toString() {
        return "SmsTemplate{text='" + text + '\'' + ", variables=" + variables + '}';
    }
}
