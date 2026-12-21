package com.springedge.http;

/** Waits between retries after HTTP 429. Replace it in tests to avoid real waiting. */
@FunctionalInterface
public interface Sleeper {
    void sleep(long millis) throws InterruptedException;

    /** The default: {@link Thread#sleep(long)}. */
    Sleeper THREAD = Thread::sleep;
}
