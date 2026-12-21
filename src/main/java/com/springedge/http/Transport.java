package com.springedge.http;

import java.io.IOException;

/**
 * Sends one HTTP request. The default is {@link HttpUrlConnectionTransport}; supply your own to use another HTTP
 * client, a proxy, or a stand-in for tests. Throw an exception for a network failure or timeout; return any HTTP
 * reply (including 4xx and 5xx) as a {@link HttpResponse}. Do not follow redirects.
 */
@FunctionalInterface
public interface Transport {
    HttpResponse send(HttpRequest request) throws IOException;
}
