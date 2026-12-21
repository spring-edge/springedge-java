package com.springedge.whatsapp;

import java.util.Objects;

/** One quick-reply button for {@link WhatsAppClient#sendButtons(String, String, java.util.List)}. */
public final class Button {
    private final String id;
    private final String title;

    private Button(String id, String title) {
        this.id = id;
        this.title = title;
    }

    /** Creates a reply button with a unique payload ID and visible title (up to 20 characters). */
    public static Button of(String id, String title) {
        return new Button(id, title);
    }

    /** Returns the button ID returned in webhook replies. */
    public String getId() {
        return id;
    }

    /** Returns the button label shown to the customer. */
    public String getTitle() {
        return title;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Button)) return false;
        Button that = (Button) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title);
    }

    @Override
    public String toString() {
        return "Button{id='" + id + "', title='" + title + "'}";
    }
}
