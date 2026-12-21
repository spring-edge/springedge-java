# SpringEdge SMS and WhatsApp API for Java

[![Tests](https://github.com/spring-edge/springedge-java/actions/workflows/ci.yml/badge.svg)](https://github.com/spring-edge/springedge-java/actions/workflows/ci.yml)
![Java 8+](https://img.shields.io/badge/java-8%2B-blue)
![License: MIT](https://img.shields.io/badge/license-MIT-green)

The official Java library for [SpringEdge](https://www.springedge.com) messaging:

- **SpringEdge SMS for Java**: DLT SMS to Indian numbers with your sender IDs and approved templates, delivery status, credit balance and delivery-report callbacks.
- **SpringEdge WhatsApp for Java**: WhatsApp Business templates, text, files, buttons and lists, delivery status, and signed webhooks.

One API key works for both. Java 8 or newer, no dependencies.

## Contents
- [Install](#install)
- [SpringEdge SMS for Java](#springedge-sms-for-java)
- [SpringEdge WhatsApp for Java](#springedge-whatsapp-for-java)
- [WhatsApp first, SMS if it fails](#whatsapp-first-sms-if-it-fails)
- [Errors](#errors)
- [Settings](#settings)
- [Testing your code](#testing-your-code)
- [Support](#support)

## Install

Until the first release is on Maven Central, add the jar from the [latest GitHub release](https://github.com/spring-edge/springedge-java/releases/latest) to your project, or build it:

```bash
git clone https://github.com/spring-edge/springedge-java.git
cd springedge-java
mvn -B install          # installs com.springedge:springedge-java:1.0.0 into your local Maven repository
```

```xml
<dependency>
  <groupId>com.springedge</groupId>
  <artifactId>springedge-java</artifactId>
  <version>1.0.0</version>
</dependency>
```

Gradle: `implementation 'com.springedge:springedge-java:1.0.0'`

You need a SpringEdge account and an API key (SpringEdge panel → Developers → API Keys). Keep the key out of your code:

```java
SpringEdge springEdge = SpringEdge.builder(System.getenv("SPRINGEDGE_API_KEY"))
        .sender("SEDEMO")                    // your default SMS sender ID (header)
        .phoneNumberId("YOUR_PHONE_NUMBER_ID") // WhatsApp, from the SpringEdge panel
        .wabaId("YOUR_WABA_ID")                // WhatsApp Business Account ID
        .build();
```

## SpringEdge SMS for Java

```java
import com.springedge.SpringEdge;
import com.springedge.sms.*;

SmsClient sms = springEdge.sms();

// Send: the text must match one of your DLT-approved templates for that sender ID.
SmsSendResult r = sms.send("98765 43210", "Your OTP is 482913. Do not share it.");
System.out.println(r.getMessageIds());       // [61-1]

// Several numbers in one request (a list, or text separated by commas)
sms.send(Arrays.asList("9876543210", "+91 91234 56789"), "Your OTP is 482913. Do not share it.");

// Fill a template from your account instead of typing the text
SmsTemplate otp = sms.listTemplates().get(0);              // "Your OTP is {#var#}. Do not share it."
sms.send("9876543210", otp.fill("482913"));

// Another sender ID, a delivery-report callback, Unicode (Hindi etc. is detected automatically)
sms.send("9876543210", text, SmsOptions.create()
        .sender("ABCDEF")
        .callbackUrl("https://example.com/sms/delivery")
        .label("order-1042"));

// Status, balance, sender IDs
SmsStatus s = sms.getStatus("61-1");          // DELIVRD, AWAITED-DLR, UNDELIV, ...
boolean delivered = s.isDelivered();
List<SmsStatus> all = sms.getGroupStatus("61");
double credits = sms.getBalance();
List<SmsSender> senders = sms.listSenders();  // name, type (Transactional / Promotional), templateCount
```

Numbers can be written the way people type them (`98765 43210`, `+91-98765-43210`, `098765...`); they are sent as `91XXXXXXXXXX`. SMS goes to Indian mobile numbers.

**Delivery reports.** When you pass `callbackUrl` and `label`, SpringEdge calls your URL with a GET request when the report arrives:

```java
// e.g. in a Spring controller: @GetMapping("/sms/delivery") void dlr(@RequestParam Map<String, String> q)
DeliveryReport report = DeliveryReports.parse(q);  // messageId, status, recipient, label
if (report.isDelivered()) { /* mark as delivered */ }
```

**Helpers:** `SmsText.countParts(text)` (characters and SMS parts, so you know the credits a message uses), `SmsText.needsUnicode(text)`, `SmsText.fillTemplate(template, values...)` (checks each value against the DLT rules: not empty, no line break, at most 30 characters), `SmsStatuses.describe("UNDELIV")`.

## SpringEdge WhatsApp for Java

```java
import com.springedge.whatsapp.*;

WhatsAppClient wa = springEdge.whatsapp();

// Templates work any time. Pick one from your account and fill it from plain values:
Map<String, Object> template = wa.listTemplates("order_update", "APPROVED").get(0);   // "Hi {{1}}, order {{2}} has shipped."
SendResult sent = wa.sendTemplateWithValues("9876543210", template,
        TemplateValues.create().body(Arrays.asList("Asha", "#1042")),
        SendOptions.create()
                .idempotencyKey(Idempotency.key("shop", 1042, "shipped"))  // a retry is never sent or charged twice
                .reference("order-1042"));                                 // comes back in status and webhooks
System.out.println(sent.getMessageId());   // wamid....

// Within 24 hours of the customer's last message you can also send:
wa.sendText("9876543210", "Your order has shipped.");
wa.sendMedia("9876543210", "document", Media.link("https://example.com/invoice-1042.pdf").filename("Invoice 1042.pdf"));
wa.sendButtons("9876543210", "Is tomorrow good for delivery?", Arrays.asList(Button.of("yes", "Yes"), Button.of("change", "Change the date")));

// Upload a file (up to 10 MB) and use its id
String mediaId = wa.uploadMedia(pdfBytes, "Invoice 1042.pdf", "application/pdf");

// Status and a connection check that sends nothing
MessageStatus st = wa.getStatus(sent.getMessageId());   // accepted, sent, delivered, read, failed
ConnectionResult check = wa.testConnection();
```

Template values: `body` as a list (`{{1}}`, `{{2}}`) or a map for named variables (`{{first_name}}`); `headerText`, `headerLink` or `headerId` for headers; `buttons` for URL and copy-code buttons by their place (from 0). Missing or extra values are reported before sending. For authentication (OTP) templates the code is also used for the copy-code button.

**Webhooks.** Check the signature on the raw body, then read flat events:

```java
List<WebhookEvent> events = Webhooks.handle(rawBody, request.getHeader("X-Hub-Signature-256"), appSecret);
for (WebhookEvent e : events) {
    if (e instanceof StatusEvent) {
        StatusEvent s = (StatusEvent) e;   // getMessageId(), getStatus(), getReference(), getErrors()
        if (Webhooks.shouldApplyStatus(savedStatus, s.getStatus())) { /* save it */ }
    } else {
        MessageEvent m = (MessageEvent) e; // getFrom(), getText(), getButton(), getMedia(), ...
    }
}
```

Status updates can arrive twice or out of order: `Webhooks.shouldApplyStatus(current, incoming)` only moves a message forward, and `Webhooks.eventKey(event)` gives a key for spotting repeats.

## WhatsApp first, SMS if it fails

Every error says whether the message certainly did not go out, so a fallback can never send twice:

```java
try {
    wa.sendTemplateWithValues(phone, template, values, options);
} catch (SpringEdgeException e) {
    if (e.canFallBackToSms()) {
        sms.send(phone, smsText);          // WhatsApp certainly did not send it
    } else {
        // UNKNOWN: it may have been sent. Check wa.getStatus(...) later; do not send again.
    }
}
```

## Errors

Everything throws `SpringEdgeException` (unchecked). `getKind()` tells you what to do:

| Kind | Meaning | What to do |
|---|---|---|
| `INVALID` | Bad input or settings, found before sending (`ValidationException`) | Fix the input |
| `REFUSED` | SpringEdge refused it; nothing was sent or charged | Read `getDetails()`; for SMS, `getSmsReason()` is `ACCOUNT` (key, balance, sender ID: stop sending), `PROMO_HOURS` (promotional SMS only 9 AM to 9 PM) or `MESSAGE` (this message only, e.g. *Invalid Template Match*) |
| `RETRY` | Too many requests (HTTP 429), even after the automatic retries | Try later; `getRetryAfter()` has the seconds |
| `UNKNOWN` | No clear answer (timeout, server error) | It may have been sent: check the status, never resend blindly |

Only HTTP 429 is retried automatically (up to 2 times, waiting as SpringEdge asks, at most 60 seconds). The API key never appears in an error message.

## Settings

`SpringEdge.builder(apiKey)` (or `SmsConfig.builder(apiKey)` / `WhatsAppConfig.builder(apiKey)` for one client):

| Setting | Default | |
|---|---|---|
| `sender` | none | Default SMS sender ID |
| `phoneNumberId`, `wabaId` | none | Needed for WhatsApp sending / templates |
| `timeoutMs` | 30000 | Connect and read timeout per request |
| `maxRetries` | 2 | Retries after HTTP 429 only |
| `transport` | JDK `HttpURLConnection` | Plug in your own HTTP client or proxy (`com.springedge.http.Transport`) |
| `userAgent` | none | Sent as `User-Agent` |

The clients are thread-safe: create them once and share them.

## Testing your code

Pass your own `Transport` to return canned replies without calling SpringEdge. This repository also has a mock SpringEdge API (`node mock-server/server.mjs 8787`, Node 18+) that behaves like the real one for SMS (`http://127.0.0.1:8787/api`) and WhatsApp (`http://127.0.0.1:8787/v1`, key `test-key`, phone number ID `PNID-MOCK`, WABA ID `WABA-MOCK`).

Run the tests: `mvn verify` (shared test cases used by all SpringEdge SDKs; with `SPRINGEDGE_MOCK_URL=http://127.0.0.1:8787` also end-to-end tests against the mock).

## Support

- SpringEdge: [springedge.com](https://www.springedge.com), contact@springedge.com
- Bugs and requests: [GitHub issues](https://github.com/spring-edge/springedge-java/issues)
- Security: see [SECURITY.md](SECURITY.md)

MIT licensed. See [LICENSE](LICENSE).
