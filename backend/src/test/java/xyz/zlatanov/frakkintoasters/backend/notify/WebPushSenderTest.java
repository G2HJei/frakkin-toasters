package xyz.zlatanov.frakkintoasters.backend.notify;

import com.sun.net.httpserver.HttpServer;
import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSender.Delivery;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSender.Urgency;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.interfaces.ECPublicKey;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WebPushSenderTest {

    static final String NO_POINT = "B" + "A".repeat(85) + "E";

    private final VapidKeys           keys     = VapidKeys.generate();
    private final WebPushSender       sender   = new WebPushSender(keys, "mailto:adama@example.com");
    private final Map<String, String> headers  = new HashMap<>();
    private       byte[]              body;
    private       HttpServer          service;

    // a push service: /201 answers with a 201
    @BeforeEach
    void startAPushService() throws IOException {
        service = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        service.createContext("/", exchange -> {
            exchange.getRequestHeaders().forEach((name, values) -> headers.put(name.toLowerCase(), values.getFirst()));
            body = exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(Integer.parseInt(exchange.getRequestURI().getPath().substring(1)), -1);
            exchange.close();
        });
        service.start();
    }

    @AfterEach
    void stopIt() {
        service.stop(0);
    }

    @Test
    void aPushIsPostedEncryptedAndSigned() {
        assertEquals(Delivery.SENT, sender.send(app(201), "{\"title\":\"Your move\"}", Urgency.HIGH));

        assertEquals("aes128gcm", headers.get("content-encoding"));
        assertEquals("86400", headers.get("ttl"));
        assertEquals("high", headers.get("urgency"));
        assertTrue(headers.get("authorization").endsWith(", k=" + keys.publicKey()), headers.get("authorization"));
        assertFalse(new String(body).contains("Your move"));

        sender.send(app(201), "{}", Urgency.NORMAL);
        assertEquals("normal", headers.get("urgency"));
    }

    @Test
    void theServicesAnswerTellsWhetherTheAppIsGone() {
        assertEquals(Delivery.GONE, sender.send(app(404), "{}", Urgency.HIGH));
        assertEquals(Delivery.GONE, sender.send(app(410), "{}", Urgency.HIGH));
        assertEquals(Delivery.FAILED, sender.send(app(403), "{}", Urgency.HIGH));
        assertEquals(Delivery.FAILED, sender.send(app(500), "{}", Urgency.HIGH));

        // a key of the right length that is no point of the curve
        val app = app(201);
        assertEquals(Delivery.FAILED, sender.send(new PushSubscription(app.endpoint(), NO_POINT, app.auth()), "{}", Urgency.HIGH));

        service.stop(0);
        assertEquals(Delivery.FAILED, sender.send(app, "{}", Urgency.HIGH));
    }

    // off until the server has its keys and an address; the dev profile makes itself a pair
    @Test
    void theServerPushesOnceItHasItsKeys() {
        val server = new ApplicationContextRunner().withUserConfiguration(PushConfiguration.class);
        val pair = new WebPushKeys(VapidKeys.generate());

        server.run(context -> assertTrue(context.getBeansOfType(PushSender.class).isEmpty()));
        server.withPropertyValues(pair.settings()).run(context ->
                assertTrue(context.getBeansOfType(PushSender.class).isEmpty()));
        server.withPropertyValues(pair.settings()).withPropertyValues("frakkin.site-url=https://frakkin.example.com")
                .run(context -> assertEquals(pair.keys().publicKey(), context.getBean(PushSender.class).publicKey()));
        server.withPropertyValues(pair.settings()).withPropertyValues("frakkin.push.subject=mailto:adama@example.com")
                .run(context -> assertEquals(pair.keys().publicKey(), context.getBean(PushSender.class).publicKey()));
        server.withPropertyValues("spring.profiles.active=dev")
                .run(context -> assertEquals(1, context.getBeansOfType(PushSender.class).size()));
        server.withPropertyValues("frakkin.push.public-key=frak", "frakkin.push.private-key=frak",
                "frakkin.site-url=https://frakkin.example.com").run(context -> assertNotNull(context.getStartupFailure()));
    }

    private record WebPushKeys(VapidKeys keys) {

        String[] settings() {
            return new String[]{"frakkin.push.public-key=" + keys.publicKey(), "frakkin.push.private-key=" + keys.privateKey()};
        }
    }

    private PushSubscription app(int answer) {
        val app = WebPush.newKeys();
        return new PushSubscription("http://localhost:" + service.getAddress().getPort() + "/" + answer,
                WebPush.encode(WebPush.raw((ECPublicKey) app.getPublic())), WebPush.encode(new byte[WebPush.AUTH]));
    }
}
