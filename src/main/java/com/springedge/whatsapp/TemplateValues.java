package com.springedge.whatsapp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Values used to fill placeholders in a WhatsApp message template. */
public final class TemplateValues {
    private Object body;
    private Object header;
    private Object buttons;

    /** Creates empty template values. */
    public TemplateValues() {
    }

    /** Creates empty template values. */
    public static TemplateValues create() {
        return new TemplateValues();
    }

    /** Builds template values from a map with optional "body", "header", and "buttons" keys. */
    public static TemplateValues fromMap(Map<String, ?> map) {
        TemplateValues tv = new TemplateValues();
        if (map != null) {
            tv.body = map.get("body");
            tv.header = map.get("header");
            tv.buttons = map.get("buttons");
        }
        return tv;
    }

    /** Sets positional body variable values in template order. */
    public TemplateValues body(List<?> values) {
        this.body = values == null ? null : new ArrayList<Object>(values);
        return this;
    }

    /** Sets body variable values keyed by placeholder name or 1-based position. */
    public TemplateValues body(Map<String, ?> values) {
        this.body = values == null ? null : new LinkedHashMap<String, Object>(values);
        return this;
    }

    /** Sets raw header parameters (such as link/id/filename for media or location). */
    public TemplateValues header(Map<String, ?> header) {
        this.header = header == null ? null : new LinkedHashMap<String, Object>(header);
        return this;
    }

    /** Sets a text header variable value. */
    public TemplateValues headerText(String text) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("text", text);
        this.header = m;
        return this;
    }

    /** Sets a media header public HTTPS URL. */
    public TemplateValues headerLink(String link) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("link", link);
        this.header = m;
        return this;
    }

    /** Sets a media header uploaded media ID. */
    public TemplateValues headerId(String id) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        this.header = m;
        return this;
    }

    /** Sets button parameter values in template order. */
    public TemplateValues buttons(List<?> values) {
        this.buttons = values == null ? null : new ArrayList<Object>(values);
        return this;
    }

    /** Sets button parameter values keyed by 0-based button index. */
    public TemplateValues buttons(Map<String, ?> values) {
        this.buttons = values == null ? null : new LinkedHashMap<String, Object>(values);
        return this;
    }

    /** Returns the raw body values object, or null. */
    public Object getBody() {
        return body;
    }

    /** Returns the raw header values object, or null. */
    public Object getHeader() {
        return header;
    }

    /** Returns the raw button values object, or null. */
    public Object getButtons() {
        return buttons;
    }
}
