package com.springedge.whatsapp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** One section of rows for {@link WhatsAppClient#sendList(String, String, String, List)}. */
public final class ListSection {
    private final String title;
    private final List<ListRow> rows;

    private ListSection(String title, List<ListRow> rows) {
        this.title = title;
        this.rows = rows == null ? null : Collections.unmodifiableList(new ArrayList<>(rows));
    }

    /** Creates a section with an optional title (may be null when there is only one section) and rows. */
    public static ListSection of(String title, List<ListRow> rows) {
        return new ListSection(title, rows);
    }

    /** Creates a section without a title. */
    public static ListSection of(List<ListRow> rows) {
        return new ListSection(null, rows);
    }

    /** Returns the section title, or null. */
    public String getTitle() {
        return title;
    }

    /** Returns the rows in this section, or null if none were supplied. */
    public List<ListRow> getRows() {
        return rows;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ListSection)) return false;
        ListSection that = (ListSection) o;
        return Objects.equals(title, that.title) && Objects.equals(rows, that.rows);
    }

    @Override
    public int hashCode() {
        return Objects.hash(title, rows);
    }

    @Override
    public String toString() {
        return "ListSection{title='" + title + "', rows=" + rows + '}';
    }
}
