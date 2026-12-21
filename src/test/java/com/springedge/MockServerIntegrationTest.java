package com.springedge;

import com.springedge.SpringEdgeException.ErrorKind;
import com.springedge.SpringEdgeException.SmsErrorReason;
import com.springedge.internal.Json;
import com.springedge.internal.Values;
import com.springedge.sms.DeliveryReport;
import com.springedge.sms.DeliveryReports;
import com.springedge.sms.SmsClient;
import com.springedge.sms.SmsOptions;
import com.springedge.sms.SmsSendResult;
import com.springedge.sms.SmsSender;
import com.springedge.sms.SmsStatus;
import com.springedge.sms.SmsTemplate;
import com.springedge.whatsapp.Button;
import com.springedge.whatsapp.ConnectionResult;
import com.springedge.whatsapp.Idempotency;
import com.springedge.whatsapp.MediaInfo;
import com.springedge.whatsapp.MessageEvent;
import com.springedge.whatsapp.MessageStatus;
import com.springedge.whatsapp.SendOptions;
import com.springedge.whatsapp.SendResult;
import com.springedge.whatsapp.StatusEvent;
import com.springedge.whatsapp.TemplateValues;
import com.springedge.whatsapp.WebhookEvent;
import com.springedge.whatsapp.Webhooks;
import com.springedge.whatsapp.WhatsAppClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * End-to-end over real HTTP (the default HttpURLConnection transport) against mock-server/server.mjs.
 * Runs only when SPRINGEDGE_MOCK_URL is set, e.g. http://127.0.0.1:8787 (CI starts the mock first).
 */
class MockServerIntegrationTest {
    private static String base;

    @BeforeAll
    static void needMock() {
        base = System.getenv("SPRINGEDGE_MOCK_URL");
        assumeTrue(base != null && !base.isEmpty(), "SPRINGEDGE_MOCK_URL not set: end-to-end tests skipped");
        base = base.replaceAll("/+$", "");
    }

    @BeforeEach
    void reset() throws Exception {
        control("/__mock/reset", new LinkedHashMap<String, Object>());
    }

    private static SpringEdge springEdge(String key) {
        return SpringEdge.builder(key)
                .sender("SEDEMO")
                .phoneNumberId("PNID-MOCK")
                .wabaId("WABA-MOCK")
                .smsBaseUrl(base + "/api")
                .whatsappBaseUrl(base + "/v1")
                .timeoutMs(5000)
                .build();
    }

    // ------------------------------------------------------------------ SMS

    @Test
    void smsFullFlow() {
        SmsClient sms = springEdge("test-key").sms();
        assertEquals(100.0, sms.getBalance());

        List<SmsSender> senders = sms.listSenders();
        assertEquals(2, senders.size());
        assertEquals("SEDEMO", senders.get(1).getName());
        assertEquals(Integer.valueOf(3), senders.get(1).getTemplateCount());

        List<SmsTemplate> templates = sms.listTemplates();
        assertEquals("Your OTP is {#var#}. Do not share it.", templates.get(0).getText());
        String text = templates.get(0).fill("482913");

        SmsSendResult sent = sms.send(Arrays.asList("98765 43210", "+91 91234 56789", "9876543210"), text);
        assertEquals(Arrays.asList("919876543210", "919123456789"), sent.getRecipients());
        assertEquals(2, sent.getMessageIds().size());
        assertEquals("AWAITED-DLR", sent.getStatus());

        SmsStatus st = sms.getStatus(sent.getMessageIds().get(0));
        assertEquals("DELIVRD", st.getStatus());
        assertTrue(st.isDelivered() && st.isFinal());
        assertEquals("919876543210", st.getRecipient());
        assertNotNull(st.getUpdatedAt());
        assertEquals(2, sms.getGroupStatus(sent.getGroupId()).size());
        assertEquals(98.0, sms.getBalance(), "one credit per number");

        // Hindi: Unicode is switched on automatically (the mock refuses Unicode text without unicode=1)
        String hindi = templates.get(2).fill("Asha", "1042");
        assertTrue(sms.send("9876543210", hindi).getMessageIds().size() == 1);
    }

    @Test
    void smsRefusals() {
        SmsClient sms = springEdge("test-key").sms();
        SpringEdgeException e = assertThrows(SpringEdgeException.class, () -> sms.send("9876543210", "Free text that is not a template"));
        assertEquals(ErrorKind.REFUSED, e.getKind());
        assertEquals(SmsErrorReason.MESSAGE, e.getSmsReason());
        assertEquals("Invalid Template Match", e.getDetails());
        assertTrue(e.canFallBackToSms());

        e = assertThrows(SpringEdgeException.class, () -> sms.send("9876543210", "Hello", SmsOptions.create().sender("NOPE12")));
        assertEquals(SmsErrorReason.ACCOUNT, e.getSmsReason());

        SmsClient bad = springEdge("wrong-key").sms();
        e = assertThrows(SpringEdgeException.class, bad::getBalance);
        assertEquals(ErrorKind.REFUSED, e.getKind());
        assertEquals(SmsErrorReason.ACCOUNT, e.getSmsReason());
        assertFalse(e.getMessage().contains("wrong-key"));

        e = assertThrows(SpringEdgeException.class, () -> sms.send("12345", "x"));
        assertEquals(ErrorKind.INVALID, e.getKind());
    }

    @Test
    void smsDeliveryCallbackReachesOurServer() throws Exception {
        BlockingQueue<String> queries = new ArrayBlockingQueue<>(5);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/dlr", ex -> {
            queries.offer(ex.getRequestURI().getRawQuery());
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.start();
        try {
            SmsClient sms = springEdge("test-key").sms();
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/dlr";
            SmsSendResult sent = sms.send("9876543210", "Your OTP is 1111. Do not share it.",
                    SmsOptions.create().callbackUrl(url).label("order-1042"));
            String query = queries.poll(5, TimeUnit.SECONDS);
            assertNotNull(query, "no delivery report arrived");
            DeliveryReport r = DeliveryReports.parse(parseQuery(query));
            assertEquals(sent.getMessageIds().get(0), r.getMessageId());
            assertEquals("order-1042", r.getLabel());
            assertEquals("919876543210", r.getRecipient());
            assertTrue(r.isDelivered());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void smsRetriesAfter429AndReportsServerErrorsAsUnknown() throws Exception {
        SmsClient sms = springEdge("test-key").sms();
        Map<String, Object> rl = new LinkedHashMap<>();
        rl.put("status", 429);
        Map<String, Object> h = new LinkedHashMap<>();
        h.put("Retry-After", "1");
        rl.put("headers", h);
        control("/__mock/fail-next", rl);
        long t0 = System.nanoTime();
        assertEquals(100.0, sms.getBalance());
        assertTrue(System.nanoTime() - t0 >= 900_000_000L, "waited Retry-After");

        Map<String, Object> down = new LinkedHashMap<>();
        down.put("status", 503);
        down.put("text", "<html>down</html>");
        control("/__mock/fail-next", down);
        SpringEdgeException e = assertThrows(SpringEdgeException.class, () -> sms.send("9876543210", "Your OTP is 1. Do not share it."));
        assertEquals(ErrorKind.UNKNOWN, e.getKind());
        assertFalse(e.canFallBackToSms());

        SmsClient dead = SpringEdge.builder("k").sender("SEDEMO").smsBaseUrl("http://127.0.0.1:1/api").timeoutMs(2000).build().sms();
        e = assertThrows(SpringEdgeException.class, () -> dead.send("9876543210", "x"));
        assertEquals(ErrorKind.UNKNOWN, e.getKind());
    }

    // ------------------------------------------------------------------ WhatsApp

    @Test
    void whatsAppFullFlow() throws Exception {
        WhatsAppClient wa = springEdge("test-key").whatsapp();
        ConnectionResult conn = wa.testConnection();
        assertTrue(conn.isOk() && conn.isPhoneNumberFound());
        assertEquals("Mock Business", conn.getVerifiedName());

        List<Map<String, Object>> templates = wa.listTemplates(null, "APPROVED");
        assertEquals(5, templates.size());
        Map<String, Object> orderUpdate = wa.listTemplates("order_update", null).get(0);

        String key = Idempotency.key("it", "order", 1042, "shipped");
        SendOptions opts = SendOptions.create().idempotencyKey(key).reference("order-1042");
        TemplateValues values = TemplateValues.create().body(Arrays.asList("Asha", "#1042"));
        SendResult r1 = wa.sendTemplateWithValues("98765 43210", orderUpdate, values, opts);
        SendResult r2 = wa.sendTemplateWithValues("9876543210", orderUpdate, values, opts);
        assertEquals(r1.getMessageId(), r2.getMessageId(), "idempotent resend returns the same id");
        assertEquals("accepted", r1.getMessageStatus());
        assertEquals(1L, ((Number) control("/__mock/stats", null).get("sends")).longValue(), "charged once");

        MessageStatus st = wa.getStatus(r1.getMessageId());
        assertEquals("delivered", st.getStatus());
        assertEquals("order-1042", st.getReference());
        assertEquals("919876543210", st.getRecipient());

        SpringEdgeException e = assertThrows(SpringEdgeException.class, () -> wa.sendText("9000000001", "hi"));
        assertEquals(ErrorKind.REFUSED, e.getKind());
        assertEquals(Integer.valueOf(131047), e.getCode());
        assertTrue(e.canFallBackToSms());
        assertTrue(wa.sendText("9876543210", "hello").getMessageId().startsWith("wamid."));

        byte[] pdf = "%PDF-1.4\n% integration test\n".getBytes(StandardCharsets.UTF_8);
        String mediaId = wa.uploadMedia(pdf, "Invoice 1042.pdf", "application/pdf");
        MediaInfo info = wa.getMedia(mediaId);
        assertEquals("application/pdf", info.getMimeType());
        assertEquals(Long.valueOf(pdf.length), info.getFileSize());
        Map<String, Object> invoice = wa.listTemplates("invoice_ready", null).get(0);
        assertNotNull(wa.sendTemplateWithValues("9876543210", invoice,
                TemplateValues.create().headerId(mediaId).body(Arrays.asList("Asha"))).getMessageId());
        assertArrayEquals(pdf, wa.downloadMedia(mediaId));

        Map<String, Object> otp = wa.listTemplates("otp", null).get(0);
        assertNotNull(wa.sendTemplateWithValues("9876543210", otp, TemplateValues.create().body(Arrays.asList("482913"))).getMessageId());
        Map<String, Object> named = wa.listTemplates("appointment_reminder", null).get(0);
        Map<String, Object> namedValues = new LinkedHashMap<>();
        namedValues.put("first_name", "Asha");
        namedValues.put("date", "31 Dec");
        assertNotNull(wa.sendTemplateWithValues("9876543210", named, TemplateValues.create().body(namedValues)).getMessageId());
        assertNotNull(wa.sendButtons("9876543210", "Tomorrow ok?", Arrays.asList(Button.of("y", "Yes"), Button.of("n", "No"))).getMessageId());
        assertTrue(wa.markRead("wamid.IN-1"));
    }

    @Test
    void whatsAppErrorsAndWebhooks() throws Exception {
        WhatsAppClient wa = springEdge("test-key").whatsapp();
        Map<String, Object> rl = new LinkedHashMap<>();
        rl.put("status", 429);
        Map<String, Object> h = new LinkedHashMap<>();
        h.put("Retry-After", "1");
        rl.put("headers", h);
        rl.put("body", Json.parse("{\"error\":{\"code\":4,\"message\":\"slow\"}}"));
        control("/__mock/fail-next", rl);
        long t0 = System.nanoTime();
        assertNotNull(wa.sendText("9876543210", "after rate limit", SendOptions.create().idempotencyKey("rl-it-1")).getMessageId());
        assertTrue(System.nanoTime() - t0 >= 900_000_000L);

        Map<String, Object> down = new LinkedHashMap<>();
        down.put("status", 503);
        down.put("body", Json.parse("{\"error\":{\"code\":131000,\"message\":\"No answer from WhatsApp\"}}"));
        control("/__mock/fail-next", down);
        SpringEdgeException e = assertThrows(SpringEdgeException.class, () -> wa.sendText("9876543210", "x"));
        assertEquals(ErrorKind.UNKNOWN, e.getKind());
        assertFalse(e.canFallBackToSms());

        WhatsAppClient smsOnly = springEdge("sms-only-key").whatsapp();
        e = assertThrows(SpringEdgeException.class, smsOnly::testConnection);
        assertEquals(Integer.valueOf(190), e.getCode());
        assertEquals(ErrorKind.REFUSED, e.getKind());

        for (String kind : Arrays.asList("status", "message")) {
            Map<String, Object> s = control("/__mock/webhook-sample?kind=" + kind, null);
            String body = (String) s.get("body");
            List<WebhookEvent> ev = Webhooks.handle(body, (String) s.get("signature"), (String) s.get("secret"));
            assertEquals(1, ev.size());
            if (kind.equals("status")) {
                assertTrue(ev.get(0) instanceof StatusEvent);
                assertEquals("ref-1", ((StatusEvent) ev.get(0)).getReference());
            } else {
                MessageEvent m = (MessageEvent) ev.get(0);
                assertEquals("delivery-yes", m.getButton().getId());
                assertEquals("Asha", m.getName());
            }
            assertFalse(Webhooks.verifySignature(body, (String) s.get("signature"), "wrong-secret"));
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Calls a mock control endpoint; POST with a JSON body when one is given, else GET. Returns the JSON reply. */
    private static Map<String, Object> control(String path, Map<String, Object> body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) URI.create(base + "/v1" + path).toURL().openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        if (body != null) {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            try (OutputStream out = c.getOutputStream()) {
                out.write(Json.stringify(body).getBytes(StandardCharsets.UTF_8));
            }
        }
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) != -1) buf.write(b, 0, n);
            return Values.map(Json.parse(new String(buf.toByteArray(), StandardCharsets.UTF_8)));
        }
    }

    private static Map<String, String> parseQuery(String raw) throws Exception {
        Map<String, String> out = new LinkedHashMap<>();
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            out.put(URLDecoder.decode(pair.substring(0, eq), "UTF-8"), URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
        }
        return out;
    }
}
