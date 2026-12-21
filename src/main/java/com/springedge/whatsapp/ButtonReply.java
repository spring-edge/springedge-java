package com.springedge.whatsapp;

import com.springedge.internal.Values;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Button or list reply details in an incoming {@link MessageEvent}. */
public final class ButtonReply {
    private final String id;
    private final String title;

    /** Creates a button reply reference. */
    public ButtonReply(String id, String title) {
        this.id = id;
        this.title = title;
    }

    static ButtonReply fromMap(Map<String, ?> map) {
        return new ButtonReply(Values.str(map.get("id")), Values.str(map.get("title")));
    }

    /** Returns the selected button or row ID, or null. */
    public String getId() {
        return id;
    }

    /** Returns the button or row title, or null. */
    public String getTitle() {
        return title;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ButtonReply)) return false;
        ButtonReply that = (ButtonReply) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title);
    }

    @Override
    public String toString() {
        return "ButtonReply{id='" + id + "', title='" + title + "'}";
    }
}
