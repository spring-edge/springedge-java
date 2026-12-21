package com.springedge.whatsapp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Describes the header, body, and button values required to send a WhatsApp template. */
public final class TemplateRequirements {
    private final String name;
    private final String language;
    private final String category;
    private final Header header;
    private final Body body;
    private final List<Button> buttons;

    /** Creates template requirements. */
    public TemplateRequirements(String name, String language, String category,
                                Header header, Body body, List<Button> buttons) {
        this.name = name;
        this.language = language;
        this.category = category;
        this.header = header;
        this.body = body;
        this.buttons = WhatsAppUtil.copyList(buttons);
    }

    /** Returns the template name. */
    public String getName() {
        return name;
    }

    /** Returns the template language code (empty string if absent). */
    public String getLanguage() {
        return language;
    }

    /** Returns the upper-case template category, or null. */
    public String getCategory() {
        return category;
    }

    /** Returns header requirements, or null if the template has no header. */
    public Header getHeader() {
        return header;
    }

    /** Returns body placeholder requirements. */
    public Body getBody() {
        return body;
    }

    /** Returns requirements for every button defined in the template. */
    public List<Button> getButtons() {
        return buttons;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("language", language);
        m.put("category", category);
        m.put("header", header == null ? null : header.toMap());
        m.put("body", body.toMap());
        List<Map<String, Object>> btns = new ArrayList<>(buttons.size());
        for (Button b : buttons) {
            btns.add(b.toMap());
        }
        m.put("buttons", btns);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TemplateRequirements)) return false;
        TemplateRequirements that = (TemplateRequirements) o;
        return Objects.equals(name, that.name)
                && Objects.equals(language, that.language)
                && Objects.equals(category, that.category)
                && Objects.equals(header, that.header)
                && Objects.equals(body, that.body)
                && Objects.equals(buttons, that.buttons);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, language, category, header, body, buttons);
    }

    @Override
    public String toString() {
        return "TemplateRequirements{name='" + name + "', language='" + language + "', category='" + category
                + "', header=" + header + ", body=" + body + ", buttons=" + buttons + '}';
    }

    /** Header requirements for a template. */
    public static final class Header {
        private final String format;
        private final List<String> variables;

        /** Creates header requirements. */
        public Header(String format, List<String> variables) {
            this.format = format;
            this.variables = WhatsAppUtil.copyList(variables);
        }

        /** Returns the upper-case header format (such as "TEXT", "IMAGE", "DOCUMENT", "VIDEO", or "LOCATION"). */
        public String getFormat() {
            return format;
        }

        /** Returns placeholder variable names or numbers for a TEXT header. */
        public List<String> getVariables() {
            return variables;
        }

        /** Returns a map representation using the SDK's standard field names. */
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("format", format);
            m.put("variables", variables);
            return m;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Header)) return false;
            Header that = (Header) o;
            return Objects.equals(format, that.format) && Objects.equals(variables, that.variables);
        }

        @Override
        public int hashCode() {
            return Objects.hash(format, variables);
        }

        @Override
        public String toString() {
            return "Header{format='" + format + "', variables=" + variables + '}';
        }
    }

    /** Body requirements for a template. */
    public static final class Body {
        private final List<String> variables;
        private final boolean named;

        /** Creates body requirements. */
        public Body(List<String> variables, boolean named) {
            this.variables = WhatsAppUtil.copyList(variables);
            this.named = named;
        }

        /** Returns placeholder variable names or sorted numbers. */
        public List<String> getVariables() {
            return variables;
        }

        /** Returns true if placeholders use parameter names rather than numbers. */
        public boolean isNamed() {
            return named;
        }

        /** Returns a map representation using the SDK's standard field names. */
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("variables", variables);
            m.put("named", named);
            return m;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Body)) return false;
            Body that = (Body) o;
            return named == that.named && Objects.equals(variables, that.variables);
        }

        @Override
        public int hashCode() {
            return Objects.hash(variables, named);
        }

        @Override
        public String toString() {
            return "Body{variables=" + variables + ", named=" + named + '}';
        }
    }

    /** Requirement entry for one template button. */
    public static final class Button {
        private final int index;
        private final String type;
        private final boolean needsValue;

        /** Creates a button requirement entry. */
        public Button(int index, String type, boolean needsValue) {
            this.index = index;
            this.type = type;
            this.needsValue = needsValue;
        }

        /** Returns the 0-based button position in the template. */
        public int getIndex() {
            return index;
        }

        /** Returns the upper-case button type (such as "URL", "COPY_CODE", "OTP", or "QUICK_REPLY"). */
        public String getType() {
            return type;
        }

        /** Returns true if this button requires a runtime value when sending. */
        public boolean isNeedsValue() {
            return needsValue;
        }

        /** Returns a map representation using the SDK's standard field names. */
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", index);
            m.put("type", type);
            m.put("needsValue", needsValue);
            return m;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Button)) return false;
            Button that = (Button) o;
            return index == that.index && needsValue == that.needsValue && Objects.equals(type, that.type);
        }

        @Override
        public int hashCode() {
            return Objects.hash(index, type, needsValue);
        }

        @Override
        public String toString() {
            return "Button{index=" + index + ", type='" + type + "', needsValue=" + needsValue + '}';
        }
    }
}
