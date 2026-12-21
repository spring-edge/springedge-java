package com.springedge.internal;

import com.springedge.http.HttpRequest;
import com.springedge.http.HttpResponse;
import com.springedge.http.Sleeper;
import com.springedge.http.Transport;

import java.util.Map;

/**
 * The request loop shared by the SMS and WhatsApp clients: sends through the transport and retries after HTTP 429
 * only (the request was refused before processing, so a retry cannot double a message). Internal.
 */
public final class Http {
    /** The transport gave no reply (network failure, timeout). The request may or may not have been processed. */
    public static final class NoAnswer extends Exception {
        private static final long serialVersionUID = 1L;

        NoAnswer(String reason, Throwable cause) {
            super(reason, cause);
        }
    }

    private final Transport transport;
    private final Sleeper sleeper;
    private final int timeoutMs;
    private final int maxRetries;

    public Http(Transport transport, Sleeper sleeper, int timeoutMs, int maxRetries) {
        this.transport = transport;
        this.sleeper = sleeper;
        this.timeoutMs = timeoutMs;
        this.maxRetries = Math.max(0, maxRetries);
    }

    /**
     * Sends the request and returns the final reply, whatever its status. After a 429 with retries left it waits
     * Retry-After seconds (1 when missing, at most 60) and sends the same request again. If the thread is
     * interrupted while waiting, the interrupt flag is restored and the 429 reply is returned.
     */
    public HttpResponse execute(String method, String url, Map<String, String> headers, byte[] body) throws NoAnswer {
        HttpRequest req = new HttpRequest(method, url, headers, body, timeoutMs);
        for (int attempt = 0; ; attempt++) {
            HttpResponse res;
            try {
                res = transport.send(req);
            } catch (Exception e) {
                String msg = e.getMessage() == null || e.getMessage().isEmpty() ? e.getClass().getSimpleName() : e.getMessage();
                throw new NoAnswer(msg, e);
            }
            if (res == null) throw new NoAnswer("the transport returned no reply", null);
            if (res.getStatus() == 429 && attempt < maxRetries) {
                Integer after = retryAfterSeconds(res);
                long wait = Math.min(60, Math.max(1, after == null ? 1 : after));
                try {
                    sleeper.sleep(wait * 1000L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return res;
                }
                continue;
            }
            return res;
        }
    }

    /** The Retry-After header in seconds when it is a whole number, else null. */
    public static Integer retryAfterSeconds(HttpResponse res) {
        String v = res.header("retry-after");
        if (v == null) return null;
        String t = v.trim();
        if (t.isEmpty() || t.length() > 9) return null;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c < '0' || c > '9') return null;
        }
        return Integer.parseInt(t);
    }
}
