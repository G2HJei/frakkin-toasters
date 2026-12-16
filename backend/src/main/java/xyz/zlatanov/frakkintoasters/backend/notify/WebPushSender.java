package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * Pushes through the browser's push service (RFC 8030), which wakes the app's service worker.
 */
@Slf4j
@RequiredArgsConstructor
class WebPushSender implements PushSender {

    // how long the service keeps it for a phone that is off
    private static final Duration KEPT    = Duration.ofDays(1);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final VapidKeys  keys;
    private final String     subject;
    // it follows no redirect: only the hosts PushSubscriptions lets in are asked
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    @Override
    public String publicKey() {
        return keys.publicKey();
    }

    @Override
    public Delivery send(PushSubscription app, String payload, Urgency urgency) {
        val endpoint = URI.create(app.endpoint());
        try {
            val message = WebPush.encrypt(payload.getBytes(StandardCharsets.UTF_8), WebPush.decode(app.p256dh()),
                    WebPush.decode(app.auth()));
            val response = http.send(HttpRequest.newBuilder(endpoint)
                    .timeout(TIMEOUT)
                    .header("Authorization", keys.authorization(endpoint, subject, Instant.now()))
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("TTL", String.valueOf(KEPT.toSeconds()))
                    .header("Urgency", urgency.name().toLowerCase(Locale.ROOT))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(message))
                    .build(), BodyHandlers.ofString());
            if (response.statusCode() / 100 == 2) {
                return Delivery.SENT;
            }
            if (response.statusCode() == 404 || response.statusCode() == 410) {
                return Delivery.GONE;
            }
            // never the whole endpoint, which is the app's secret
            log.warn("{} refused a push: {} {}", endpoint.getHost(), response.statusCode(), response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            log.warn("A push to {} failed", endpoint.getHost(), e);
        }
        return Delivery.FAILED;
    }
}
