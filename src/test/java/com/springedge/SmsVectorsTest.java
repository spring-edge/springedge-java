package com.springedge;

import com.springedge.SpringEdgeException.SmsErrorReason;
import com.springedge.http.HttpRequest;
import com.springedge.http.HttpResponse;
import com.springedge.internal.Json;
import com.springedge.internal.Values;
import com.springedge.sms.DeliveryReports;
import com.springedge.sms.SmsClient;
import com.springedge.sms.SmsConfig;
import com.springedge.sms.SmsOptions;
import com.springedge.sms.SmsParts;
import com.springedge.sms.SmsSender;
import com.springedge.sms.SmsStatus;
import com.springedge.sms.SmsStatuses;
import com.springedge.sms.SmsTemplate;
import com.springedge.sms.SmsText;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class SmsVectorsTest {

    @TestFactory
    List<DynamicTest> smsVectors() throws Exception {
        Map<String, Object> root = loadVectors();
        Map<String, Object> rootConfig = Values.map(root.get("config"));
        List<DynamicTest> tests = new ArrayList<>();

        addSmsPhoneTests(tests, Values.list(root.get("smsPhone")));
        addRecipientsTests(tests, Values.list(root.get("recipients")));
        addNeedsUnicodeTests(tests, Values.list(root.get("needsUnicode")));
        addCountPartsTests(tests, Values.list(root.get("countParts")));
        addFillTemplateTests(tests, Values.list(root.get("fillTemplate")));
        addDeliveryReportTests(tests, Values.list(root.get("deliveryReport")));
        addStatusInfoTests(tests, Values.list(root.get("statusInfo")));
        addSmsReasonTests(tests, Values.list(root.get("smsReason")));
        addRequestTests(tests, rootConfig, Values.list(root.get("requests")));

        return tests;
    }

    private static void addSmsPhoneTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            final String input = (String) c.get("input");
            tests.add(DynamicTest.dynamicTest("smsPhone #" + i + " (" + input + ")", () -> {
                if (Boolean.TRUE.equals(c.get("error"))) {
                    ValidationException ex = assertThrows(ValidationException.class,
                            () -> Phone.normalizeIndianMobile(input));
                    assertEquals("invalid", ex.getKind().value());
                } else {
                    assertEquals(c.get("output"), Phone.normalizeIndianMobile(input));
                }
            }));
        }
    }

    private static void addRecipientsTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            final Object input = c.get("input");
            tests.add(DynamicTest.dynamicTest("recipients #" + i, () -> {
                if (Boolean.TRUE.equals(c.get("error"))) {
                    ValidationException ex = assertThrows(ValidationException.class, () -> {
                        if (input instanceof String) {
                            SmsText.recipients((String) input);
                        } else {
                            SmsText.recipients(toStringList(Values.list(input)));
                        }
                    });
                    assertEquals("invalid", ex.getKind().value());
                } else {
                    List<String> actual = input instanceof String
                            ? SmsText.recipients((String) input)
                            : SmsText.recipients(toStringList(Values.list(input)));
                    assertDeepEquals(c.get("output"), actual);
                }
            }));
        }
    }

    private static void addNeedsUnicodeTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            tests.add(DynamicTest.dynamicTest("needsUnicode #" + i, () ->
                    assertEquals(c.get("unicode"), SmsText.needsUnicode((String) c.get("text")))));
        }
    }

    private static void addCountPartsTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            tests.add(DynamicTest.dynamicTest("countParts #" + i, () -> {
                SmsParts parts = SmsText.countParts((String) c.get("text"));
                assertDeepEquals(c.get("result"), parts.toMap());
            }));
        }
    }

    private static void addFillTemplateTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            final String template = (String) c.get("template");
            final List<Object> values = Values.list(c.get("values"));
            tests.add(DynamicTest.dynamicTest("fillTemplate #" + i, () -> {
                if (Boolean.TRUE.equals(c.get("error"))) {
                    ValidationException ex = assertThrows(ValidationException.class,
                            () -> SmsText.fillTemplate(template, values));
                    assertEquals("invalid", ex.getKind().value());
                } else {
                    assertEquals(c.get("output"), SmsText.fillTemplate(template, values));
                }
            }));
        }
    }

    private static void addDeliveryReportTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            final Map<String, String> params = toStringMap(Values.map(c.get("params")));
            tests.add(DynamicTest.dynamicTest("deliveryReport #" + i, () -> {
                if (Boolean.TRUE.equals(c.get("error"))) {
                    ValidationException ex = assertThrows(ValidationException.class,
                            () -> DeliveryReports.parse(params));
                    assertEquals("invalid", ex.getKind().value());
                } else {
                    assertDeepEquals(c.get("result"), DeliveryReports.parse(params).toMap());
                }
            }));
        }
    }

    private static void addStatusInfoTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            final String status = (String) c.get("status");
            tests.add(DynamicTest.dynamicTest("statusInfo #" + i + " (" + status + ")", () -> {
                assertEquals(c.get("final"), SmsStatuses.isFinal(status));
                assertEquals(c.get("delivered"), SmsStatuses.isDelivered(status));
                assertEquals(c.get("description"), SmsStatuses.describe(status));
            }));
        }
    }

    private static void addSmsReasonTests(List<DynamicTest> tests, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            final String text = (String) c.get("text");
            tests.add(DynamicTest.dynamicTest("smsReason #" + i + " (" + text + ")", () -> {
                SmsErrorReason reason = SmsText.reasonFor(text);
                assertEquals(c.get("reason"), reason == null ? null : reason.value());
            }));
        }
    }

    private static void addRequestTests(List<DynamicTest> tests, Map<String, Object> rootConfig, List<Object> cases) {
        for (int i = 0; i < cases.size(); i++) {
            final Map<String, Object> c = Values.map(cases.get(i));
            final String id = String.valueOf(c.get("id"));
            tests.add(DynamicTest.dynamicTest("requests: " + id, () -> runRequestCase(rootConfig, c)));
        }
    }

    private static void runRequestCase(Map<String, Object> rootConfig, Map<String, Object> c) {
        Map<String, Object> merged = new LinkedHashMap<>(rootConfig);
        if (c.get("config") != null) {
            merged.putAll(Values.map(c.get("config")));
        }

        final Deque<Map<String, Object>> queue = new ArrayDeque<>();
        for (Object r : Values.list(c.get("responses"))) {
            queue.addLast(Values.map(r));
        }

        final List<HttpRequest> sent = new ArrayList<>();
        final List<Long> sleeps = new ArrayList<>();

        SmsConfig.Builder cb = SmsConfig.builder((String) merged.get("apiKey"));
        if (merged.get("sender") != null) {
            cb.sender((String) merged.get("sender"));
        }
        if (merged.get("baseUrl") != null) {
            cb.baseUrl((String) merged.get("baseUrl"));
        }
        if (merged.get("timeoutMs") != null) {
            cb.timeoutMs(((Number) merged.get("timeoutMs")).intValue());
        }
        if (merged.get("maxRetries") != null) {
            cb.maxRetries(((Number) merged.get("maxRetries")).intValue());
        }
        if (merged.get("userAgent") != null) {
            cb.userAgent((String) merged.get("userAgent"));
        }
        cb.transport(req -> {
            sent.add(req);
            Map<String, Object> r = queue.pollFirst();
            if (r == null) {
                throw new AssertionError("Unexpected extra request #" + sent.size());
            }
            if (r.containsKey("throw")) {
                throw new IOException((String) r.get("throw"));
            }
            int status = ((Number) r.get("status")).intValue();
            Map<String, String> headers = new LinkedHashMap<>();
            if (r.get("headers") != null) {
                for (Map.Entry<String, Object> he : Values.map(r.get("headers")).entrySet()) {
                    headers.put(he.getKey(), String.valueOf(he.getValue()));
                }
            }
            byte[] body;
            if (r.containsKey("json")) {
                body = Json.stringify(r.get("json")).getBytes(StandardCharsets.UTF_8);
            } else {
                String text = r.get("text") == null ? "" : (String) r.get("text");
                body = text.getBytes(StandardCharsets.UTF_8);
            }
            return new HttpResponse(status, headers, body);
        });
        cb.sleeper(sleeps::add);

        SmsClient client = new SmsClient(cb.build());
        String call = (String) c.get("call");
        List<Object> args = Values.list(c.get("args"));

        Object result = null;
        SpringEdgeException error = null;
        try {
            result = invoke(client, call, args);
        } catch (SpringEdgeException ex) {
            error = ex;
        }

        if (c.containsKey("error")) {
            assertNotNull(error, "Expected SpringEdgeException");
            Map<String, Object> expectedErr = Values.map(c.get("error"));
            for (Map.Entry<String, Object> entry : expectedErr.entrySet()) {
                String k = entry.getKey();
                Object v = entry.getValue();
                switch (k) {
                    case "kind":
                        assertEquals(v, error.getKind().value(), "error.kind");
                        break;
                    case "smsReason":
                        assertEquals(v, error.getSmsReason() == null ? null : error.getSmsReason().value(),
                                "error.smsReason");
                        break;
                    case "httpStatus":
                        assertDeepEquals(v, error.getHttpStatus());
                        break;
                    case "code":
                        assertDeepEquals(v, error.getCode());
                        break;
                    case "retryAfter":
                        assertDeepEquals(v, error.getRetryAfter());
                        break;
                    case "details":
                        assertEquals(v, error.getDetails(), "error.details");
                        break;
                    case "canFallBackToSms":
                        assertEquals(v, error.canFallBackToSms(), "error.canFallBackToSms");
                        break;
                    case "message":
                        assertEquals(v, error.getMessage(), "error.message");
                        break;
                    default:
                        fail("Unknown error expectation key: " + k);
                }
            }
        } else {
            if (error != null) {
                throw error;
            }
            assertDeepEquals(c.get("result"), result);
        }

        List<Object> expectedReqs = Values.list(c.get("expect"));
        assertEquals(expectedReqs.size(), sent.size(), "number of requests");
        for (int i = 0; i < expectedReqs.size(); i++) {
            Map<String, Object> ex = Values.map(expectedReqs.get(i));
            HttpRequest req = sent.get(i);
            assertEquals(ex.get("method"), req.getMethod(), "request method");
            assertEquals(ex.get("url"), req.getUrl(), "request url");

            if (ex.get("headers") != null) {
                for (Map.Entry<String, Object> h : Values.map(ex.get("headers")).entrySet()) {
                    assertEquals(h.getValue(), req.getHeaders().get(h.getKey().toLowerCase(Locale.ROOT)),
                            "header " + h.getKey());
                }
            }
            if (ex.get("headersAbsent") != null) {
                for (Object h : Values.list(ex.get("headersAbsent"))) {
                    String name = ((String) h).toLowerCase(Locale.ROOT);
                    assertFalse(req.getHeaders().containsKey(name), "header absent " + h);
                }
            }
            if (ex.get("form") != null) {
                Map<String, String> expectedForm = toStringMap(Values.map(ex.get("form")));
                Map<String, String> actualForm = decodeForm(req.getBody());
                assertEquals(expectedForm, actualForm, "form body");
            }
        }

        List<Object> expectedSleeps = c.get("sleeps") == null
                ? Collections.emptyList()
                : Values.list(c.get("sleeps"));
        assertDeepEquals(expectedSleeps, sleeps);
    }

    private static Object invoke(SmsClient client, String call, List<Object> args) {
        switch (call) {
            case "send": {
                Object toArg = args.get(0);
                String message = (String) args.get(1);
                SmsOptions opts = null;
                if (args.size() > 2 && args.get(2) != null) {
                    Map<String, Object> om = Values.map(args.get(2));
                    opts = SmsOptions.create();
                    if (om.containsKey("sender")) {
                        opts.sender((String) om.get("sender"));
                    }
                    if (om.containsKey("unicode")) {
                        opts.unicode((Boolean) om.get("unicode"));
                    }
                    if (om.containsKey("callbackUrl")) {
                        opts.callbackUrl((String) om.get("callbackUrl"));
                    }
                    if (om.containsKey("label")) {
                        opts.label((String) om.get("label"));
                    }
                }
                if (toArg instanceof String) {
                    return (opts == null
                            ? client.send((String) toArg, message)
                            : client.send((String) toArg, message, opts)).toMap();
                }
                List<String> toList = toStringList(Values.list(toArg));
                return (opts == null
                        ? client.send(toList, message)
                        : client.send(toList, message, opts)).toMap();
            }
            case "getStatus":
                return client.getStatus((String) args.get(0)).toMap();
            case "getGroupStatus": {
                Object gid = args.get(0);
                List<SmsStatus> list = gid instanceof Number
                        ? client.getGroupStatus(((Number) gid).longValue())
                        : client.getGroupStatus((String) gid);
                List<Map<String, Object>> maps = new ArrayList<>(list.size());
                for (SmsStatus s : list) {
                    maps.add(s.toMap());
                }
                return maps;
            }
            case "getBalance":
                return client.getBalance();
            case "listSenders": {
                List<SmsSender> list = client.listSenders();
                List<Map<String, Object>> maps = new ArrayList<>(list.size());
                for (SmsSender s : list) {
                    maps.add(s.toMap());
                }
                return maps;
            }
            case "listTemplates": {
                List<SmsTemplate> list = args.isEmpty()
                        ? client.listTemplates()
                        : client.listTemplates((String) args.get(0));
                List<Map<String, Object>> maps = new ArrayList<>(list.size());
                for (SmsTemplate t : list) {
                    maps.add(t.toMap());
                }
                return maps;
            }
            default:
                throw new IllegalArgumentException("Unknown call: " + call);
        }
    }

    private static Map<String, Object> loadVectors() throws Exception {
        try (InputStream in = SmsVectorsTest.class.getResourceAsStream("/spec/sms-vectors.json")) {
            assertNotNull(in, "Missing /spec/sms-vectors.json on classpath");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return Values.map(Json.parse(new String(out.toByteArray(), StandardCharsets.UTF_8)));
        }
    }

    private static List<String> toStringList(List<Object> list) {
        List<String> out = new ArrayList<>(list.size());
        for (Object o : list) {
            out.add((String) o);
        }
        return out;
    }

    private static Map<String, String> toStringMap(Map<String, Object> m) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : m.entrySet()) {
            out.put(e.getKey(), e.getValue() == null ? null : String.valueOf(e.getValue()));
        }
        return out;
    }

    private static Map<String, String> decodeForm(byte[] body) {
        assertNotNull(body, "Request body must not be null");
        String text = new String(body, StandardCharsets.UTF_8);
        Map<String, String> out = new LinkedHashMap<>();
        if (text.isEmpty()) {
            return out;
        }
        String[] pairs = text.split("&", -1);
        for (String pair : pairs) {
            int eq = pair.indexOf('=');
            assertTrue(eq >= 0, "Malformed form pair: " + pair);
            String k = urlDecode(pair.substring(0, eq));
            String v = urlDecode(pair.substring(eq + 1));
            assertFalse(out.containsKey(k), "Duplicate form key: " + k);
            out.put(k, v);
        }
        return out;
    }

    private static String urlDecode(String s) {
        try {
            return URLDecoder.decode(s, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    private static void assertDeepEquals(Object expected, Object actual) {
        if (expected == null && actual == null) {
            return;
        }
        if (expected == null || actual == null) {
            fail("Expected " + expected + " but got " + actual);
        }
        if (expected instanceof Number && actual instanceof Number) {
            BigDecimal a = toBigDecimal((Number) expected);
            BigDecimal b = toBigDecimal((Number) actual);
            assertEquals(0, a.compareTo(b), "Expected number " + expected + " but got " + actual);
            return;
        }
        if (expected instanceof Map && actual instanceof Map) {
            Map<?, ?> em = (Map<?, ?>) expected;
            Map<?, ?> am = (Map<?, ?>) actual;
            assertEquals(em.keySet(), am.keySet(), "Map keys differ");
            for (Object key : em.keySet()) {
                assertDeepEquals(em.get(key), am.get(key));
            }
            return;
        }
        if (expected instanceof List && actual instanceof List) {
            List<?> el = (List<?>) expected;
            List<?> al = (List<?>) actual;
            assertEquals(el.size(), al.size(), "List sizes differ");
            for (int i = 0; i < el.size(); i++) {
                assertDeepEquals(el.get(i), al.get(i));
            }
            return;
        }
        assertEquals(expected, actual);
    }

    private static BigDecimal toBigDecimal(Number n) {
        if (n instanceof BigDecimal) {
            return (BigDecimal) n;
        }
        if (n instanceof Long || n instanceof Integer || n instanceof Short || n instanceof Byte) {
            return BigDecimal.valueOf(n.longValue());
        }
        double d = n.doubleValue();
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            fail("Non-finite number: " + n);
        }
        return BigDecimal.valueOf(d);
    }
}
