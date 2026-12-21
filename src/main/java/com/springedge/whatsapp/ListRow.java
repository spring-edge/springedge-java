package com.springedge.whatsapp;

import java.util.Objects;

/** One selectable row inside a {@link ListSection}. */
public final class ListRow {
    private final String id;
    private final String title;
    private final String description;

    private ListRow(String id, String title, String description) {
        this.id = id;
        this.title = title;
        this.description = description;
    }

    /** Creates a list row without a description. */
    public static ListRow of(String id, String title) {
        return new ListRow(id, title, null);
    }

    /** Creates a list row with an optional description. */
    public static ListRow of(String id, String title, String description) {
        return new ListRow(id, title, description);
    }

    /** Returns the row ID returned in webhook replies. */
    public String getId() {
        return id;
    }

    /** Returns the row title (up to 24 characters). */
    public String getTitle() {
        return title;
    }

    /** Returns the optional row description (up to 72 characters), or null. */
    public String getDescription() {
        return description;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ListRow)) return false;
        ListRow that = (ListRow) o;
        return Objects.equals(id, that.id)
                && Objects.equals(title, that.title)
                && Objects.equals(description, that.description);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, description);
    }

    @Override
    public String toString() {
        return "ListRow{id='" + id + "', title='" + title + "', description='" + description + "'}";
    }
}
