package com.springedge;

import com.springedge.http.HttpRequest;
import com.springedge.http.HttpResponse;
import com.springedge.http.Sleeper;
import com.springedge.http.Transport;
import com.springedge.internal.Json;
import com.springedge.internal.Values;
import com.springedge.whatsapp.Button;
import com.springedge.whatsapp.ConnectionResult;
import com.springedge.whatsapp.Idempotency;
import com.springedge.whatsapp.ListRow;
import com.springedge.whatsapp.ListSection;
import com.springedge.whatsapp.Location;
import com.springedge.whatsapp.Media;
import com.springedge.whatsapp.MediaInfo;
import com.springedge.whatsapp.MessageStatus;
import com.springedge.whatsapp.SendOptions;
import com.springedge.whatsapp.SendResult;
import com.springedge.whatsapp.TemplateRequirements;
import com.springedge.whatsapp.TemplateValues;
import com.springedge.whatsapp.Templates;
import com.springedge.whatsapp.WebhookEvent;
import com.springedge.whatsapp.Webhooks;
import com.springedge.whatsapp.WhatsAppClient;
import com.springedge.whatsapp.WhatsAppConfig;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Runs the shared WhatsApp test vectors in /spec/whatsapp-vectors.json plus Java-specific checks. */
public class WhatsAppVectorsTest {
    private static final Map<String, Object> V = loadVectors();
    private static final Pattern NAME_RE = Pattern.compile("\\bname=\"([^\"]*)\"");
    private static final Pattern FILENAME_RE = Pattern.compile("\\bfilename=\"([^\"]*)\"");
    private static final Pattern CTYPE_RE = Pattern.compile("Content-Type: ([^\\r\\n]*)", Pattern.CASE_INSENSITIVE);
    private static final byte[] CRLFCRLF = new byte[]{'\r', '\n', '\r', '\n'};

    private static Map<String, Object> loadVectors() {
        try (InputStream in = WhatsAppVectorsTest.class.getResourceAsStream("/spec/whatsapp-vectors.json")) {
            if (in == null) {
                throw new IllegalStateException("Missing /spec/whatsapp-vectors.json on test classpath");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
            return Values.map(Json.parse(text));
        } catch (Exception e) {
            throw new RuntimeException("Failed to load whatsapp-vectors.json", e);
        }
    }

    @TestFactory
    List<DynamicTest> phoneVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        List<Object> cases = Values.list(V.get("phone"));
        for (int i = 0; i < cases.size(); i++) {
            Map<String, Object> c = Values.map(cases.get(i));
            Object input = c.get("input");
            tests.add(DynamicTest.dynamicTest("phone #" + i + ": " + input, () -> {
                if (Boolean.TRUE.equals(c.get("error"))) {
                    SpringEdgeException ex = assertThrows(SpringEdgeException.class, () -> Phone.normalize(input));
                    assertEquals("invalid", ex.getKind().value());
                } else {
                    assertEquals(c.get("output"), Phone.normalize(input));
                }
            }));
        }
        return tests;
    }

    @TestFactory
    List<DynamicTest> idempotencyKeyVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        List<Object> cases = Values.list(V.get("idempotencyKey"));
        for (int i = 0; i < cases.size(); i++) {
            Map<String, Object> c = Values.map(cases.get(i));
            Object[] parts = Values.list(c.get("parts")).toArray(new Object[0]);
            tests.add(DynamicTest.dynamicTest("idempotencyKey #" + i, () -> {
                if (Boolean.TRUE.equals(c.get("error"))) {
                    SpringEdgeException ex = assertThrows(SpringEdgeException.class, () -> Idempotency.key(parts));
                    assertEquals("invalid", ex.getKind().value());
                } else {
                    assertEquals(c.get("output"), Idempotency.key(parts));
                }
            }));
        }
        return tests;
    }

    @TestFactory
    List<DynamicTest> templateVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Object item : Values.list(V.get("templates"))) {
            Map<String, Object> t = Values.map(item);
            String id = (String) t.get("id");
            Object template = t.get("template");
            tests.add(DynamicTest.dynamicTest("template requirements: " + id, () -> {
                TemplateRequirements req = Templates.requirements(template);
                assertDeepEquals(t.get("requirements"), req.toMap(), id + ".requirements");
            }));
            List<Object> cases = Values.list(t.get("cases"));
            for (int i = 0; i < cases.size(); i++) {
                Map<String, Object> c = Values.map(cases.get(i));
                String name = id + " #" + i;
                tests.add(DynamicTest.dynamicTest("template build: " + name, () -> {
                    TemplateValues values = TemplateValues.fromMap(Values.map(c.get("values")));
                    if (Boolean.TRUE.equals(c.get("error"))) {
                        SpringEdgeException ex = assertThrows(SpringEdgeException.class,
                                () -> Templates.buildComponents(template, values));
                        assertEquals("invalid", ex.getKind().value(), name);
                    } else {
                        List<Map<String, Object>> actual = Templates.buildComponents(template, values);
                        assertDeepEquals(c.get("components"), actual, name);
                    }
                }));
            }
        }
        return tests;
    }

    @TestFactory
    List<DynamicTest> requestVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        Map<String, Object> baseConfig = Values.map(V.get("config"));
        for (Object item : Values.list(V.get("requests"))) {
            Map<String, Object> r = Values.map(item);
            String id = (String) r.get("id");
            tests.add(DynamicTest.dynamicTest("request: " + id, () -> runRequestVector(r, baseConfig)));
        }
        return tests;
    }

    @TestFactory
    List<DynamicTest> webhookSignatureVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        List<Object> cases = Values.list(V.get("webhookSignature"));
        for (int i = 0; i < cases.size(); i++) {
            Map<String, Object> c = Values.map(cases.get(i));
            String body = (String) c.get("body");
            String header = (String) c.get("header");
            String secret = (String) c.get("secret");
            boolean valid = Boolean.TRUE.equals(c.get("valid"));
            tests.add(DynamicTest.dynamicTest("webhookSignature #" + i, () -> {
                assertEquals(valid, Webhooks.verifySignature(body, header, secret));
                assertEquals(valid, Webhooks.verifySignature(body.getBytes(StandardCharsets.UTF_8), header, secret));
            }));
        }
        return tests;
    }

    @TestFactory
    List<DynamicTest> webhookParseVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Object item : Values.list(V.get("webhookParse"))) {
            Map<String, Object> c = Values.map(item);
            String id = (String) c.get("id");
            String body = (String) c.get("body");
            tests.add(DynamicTest.dynamicTest("webhookParse: " + id, () -> {
                if (Boolean.TRUE.equals(c.get("error"))) {
                    SpringEdgeException ex = assertThrows(SpringEdgeException.class, () -> Webhooks.parse(body));
                    assertEquals("invalid", ex.getKind().value(), id);
                    SpringEdgeException exBytes = assertThrows(SpringEdgeException.class,
                            () -> Webhooks.parse(body.getBytes(StandardCharsets.UTF_8)));
                    assertEquals("invalid", exBytes.getKind().value(), id + " (bytes)");
                } else {
                    List<Map<String, Object>> fromString = toEventMaps(Webhooks.parse(body));
                    assertDeepEquals(c.get("events"), fromString, id);
                    List<Map<String, Object>> fromBytes = toEventMaps(
                            Webhooks.parse(body.getBytes(StandardCharsets.UTF_8)));
                    assertDeepEquals(c.get("events"), fromBytes, id + " (bytes)");
                    Object parsed = Json.parse(body);
                    if (Values.isMap(parsed)) {
                        List<Map<String, Object>> fromMap = toEventMaps(Webhooks.parse(Values.map(parsed)));
                        assertDeepEquals(c.get("events"), fromMap, id + " (map)");
                    }
                }
            }));
        }
        return tests;
    }

    @Test
    void handleWebhook() {
        Map<String, Object> c = Values.map(Values.list(V.get("webhookSignature")).get(0));
        String body = (String) c.get("body");
        String header = (String) c.get("header");
        String secret = (String) c.get("secret");

        assertEquals(1, Webhooks.handle(body, header, secret).size());
        assertEquals(1, Webhooks.handle(body.getBytes(StandardCharsets.UTF_8), header, secret).size());

        StringBuilder zeros = new StringBuilder("sha256=");
        for (int i = 0; i < 64; i++) zeros.append('0');
        SpringEdgeException ex = assertThrows(SpringEdgeException.class,
                () -> Webhooks.handle(body, zeros.toString(), secret));
        assertEquals("invalid", ex.getKind().value());
        SpringEdgeException exBytes = assertThrows(SpringEdgeException.class,
                () -> Webhooks.handle(body.getBytes(StandardCharsets.UTF_8), zeros.toString(), secret));
        assertEquals("invalid", exBytes.getKind().value());
    }

    @TestFactory
    List<DynamicTest> statusOrderVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        List<Object> cases = Values.list(V.get("statusOrder"));
        for (int i = 0; i < cases.size(); i++) {
            Map<String, Object> c = Values.map(cases.get(i));
            String current = (String) c.get("current");
            String incoming = (String) c.get("incoming");
            boolean apply = Boolean.TRUE.equals(c.get("apply"));
            tests.add(DynamicTest.dynamicTest("statusOrder #" + i + ": " + current + " -> " + incoming,
                    () -> assertEquals(apply, Webhooks.shouldApplyStatus(current, incoming))));
        }
        tests.add(DynamicTest.dynamicTest("statusOrder: sent -> constructor",
                () -> assertFalse(Webhooks.shouldApplyStatus("sent", "constructor"))));
        return tests;
    }

    @TestFactory
    List<DynamicTest> eventKeyVectors() {
        List<DynamicTest> tests = new ArrayList<>();
        List<Object> cases = Values.list(V.get("eventKey"));
        for (int i = 0; i < cases.size(); i++) {
            Map<String, Object> c = Values.map(cases.get(i));
            tests.add(DynamicTest.dynamicTest("eventKey #" + i, () -> {
                WebhookEvent event = WebhookEvent.fromMap(Values.map(c.get("event")));
                assertEquals(c.get("key"), Webhooks.eventKey(event));
            }));
        }
        return tests;
    }

    @Test
    void constructorRejectsMissingKeyAndBadBaseUrl() {
        SpringEdgeException emptyKey = assertThrows(SpringEdgeException.class,
                () -> WhatsAppConfig.builder("").build());
        assertEquals("invalid", emptyKey.getKind().value());

        SpringEdgeException nullKey = assertThrows(SpringEdgeException.class,
                () -> WhatsAppConfig.builder(null).build());
        assertEquals("invalid", nullKey.getKind().value());

        SpringEdgeException badUrl = assertThrows(SpringEdgeException.class,
                () -> WhatsAppConfig.builder("k").baseUrl("ftp://x").build());
        assertEquals("invalid", badUrl.getKind().value());

        SpringEdgeException nullConfig = assertThrows(SpringEdgeException.class,
                () -> new WhatsAppClient(null));
        assertEquals("invalid", nullConfig.getKind().value());

        WhatsAppClient client = new WhatsAppClient(WhatsAppConfig.builder("k").build());
        assertNull(client.getPhoneNumberId());
        assertNull(client.getWabaId());
    }

    @Test
    void uploadOver10MbRefusedBeforeSending() {
        AtomicInteger calls = new AtomicInteger();
        Transport transport = req -> {
            calls.incrementAndGet();
            return new HttpResponse(200, new LinkedHashMap<>(), new byte[0]);
        };
        WhatsAppClient client = new WhatsAppClient(WhatsAppConfig.builder("k")
                .phoneNumberId("P")
                .transport(transport)
                .build());
        byte[] oversized = new byte[10 * 1024 * 1024 + 1];
        SpringEdgeException ex = assertThrows(SpringEdgeException.class,
                () -> client.uploadMedia(oversized, "a.pdf", "application/pdf"));
        assertEquals("invalid", ex.getKind().value());
        assertEquals(0, calls.get());
    }

    @Test
    void apiKeyNeverAppearsInErrorMessages() {
        WhatsAppClient client = new WhatsAppClient(WhatsAppConfig.builder("SECRET-KEY-123")
                .phoneNumberId("P")
                .transport(req -> {
                    throw new IOException("boom");
                })
                .build());
        SpringEdgeException ex = assertThrows(SpringEdgeException.class,
                () -> client.sendText("9876543210", "hi"));
        assertEquals("unknown", ex.getKind().value());
        assertFalse(ex.getMessage().contains("SECRET-KEY-123"));
        assertTrue(ex.getDetails() == null || !ex.getDetails().contains("SECRET-KEY-123"));

        WhatsAppClient leakingTransport = new WhatsAppClient(WhatsAppConfig.builder("SECRET-KEY-123")
                .phoneNumberId("P")
                .transport(req -> {
                    throw new IOException("rejected key SECRET-KEY-123");
                })
                .build());
        SpringEdgeException ex2 = assertThrows(SpringEdgeException.class,
                () -> leakingTransport.sendText("9876543210", "hi"));
        assertEquals("unknown", ex2.getKind().value());
        assertFalse(ex2.getMessage().contains("SECRET-KEY-123"));
        assertTrue(ex2.getDetails() == null || !ex2.getDetails().contains("SECRET-KEY-123"));
    }

    // ------------------------------------------------------------------ request vector runner

    private static void runRequestVector(Map<String, Object> r, Map<String, Object> baseConfig) throws Exception {
        Map<String, Object> cfg = new LinkedHashMap<>(baseConfig);
        if (Values.isMap(r.get("config"))) {
            for (Map.Entry<String, Object> e : Values.map(r.get("config")).entrySet()) {
                if (e.getValue() == null) {
                    cfg.remove(e.getKey());
                } else {
                    cfg.put(e.getKey(), e.getValue());
                }
            }
        }

        List<HttpRequest> sent = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        Deque<QueuedResponse> queue = new ArrayDeque<>();
        for (Object respObj : Values.list(r.get("responses"))) {
            queue.add(toQueuedResponse(Values.map(respObj)));
        }

        Transport transport = req -> {
            sent.add(req);
            QueuedResponse next = queue.pollFirst();
            if (next == null) {
                throw new AssertionError("unexpected extra request");
            }
            if (next.throwMessage != null) {
                throw new IOException(next.throwMessage);
            }
            return next.response;
        };
        Sleeper sleeper = ms -> sleeps.add(Long.valueOf(ms));

        WhatsAppConfig.Builder cb = WhatsAppConfig.builder((String) cfg.get("apiKey"))
                .phoneNumberId((String) cfg.get("phoneNumberId"))
                .wabaId((String) cfg.get("wabaId"))
                .baseUrl((String) cfg.get("baseUrl"))
                .transport(transport)
                .sleeper(sleeper);
        if (cfg.get("maxRetries") instanceof Number) {
            cb.maxRetries(((Number) cfg.get("maxRetries")).intValue());
        }
        if (cfg.get("timeoutMs") instanceof Number) {
            cb.timeoutMs(((Number) cfg.get("timeoutMs")).intValue());
        }
        if (cfg.get("userAgent") instanceof String) {
            cb.userAgent((String) cfg.get("userAgent"));
        }

        WhatsAppClient client = new WhatsAppClient(cb.build());

        Object result = null;
        SpringEdgeException error = null;
        try {
            List<Object> rawArgs = r.get("args") != null ? Values.list(r.get("args")) : Collections.emptyList();
            result = invokeCall(client, (String) r.get("call"), rawArgs);
        } catch (SpringEdgeException e) {
            error = e;
        }

        if (Values.isMap(r.get("error"))) {
            assertNotNull(error, "expected an error");
            Map<String, Object> expectedErr = Values.map(r.get("error"));
            for (Map.Entry<String, Object> e : expectedErr.entrySet()) {
                String k = e.getKey();
                Object v = e.getValue();
                switch (k) {
                    case "kind":
                        assertEquals(v, error.getKind().value(), "error.kind");
                        break;
                    case "code":
                        assertDeepEquals(v, error.getCode(), "error.code");
                        break;
                    case "httpStatus":
                        assertDeepEquals(v, error.getHttpStatus(), "error.httpStatus");
                        break;
                    case "details":
                        assertEquals(v, error.getDetails(), "error.details");
                        break;
                    case "retryAfter":
                        assertDeepEquals(v, error.getRetryAfter(), "error.retryAfter");
                        break;
                    case "canFallBackToSms":
                        assertEquals(v, Boolean.valueOf(error.canFallBackToSms()), "error.canFallBackToSms");
                        break;
                    case "message":
                        assertEquals(v, error.getMessage(), "error.message");
                        break;
                    default:
                        fail("Unknown expected error key: " + k);
                }
            }
        } else {
            if (error != null) {
                throw error;
            }
            if (r.containsKey("resultBase64")) {
                assertTrue(result instanceof byte[], "expected byte[] result");
                assertEquals(r.get("resultBase64"), Base64.getEncoder().encodeToString((byte[]) result));
            } else {
                assertDeepEquals(r.get("result"), toComparableValue(result), "result");
            }
        }

        List<Object> expectedReqs = Values.list(r.get("expect"));
        assertEquals(expectedReqs.size(), sent.size(), "number of requests");
        for (int i = 0; i < expectedReqs.size(); i++) {
            HttpRequest req = sent.get(i);
            Map<String, Object> ex = Values.map(expectedReqs.get(i));
            assertEquals(ex.get("method"), req.getMethod());
            assertEquals(ex.get("url"), req.getUrl());

            if (Values.isMap(ex.get("headers"))) {
                for (Map.Entry<String, Object> h : Values.map(ex.get("headers")).entrySet()) {
                    assertEquals(h.getValue(), req.getHeaders().get(h.getKey()), "header " + h.getKey());
                }
            }
            if (Values.isList(ex.get("headersAbsent"))) {
                for (Object hObj : Values.list(ex.get("headersAbsent"))) {
                    String hName = (String) hObj;
                    assertNull(req.getHeaders().get(hName), "header " + hName + " absent");
                }
            }
            if (ex.containsKey("json")) {
                assertNotNull(req.getBody(), "expected JSON request body");
                Object actualJson = Json.parse(new String(req.getBody(), StandardCharsets.UTF_8));
                assertDeepEquals(ex.get("json"), actualJson, "request[" + i + "].json");
            }
            if ("GET".equals(ex.get("method"))) {
                assertNull(req.getBody(), "GET has null body");
            }
            if (Values.isMap(ex.get("multipart"))) {
                String contentType = req.getHeaders().get("content-type");
                assertNotNull(contentType, "content-type present");
                assertTrue(contentType.startsWith((String) ex.get("contentTypePrefix")));
                Map<String, MultipartPart> parts = parseMultipart(contentType, req.getBody());
                Map<String, Object> mp = Values.map(ex.get("multipart"));
                for (Map.Entry<String, Object> f : Values.map(mp.get("fields")).entrySet()) {
                    MultipartPart p = parts.get(f.getKey());
                    assertNotNull(p, "missing multipart field " + f.getKey());
                    assertEquals(f.getValue(), new String(p.content, StandardCharsets.UTF_8));
                }
                Map<String, Object> file = Values.map(mp.get("file"));
                MultipartPart fp = parts.get((String) file.get("name"));
                assertNotNull(fp, "missing multipart file part");
                assertEquals(file.get("filename"), fp.filename);
                assertEquals(file.get("contentType"), fp.contentType);
                assertEquals(file.get("base64"), Base64.getEncoder().encodeToString(fp.content));
            }
        }

        List<Object> expectedSleeps = r.get("sleeps") != null
                ? Values.list(r.get("sleeps")) : Collections.emptyList();
        assertDeepEquals(expectedSleeps, sleeps, "sleeps");
    }

    private static Object invokeCall(WhatsAppClient client, String call, List<Object> args) {
        switch (call) {
            case "send":
                return args.size() > 1
                        ? client.send(Values.map(args.get(0)), toSendOptions(args.get(1)))
                        : client.send(Values.map(args.get(0)));
            case "sendTemplate":
                if (args.size() <= 3) {
                    return client.sendTemplate((String) args.get(0), (String) args.get(1), (String) args.get(2));
                }
                if (args.size() == 4) {
                    if (Values.isMap(args.get(3))) {
                        return client.sendTemplate((String) args.get(0), (String) args.get(1), (String) args.get(2),
                                toSendOptions(args.get(3)));
                    }
                    return client.sendTemplate((String) args.get(0), (String) args.get(1), (String) args.get(2),
                            toComponents(args.get(3)));
                }
                return client.sendTemplate((String) args.get(0), (String) args.get(1), (String) args.get(2),
                        toComponents(args.get(3)), toSendOptions(args.get(4)));
            case "sendTemplateWithValues":
                return args.size() > 3
                        ? client.sendTemplateWithValues((String) args.get(0), Values.map(args.get(1)),
                                TemplateValues.fromMap(Values.map(args.get(2))), toSendOptions(args.get(3)))
                        : client.sendTemplateWithValues((String) args.get(0), Values.map(args.get(1)),
                                TemplateValues.fromMap(Values.map(args.get(2))));
            case "sendText":
                return args.size() > 2
                        ? client.sendText((String) args.get(0), (String) args.get(1), toSendOptions(args.get(2)))
                        : client.sendText((String) args.get(0), (String) args.get(1));
            case "sendMedia":
                return args.size() > 3
                        ? client.sendMedia((String) args.get(0), (String) args.get(1),
                                toMedia(args.get(2)), toSendOptions(args.get(3)))
                        : client.sendMedia((String) args.get(0), (String) args.get(1), toMedia(args.get(2)));
            case "sendButtons":
                return args.size() > 3
                        ? client.sendButtons((String) args.get(0), (String) args.get(1),
                                toButtons(args.get(2)), toSendOptions(args.get(3)))
                        : client.sendButtons((String) args.get(0), (String) args.get(1), toButtons(args.get(2)));
            case "sendList":
                return args.size() > 4
                        ? client.sendList((String) args.get(0), (String) args.get(1), (String) args.get(2),
                                toSections(args.get(3)), toSendOptions(args.get(4)))
                        : client.sendList((String) args.get(0), (String) args.get(1), (String) args.get(2),
                                toSections(args.get(3)));
            case "sendLinkButton":
                return args.size() > 4
                        ? client.sendLinkButton((String) args.get(0), (String) args.get(1),
                                (String) args.get(2), (String) args.get(3), toSendOptions(args.get(4)))
                        : client.sendLinkButton((String) args.get(0), (String) args.get(1),
                                (String) args.get(2), (String) args.get(3));
            case "sendLocation":
                return args.size() > 2
                        ? client.sendLocation((String) args.get(0), toLocation(args.get(1)), toSendOptions(args.get(2)))
                        : client.sendLocation((String) args.get(0), toLocation(args.get(1)));
            case "sendContacts":
                return args.size() > 2
                        ? client.sendContacts((String) args.get(0), toComponents(args.get(1)), toSendOptions(args.get(2)))
                        : client.sendContacts((String) args.get(0), toComponents(args.get(1)));
            case "sendReaction":
                return args.size() > 3
                        ? client.sendReaction((String) args.get(0), (String) args.get(1),
                                (String) args.get(2), toSendOptions(args.get(3)))
                        : client.sendReaction((String) args.get(0), (String) args.get(1), (String) args.get(2));
            case "markRead":
                return client.markRead((String) args.get(0));
            case "uploadMedia":
                return client.uploadMedia(toBytes(args.get(0)), (String) args.get(1), (String) args.get(2));
            case "getMedia":
                return client.getMedia((String) args.get(0));
            case "downloadMedia":
                return client.downloadMedia((String) args.get(0));
            case "getStatus":
                return client.getStatus((String) args.get(0));
            case "listTemplates":
                if (args.isEmpty()) {
                    return client.listTemplates();
                }
                Map<String, Object> f = Values.map(args.get(0));
                return client.listTemplates((String) f.get("name"), (String) f.get("status"));
            case "listNumbers":
                return client.listNumbers();
            case "testConnection":
                return client.testConnection();
            default:
                throw new IllegalArgumentException("Unknown call: " + call);
        }
    }

    private static byte[] toBytes(Object arg) {
        Map<String, Object> m = Values.map(arg);
        return Base64.getDecoder().decode((String) m.get("base64"));
    }

    private static SendOptions toSendOptions(Object arg) {
        if (arg == null) return null;
        Map<String, Object> m = Values.map(arg);
        SendOptions opts = SendOptions.create();
        if (m.containsKey("idempotencyKey")) opts.idempotencyKey((String) m.get("idempotencyKey"));
        if (m.containsKey("reference")) opts.reference((String) m.get("reference"));
        if (m.containsKey("replyTo")) opts.replyTo((String) m.get("replyTo"));
        if (m.containsKey("previewUrl")) opts.previewUrl((Boolean) m.get("previewUrl"));
        if (m.containsKey("header")) opts.header((String) m.get("header"));
        if (m.containsKey("footer")) opts.footer((String) m.get("footer"));
        return opts;
    }

    private static Media toMedia(Object arg) {
        if (arg == null) return null;
        Map<String, Object> m = Values.map(arg);
        Media media = m.containsKey("link")
                ? Media.link((String) m.get("link"))
                : Media.id(Values.str(m.get("id")));
        if (m.containsKey("caption")) media.caption((String) m.get("caption"));
        if (m.containsKey("filename")) media.filename((String) m.get("filename"));
        return media;
    }

    private static List<Button> toButtons(Object arg) {
        if (arg == null) return null;
        List<Object> raw = Values.list(arg);
        List<Button> out = new ArrayList<>(raw.size());
        for (Object item : raw) {
            Map<String, Object> m = Values.map(item);
            out.add(Button.of((String) m.get("id"), (String) m.get("title")));
        }
        return out;
    }

    private static List<ListSection> toSections(Object arg) {
        if (arg == null) return null;
        List<Object> raw = Values.list(arg);
        List<ListSection> out = new ArrayList<>(raw.size());
        for (Object sObj : raw) {
            Map<String, Object> sm = Values.map(sObj);
            List<Object> rawRows = Values.list(sm.get("rows"));
            List<ListRow> rows = new ArrayList<>(rawRows.size());
            for (Object rObj : rawRows) {
                Map<String, Object> rm = Values.map(rObj);
                rows.add(rm.containsKey("description")
                        ? ListRow.of((String) rm.get("id"), (String) rm.get("title"), (String) rm.get("description"))
                        : ListRow.of((String) rm.get("id"), (String) rm.get("title")));
            }
            out.add(ListSection.of((String) sm.get("title"), rows));
        }
        return out;
    }

    private static Location toLocation(Object arg) {
        if (arg == null) return null;
        Map<String, Object> m = Values.map(arg);
        Location loc = Location.of(
                ((Number) m.get("latitude")).doubleValue(),
                ((Number) m.get("longitude")).doubleValue());
        if (m.containsKey("name")) loc.name((String) m.get("name"));
        if (m.containsKey("address")) loc.address((String) m.get("address"));
        return loc;
    }

    private static List<Map<String, Object>> toComponents(Object arg) {
        if (arg == null) return null;
        List<Object> raw = Values.list(arg);
        List<Map<String, Object>> out = new ArrayList<>(raw.size());
        for (Object item : raw) {
            out.add(Values.map(item));
        }
        return out;
    }

    private static Object toComparableValue(Object result) {
        if (result instanceof SendResult) return ((SendResult) result).toMap();
        if (result instanceof MessageStatus) return ((MessageStatus) result).toMap();
        if (result instanceof MediaInfo) return ((MediaInfo) result).toMap();
        if (result instanceof ConnectionResult) return ((ConnectionResult) result).toMap();
        return result;
    }

    private static List<Map<String, Object>> toEventMaps(List<WebhookEvent> events) {
        List<Map<String, Object>> out = new ArrayList<>(events.size());
        for (WebhookEvent e : events) {
            out.add(e.toMap());
        }
        return out;
    }

    private static QueuedResponse toQueuedResponse(Map<String, Object> r) {
        if (r.get("throw") != null) {
            return new QueuedResponse((String) r.get("throw"), null);
        }
        int status = ((Number) r.get("status")).intValue();
        Map<String, String> headers = new LinkedHashMap<>();
        if (Values.isMap(r.get("headers"))) {
            for (Map.Entry<String, Object> e : Values.map(r.get("headers")).entrySet()) {
                headers.put(e.getKey().toLowerCase(Locale.ROOT), String.valueOf(e.getValue()));
            }
        }
        byte[] body;
        if (r.containsKey("json")) {
            body = Json.stringify(r.get("json")).getBytes(StandardCharsets.UTF_8);
        } else if (r.get("base64") != null) {
            body = Base64.getDecoder().decode((String) r.get("base64"));
        } else {
            String text = r.get("text") != null ? (String) r.get("text") : "";
            body = text.getBytes(StandardCharsets.UTF_8);
        }
        return new QueuedResponse(null, new HttpResponse(status, headers, body));
    }

    private static Map<String, MultipartPart> parseMultipart(String contentType, byte[] body) {
        String boundary = contentType.split("boundary=", 2)[1];
        byte[] sep = ("--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        Map<String, MultipartPart> parts = new LinkedHashMap<>();
        int pos = indexOf(body, sep, 0);
        while (pos != -1) {
            int start = pos + sep.length;
            if (start + 2 <= body.length && body[start] == '-' && body[start + 1] == '-') {
                break;
            }
            int next = indexOf(body, sep, start);
            assertTrue(next != -1, "Missing closing boundary");
            int split = indexOf(body, CRLFCRLF, start + 2);
            assertTrue(split >= 0 && split < next - 2, "Missing header separator in multipart part");
            String head = new String(body, start + 2, split - (start + 2), StandardCharsets.UTF_8);
            byte[] content = Arrays.copyOfRange(body, split + 4, next - 2);
            Matcher nm = NAME_RE.matcher(head);
            assertTrue(nm.find(), "Missing multipart field name");
            String name = nm.group(1);
            Matcher fm = FILENAME_RE.matcher(head);
            String filename = fm.find() ? fm.group(1) : null;
            Matcher cm = CTYPE_RE.matcher(head);
            String ctype = cm.find() ? cm.group(1).trim() : null;
            parts.put(name, new MultipartPart(content, filename, ctype));
            pos = next;
        }
        return parts;
    }

    private static int indexOf(byte[] haystack, byte[] needle, int from) {
        outer:
        for (int i = from; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private static void assertDeepEquals(Object expected, Object actual, String path) {
        if (expected == null && actual == null) return;
        if (expected == null || actual == null) {
            fail(path + ": expected <" + expected + "> but was <" + actual + ">");
        }
        if (expected instanceof Number && actual instanceof Number) {
            BigDecimal e = toBigDecimal((Number) expected);
            BigDecimal a = toBigDecimal((Number) actual);
            assertEquals(0, e.compareTo(a), path + ": expected <" + expected + "> but was <" + actual + ">");
            return;
        }
        if (expected instanceof Map && actual instanceof Map) {
            Map<?, ?> em = (Map<?, ?>) expected;
            Map<?, ?> am = (Map<?, ?>) actual;
            assertEquals(em.keySet(), am.keySet(), path + " keys");
            for (Object k : em.keySet()) {
                assertDeepEquals(em.get(k), am.get(k), path + "." + k);
            }
            return;
        }
        if (expected instanceof List && actual instanceof List) {
            List<?> el = (List<?>) expected;
            List<?> al = (List<?>) actual;
            assertEquals(el.size(), al.size(), path + " size");
            for (int i = 0; i < el.size(); i++) {
                assertDeepEquals(el.get(i), al.get(i), path + "[" + i + "]");
            }
            return;
        }
        assertEquals(expected, actual, path);
    }

    private static BigDecimal toBigDecimal(Number n) {
        if (n instanceof BigDecimal) return (BigDecimal) n;
        if (n instanceof Long || n instanceof Integer || n instanceof Short || n instanceof Byte) {
            return BigDecimal.valueOf(n.longValue());
        }
        return BigDecimal.valueOf(n.doubleValue());
    }

    private static final class QueuedResponse {
        final String throwMessage;
        final HttpResponse response;

        QueuedResponse(String throwMessage, HttpResponse response) {
            this.throwMessage = throwMessage;
            this.response = response;
        }
    }

    private static final class MultipartPart {
        final byte[] content;
        final String filename;
        final String contentType;

        MultipartPart(byte[] content, String filename, String contentType) {
            this.content = content;
            this.filename = filename;
            this.contentType = contentType;
        }
    }
}
