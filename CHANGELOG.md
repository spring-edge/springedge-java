# Changelog

## 1.0.1 (2026-12-24)

First release on Maven Central (`io.github.spring-edge:springedge-java`), signed and published from GitHub Actions
through the Sonatype Central Portal. The group ID is now `io.github.spring-edge` (it was `com.springedge` in 1.0.0);
the Java package stays `com.springedge`, so no code changes are needed.

## 1.0.0 (2026-12-21)

First release: SMS and WhatsApp in one library, on the current SpringEdge API. DLT SMS (sender IDs, templates,
Unicode, delivery-report callbacks), status and balance; WhatsApp templates, text, files, buttons, status and
signed webhooks; one error type with a safe WhatsApp-to-SMS fallback flag. Java 8+, no dependencies.
