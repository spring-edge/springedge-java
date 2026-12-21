package com.springedge.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The default transport: {@link HttpURLConnection} from the JDK (Java 8+), no redirects, connect and read timeouts. */
public final class HttpUrlConnectionTransport implements Transport {

    @Override
    public HttpResponse send(HttpRequest request) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(request.getUrl()).toURL().openConnection();
        try {
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setConnectTimeout(request.getTimeoutMs());
            conn.setReadTimeout(request.getTimeoutMs());
            conn.setRequestMethod(request.getMethod());
            for (Map.Entry<String, String> h : request.getHeaders().entrySet()) {
                conn.setRequestProperty(h.getKey(), h.getValue());
            }
            byte[] body = request.getBody();
            if (body != null) {
                conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(body.length);
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(body);
                }
            }
            int status = conn.getResponseCode();
            Map<String, String> headers = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> h : conn.getHeaderFields().entrySet()) {
                if (h.getKey() != null && h.getValue() != null && !h.getValue().isEmpty()) {
                    headers.put(h.getKey(), h.getValue().get(h.getValue().size() - 1));
                }
            }
            InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            return new HttpResponse(status, headers, in == null ? new byte[0] : readAll(in));
        } finally {
            conn.disconnect();
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = s.read(buf)) != -1) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}
