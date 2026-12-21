package com.springedge.whatsapp;

import com.springedge.ValidationException;
import com.springedge.internal.Values;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Inspects WhatsApp message templates and builds validated {@code components} payloads. */
public final class Templates {
    private static final Pattern VAR_RE = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_]+)\\s*\\}\\}");
    private static final Pattern DIGITS = Pattern.compile("\\A[0-9]+\\z");
    private static final Pattern HTTPS_URL = Pattern.compile("\\Ahttps://\\S+\\z", Pattern.CASE_INSENSITIVE);

    private Templates() {
    }

    /** Inspects a template definition and returns what header, body, and button values it requires. */
    public static TemplateRequirements requirements(Object template) {
        if (!Values.isMap(template)) {
            throw new ValidationException("Template must have a name");
        }
        Map<String, Object> t = Values.map(template);
        Object nameObj = t.get("name");
        if (!(nameObj instanceof String) || ((String) nameObj).trim().isEmpty()) {
            throw new ValidationException("Template must have a name");
        }
        String name = (String) nameObj;
        String language = Values.str(t.get("language"));
        if (language == null) language = "";
        Object catObj = t.get("category");
        String category = catObj instanceof String ? ((String) catObj).toUpperCase(Locale.ROOT) : null;

        TemplateRequirements.Header header = null;
        TemplateRequirements.Body body = new TemplateRequirements.Body(Collections.<String>emptyList(), false);
        List<TemplateRequirements.Button> buttons = new ArrayList<>();

        for (Map<String, Object> c : components(t)) {
            String type = WhatsAppUtil.asRawString(c.get("type")).toUpperCase(Locale.ROOT);
            if ("HEADER".equals(type)) {
                Object fmtObj = c.get("format");
                String format = fmtObj == null ? "TEXT" : WhatsAppUtil.asRawString(fmtObj).toUpperCase(Locale.ROOT);
                List<String> vars = "TEXT".equals(format) ? variablesIn(c.get("text")) : Collections.<String>emptyList();
                header = new TemplateRequirements.Header(format, vars);
            } else if ("BODY".equals(type)) {
                List<String> vars = variablesIn(c.get("text"));
                boolean named = !vars.isEmpty() && !DIGITS.matcher(vars.get(0)).matches();
                body = new TemplateRequirements.Body(vars, named);
            } else if ("BUTTONS".equals(type) && Values.isList(c.get("buttons"))) {
                List<Object> btnList = Values.list(c.get("buttons"));
                for (int index = 0; index < btnList.size(); index++) {
                    Object b = btnList.get(index);
                    String bt = Values.isMap(b) && Values.map(b).get("type") != null
                            ? WhatsAppUtil.asRawString(Values.map(b).get("type")).toUpperCase(Locale.ROOT)
                            : "";
                    boolean needsValue = false;
                    if ("URL".equals(bt)) {
                        needsValue = !variablesIn(Values.map(b).get("url")).isEmpty();
                    } else if ("COPY_CODE".equals(bt) || "OTP".equals(bt)) {
                        needsValue = true;
                    }
                    buttons.add(new TemplateRequirements.Button(index, bt, needsValue));
                }
            }
        }
        return new TemplateRequirements(name, language, category, header, body, buttons);
    }

    /** Builds the validated "components" array for a template from plain values. */
    public static List<Map<String, Object>> buildComponents(Object template, TemplateValues values) {
        TemplateRequirements req = requirements(template);
        List<String> problems = new ArrayList<>();
        List<Map<String, Object>> out = new ArrayList<>();

        // Header
        Object hv = values == null ? null : values.getHeader();
        TemplateRequirements.Header reqHeader = req.getHeader();
        if (reqHeader == null) {
            if (hv != null) problems.add("this template has no header");
        } else if ("TEXT".equals(reqHeader.getFormat())) {
            if (reqHeader.getVariables().isEmpty()) {
                if (hv != null) problems.add("this template's header has no variable");
            } else if (!Values.isMap(hv) || Values.map(hv).containsKey("link") || Values.map(hv).containsKey("id")) {
                problems.add("header needs {text}");
            } else {
                String t = Values.cleanParam(Values.map(hv).get("text"));
                if (t == null) {
                    problems.add("header text is missing");
                } else {
                    Map<String, Object> param = new LinkedHashMap<>();
                    param.put("type", "text");
                    param.put("text", t);
                    Map<String, Object> comp = new LinkedHashMap<>();
                    comp.put("type", "header");
                    comp.put("parameters", Collections.<Object>singletonList(param));
                    out.add(comp);
                }
            }
        } else if ("IMAGE".equals(reqHeader.getFormat())
                || "VIDEO".equals(reqHeader.getFormat())
                || "DOCUMENT".equals(reqHeader.getFormat())) {
            String kind = reqHeader.getFormat().toLowerCase(Locale.ROOT);
            if (!Values.isMap(hv)) {
                problems.add("header needs a " + kind + ": {link} or {id}");
            } else {
                Map<String, Object> hvMap = Values.map(hv);
                boolean hasLink = hvMap.get("link") != null;
                boolean hasId = hvMap.get("id") != null;
                Map<String, Object> media = new LinkedHashMap<>();
                if (hasLink == hasId) {
                    problems.add("header needs exactly one of link or id");
                } else if (hasLink) {
                    Object linkObj = hvMap.get("link");
                    if (!(linkObj instanceof String) || !HTTPS_URL.matcher((String) linkObj).matches()) {
                        problems.add("header link must be a public https:// address");
                    } else {
                        media.put("link", linkObj);
                    }
                } else {
                    String id = Values.str(hvMap.get("id"));
                    if (id == null || id.trim().isEmpty()) {
                        problems.add("header id is empty");
                    } else {
                        media.put("id", id);
                    }
                }
                if (hvMap.containsKey("text")) {
                    problems.add("header is a " + kind + ", not text");
                }
                Object fnObj = hvMap.get("filename");
                if (fnObj != null) {
                    if (!"document".equals(kind)) {
                        problems.add("filename is only for a document header");
                    } else if (!(fnObj instanceof String) || ((String) fnObj).trim().isEmpty()) {
                        problems.add("filename is empty");
                    } else {
                        media.put("filename", fnObj);
                    }
                }
                Map<String, Object> param = new LinkedHashMap<>();
                param.put("type", kind);
                param.put(kind, media);
                Map<String, Object> comp = new LinkedHashMap<>();
                comp.put("type", "header");
                comp.put("parameters", Collections.<Object>singletonList(param));
                out.add(comp);
            }
        } else if ("LOCATION".equals(reqHeader.getFormat())) {
            Object locObj = Values.isMap(hv) ? Values.map(hv).get("location") : null;
            if (!Values.isMap(locObj)
                    || !Values.isNumber(Values.map(locObj).get("latitude"))
                    || !Values.isNumber(Values.map(locObj).get("longitude"))) {
                problems.add("header needs {location: {latitude, longitude}}");
            } else {
                Map<String, Object> param = new LinkedHashMap<>();
                param.put("type", "location");
                param.put("location", locObj);
                Map<String, Object> comp = new LinkedHashMap<>();
                comp.put("type", "header");
                comp.put("parameters", Collections.<Object>singletonList(param));
                out.add(comp);
            }
        } else {
            problems.add("header format " + reqHeader.getFormat() + " is not supported");
        }

        // Body
        Object bv = values == null ? null : values.getBody();
        List<String> vars = req.getBody().getVariables();
        String firstBodyValue = null;
        if (vars.isEmpty()) {
            boolean has = Values.isList(bv) ? !Values.list(bv).isEmpty()
                    : (Values.isMap(bv) ? !Values.map(bv).isEmpty() : bv != null);
            if (has) problems.add("this template's body has no variables");
        } else {
            List<Object> ordered = null;
            if (req.getBody().isNamed()) {
                if (!Values.isMap(bv)) {
                    problems.add("body needs named values: " + String.join(", ", vars));
                } else {
                    Map<String, Object> bvMap = Values.map(bv);
                    for (Object kObj : bvMap.keySet()) {
                        String k = String.valueOf(kObj);
                        if (!vars.contains(k)) problems.add("body has no variable \"" + k + "\"");
                    }
                    ordered = new ArrayList<>(vars.size());
                    for (String k : vars) ordered.add(bvMap.get(k));
                }
            } else if (Values.isList(bv)) {
                List<Object> bvList = Values.list(bv);
                if (bvList.size() != vars.size()) {
                    problems.add("body needs " + vars.size() + " values, got " + bvList.size());
                } else {
                    ordered = bvList;
                }
            } else if (Values.isMap(bv)) {
                Map<String, Object> bvMap = Values.map(bv);
                if (bvMap.size() != vars.size() || !bvMap.keySet().containsAll(vars)) {
                    StringBuilder placeholders = new StringBuilder();
                    for (int i = 0; i < vars.size(); i++) {
                        if (i > 0) placeholders.append(", ");
                        placeholders.append("{{").append(vars.get(i)).append("}}");
                    }
                    problems.add("body needs values for " + placeholders);
                } else {
                    ordered = new ArrayList<>(vars.size());
                    for (String k : vars) ordered.add(bvMap.get(k));
                }
            } else {
                problems.add("body needs " + vars.size() + " values");
            }

            if (ordered != null) {
                List<Map<String, Object>> params = new ArrayList<>();
                for (int i = 0; i < ordered.size(); i++) {
                    String t = Values.cleanParam(ordered.get(i));
                    if (t == null) {
                        problems.add("body value {{" + vars.get(i) + "}} is missing or empty");
                    } else {
                        if (i == 0) firstBodyValue = t;
                        Map<String, Object> p = new LinkedHashMap<>();
                        p.put("type", "text");
                        if (req.getBody().isNamed()) {
                            p.put("parameter_name", vars.get(i));
                        }
                        p.put("text", t);
                        params.add(p);
                    }
                }
                if (params.size() == vars.size()) {
                    Map<String, Object> comp = new LinkedHashMap<>();
                    comp.put("type", "body");
                    comp.put("parameters", params);
                    out.add(comp);
                }
            }
        }

        // Buttons
        Map<Long, Object> given = buttonMap(values == null ? null : values.getButtons(), problems);
        for (Long idx : given.keySet()) {
            TemplateRequirements.Button matched = null;
            for (TemplateRequirements.Button b : req.getButtons()) {
                if (b.getIndex() == idx.longValue()) {
                    matched = b;
                    break;
                }
            }
            if (matched == null || !matched.isNeedsValue()) {
                problems.add("button " + idx + " takes no value");
            }
        }
        for (TemplateRequirements.Button b : req.getButtons()) {
            if (!b.isNeedsValue()) continue;
            Object raw = given.get(Long.valueOf(b.getIndex()));
            if (raw == null && "AUTHENTICATION".equals(req.getCategory()) && vars.size() == 1) {
                raw = firstBodyValue;
            }
            String t = Values.cleanParam(raw);
            if (t == null) {
                problems.add("button " + b.getIndex() + " needs a value");
                continue;
            }
            Map<String, Object> comp = new LinkedHashMap<>();
            comp.put("type", "button");
            if ("COPY_CODE".equals(b.getType())) {
                comp.put("sub_type", "copy_code");
                comp.put("index", String.valueOf(b.getIndex()));
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("type", "coupon_code");
                p.put("coupon_code", t);
                comp.put("parameters", Collections.<Object>singletonList(p));
            } else {
                comp.put("sub_type", "url");
                comp.put("index", String.valueOf(b.getIndex()));
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("type", "text");
                p.put("text", t);
                comp.put("parameters", Collections.<Object>singletonList(p));
            }
            out.add(comp);
        }

        if (!problems.isEmpty()) {
            throw new ValidationException("Template \"" + req.getName() + "\": " + String.join("; ", problems));
        }
        return Collections.unmodifiableList(out);
    }

    private static List<Map<String, Object>> components(Map<String, Object> template) {
        Object comps = template.get("components");
        if (!Values.isList(comps)) return Collections.emptyList();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : Values.list(comps)) {
            if (Values.isMap(item)) {
                out.add(Values.map(item));
            }
        }
        return out;
    }

    private static List<String> variablesIn(Object text) {
        if (!(text instanceof String)) return Collections.emptyList();
        List<String> seen = new ArrayList<>();
        Matcher m = VAR_RE.matcher((String) text);
        while (m.find()) {
            String v = m.group(1);
            if (!seen.contains(v)) seen.add(v);
        }
        if (!seen.isEmpty() && allDigits(seen)) {
            Collections.sort(seen, new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    return new BigInteger(a).compareTo(new BigInteger(b));
                }
            });
        }
        return Collections.unmodifiableList(seen);
    }

    private static boolean allDigits(List<String> items) {
        for (String item : items) {
            if (!DIGITS.matcher(item).matches()) return false;
        }
        return true;
    }

    private static Map<Long, Object> buttonMap(Object v, List<String> problems) {
        Map<Long, Object> out = new LinkedHashMap<>();
        if (v == null) return out;
        if (Values.isList(v)) {
            List<Object> list = Values.list(v);
            for (int i = 0; i < list.size(); i++) {
                Object x = list.get(i);
                if (x != null) out.put(Long.valueOf(i), x);
            }
        } else if (Values.isMap(v)) {
            Map<String, Object> map = Values.map(v);
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                String k = String.valueOf(entry.getKey());
                if (!DIGITS.matcher(k).matches()) {
                    problems.add("button key \"" + k + "\" must be the button's place, from 0");
                } else {
                    try {
                        out.put(Long.valueOf(Long.parseLong(k)), entry.getValue());
                    } catch (NumberFormatException e) {
                        problems.add("button key \"" + k + "\" must be the button's place, from 0");
                    }
                }
            }
        } else {
            problems.add("buttons must be a list or a map by place");
        }
        return out;
    }
}
