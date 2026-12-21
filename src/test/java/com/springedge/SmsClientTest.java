package com.springedge;

import com.springedge.SpringEdgeException.ErrorKind;
import com.springedge.SpringEdgeException.SmsErrorReason;
import com.springedge.http.HttpRequest;
import com.springedge.http.HttpResponse;
import com.springedge.sms.DeliveryReport;
import com.springedge.sms.DeliveryReports;
import com.springedge.sms.SmsClient;
import com.springedge.sms.SmsConfig;
import com.springedge.sms.SmsSendResult;
import com.springedge.sms.SmsStatus;
import com.springedge.sms.SmsTemplate;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmsClientTest {

    @Test
    void constructorRejectsBlankKeyAndBadBaseUrl() {
        ValidationException nullKey = assertThrows(ValidationException.class, () -> new SmsClient((String) null));
        assertEquals(ErrorKind.INVALID, nullKey.getKind());

        ValidationException blankKey = assertThrows(ValidationException.class, () -> new SmsClient("   \t\n "));
        assertEquals(ErrorKind.INVALID, blankKey.getKind());

        ValidationException badScheme = assertThrows(ValidationException.class,
                () -> SmsConfig.builder("test-key").baseUrl("ftp://web.springedge.com/api").build());
        assertEquals(ErrorKind.INVALID, badScheme.getKind());

        ValidationException emptyUrl = assertThrows(ValidationException.class,
                () -> SmsConfig.builder("test-key").baseUrl("").build());
        assertEquals(ErrorKind.INVALID, emptyUrl.getKind());

        ValidationException badTimeout = assertThrows(ValidationException.class,
                () -> SmsConfig.builder("test-key").timeoutMs(0).build());
        assertEquals(ErrorKind.INVALID, badTimeout.getKind());

        SmsConfig cleaned = SmsConfig.builder("  test-key  ")
                .sender("   ")
                .baseUrl("https://sms.example/api///")
                .maxRetries(-5)
                .build();
        assertEquals("test-key", cleaned.getApiKey());
        assertNull(cleaned.getSender());
        assertEquals("https://sms.example/api", cleaned.getBaseUrl());
        assertEquals(0, cleaned.getMaxRetries());
    }

    @Test
    void apiKeyNeverAppearsInAnyExceptionMessage() {
        String secret = "SECRET-KEY-123";

        SmsClient throwingClient = new SmsClient(SmsConfig.builder(secret)
                .sender("SEDEMO")
                .transport(req -> {
                    throw new IOException("connection reset while using " + secret);
                })
                .build());

        SpringEdgeException networkErr = assertThrows(SpringEdgeException.class,
                () -> throwingClient.send("9876543210", "Your OTP is 1234"));
        assertEquals(ErrorKind.UNKNOWN, networkErr.getKind());
        assertFalse(networkErr.canFallBackToSms());
        assertFalse(networkErr.getMessage().contains(secret));
        assertFalse(networkErr.getDetails().contains(secret));

        SmsClient invalidKeyClient = new SmsClient(SmsConfig.builder(secret)
                .sender("SEDEMO")
                .transport(req -> new HttpResponse(
                        200,
                        Collections.<String, String>emptyMap(),
                        "{\"error\":\"Invalid API Key\"}".getBytes(StandardCharsets.UTF_8)
                ))
                .build());

        SpringEdgeException refusedErr = assertThrows(SpringEdgeException.class,
                () -> invalidKeyClient.send("9876543210", "Your OTP is 1234"));
        assertEquals(ErrorKind.REFUSED, refusedErr.getKind());
        assertEquals(SmsErrorReason.ACCOUNT, refusedErr.getSmsReason());
        assertEquals("Invalid API Key", refusedErr.getMessage());
        assertFalse(refusedErr.getMessage().contains(secret));
        assertFalse(refusedErr.getDetails().contains(secret));
    }

    @Test
    void springEdgeEntryPointSharesSmsInstanceAndDefaultSender() {
        List<HttpRequest> sent = new ArrayList<>();
        SpringEdge edge = SpringEdge.builder("edge-key")
                .sender("SEDEMO")
                .transport(req -> {
                    sent.add(req);
                    return new HttpResponse(
                            200,
                            Collections.<String, String>emptyMap(),
                            "{\"groupID\":61,\"MessageIDs\":\"61-1\",\"status\":\"AWAITED-DLR\"}"
                                    .getBytes(StandardCharsets.UTF_8)
                    );
                })
                .build();

        assertEquals("1.0.0", SpringEdge.VERSION);
        SmsClient first = edge.sms();
        SmsClient second = edge.sms();
        assertSame(first, second);
        assertEquals("SEDEMO", first.getSender());

        SmsSendResult result = first.send("9876543210", "Your OTP is 482913");
        assertEquals("61", result.getGroupId());
        assertEquals(Collections.singletonList("61-1"), result.getMessageIds());
        assertEquals(1, sent.size());
        String body = new String(sent.get(0).getBody(), StandardCharsets.UTF_8);
        assertTrue(body.contains("sender=SEDEMO"));
    }

    @Test
    void servletDeliveryReportAndValueHelpersWork() {
        Map<String, String[]> servletParams = new LinkedHashMap<>();
        servletParams.put("messageid", new String[]{"61-1", "ignored"});
        servletParams.put("status", new String[]{"DELIVRD"});
        servletParams.put("recipient", new String[]{"919876543210"});
        servletParams.put("label", new String[]{"  "});

        DeliveryReport report = DeliveryReports.parse(servletParams);
        assertEquals("61-1", report.getMessageId());
        assertEquals("DELIVRD", report.getStatus());
        assertEquals("919876543210", report.getRecipient());
        assertNull(report.getLabel());
        assertTrue(report.isFinal());
        assertTrue(report.isDelivered());

        SmsStatus status = new SmsStatus("61-1", "919876543210", "AWAITED-DLR", null);
        assertFalse(status.isFinal());
        assertFalse(status.isDelivered());
        assertEquals("Sent, waiting for the delivery report", status.describe());

        SmsTemplate template = new SmsTemplate("OTP {#var#} for {#var#}", 2);
        assertEquals("OTP 482913 for Order 1042", template.fill(482913, "Order 1042"));
    }
}
