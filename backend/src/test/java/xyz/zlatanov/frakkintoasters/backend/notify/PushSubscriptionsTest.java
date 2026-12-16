package xyz.zlatanov.frakkintoasters.backend.notify;

import jakarta.servlet.http.Cookie;
import lombok.SneakyThrows;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PushSubscriptionsTest extends BackendTest {

    // an app's, from RFC 8291
    private static final String P256DH = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH   = "BTBZMqHH6r4Tts7J_aSIgg";

    @Autowired
    MockMvc           mvc;
    @Autowired
    PushSubscriptions subscriptions;

    @Test
    void anAppSubscribesWithTheServersKeyAndIsCounted() throws Exception {
        val session = login();
        mvc.perform(get("/api/notifications/channels").cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(true))
                .andExpect(jsonPath("$.pushKey").isString());
        mvc.perform(get("/api/notifications/channels")).andExpect(status().isUnauthorized());
        expectApps(session, 0);

        val endpoint = endpoint();
        subscribe(session, endpoint).andExpect(status().isNoContent());
        // the app posts it again each time it opens
        subscribe(session, endpoint).andExpect(status().isNoContent());
        expectApps(session, 1);
        subscribe(session, endpoint()).andExpect(status().isNoContent());
        expectApps(session, 2);

        unsubscribe(session, endpoint).andExpect(status().isNoContent());
        expectApps(session, 1);
    }

    // a browser has one subscription, whoever is logged in there
    @Test
    void aSubscriptionIsItsLastUsers() throws Exception {
        val adama = login();
        val roslin = login();
        val endpoint = endpoint();
        subscribe(adama, endpoint);

        unsubscribe(roslin, endpoint).andExpect(status().isNoContent());
        expectApps(adama, 1);
        subscribe(roslin, endpoint).andExpect(status().isNoContent());

        expectApps(adama, 0);
        expectApps(roslin, 1);
    }

    @Test
    void theOldestGoesPastTenApps() {
        val user = createUser("Adama");
        val endpoints = Stream.generate(PushSubscriptionsTest::endpoint).limit(11).toList();
        endpoints.subList(0, 10).forEach(endpoint -> subscriptions.save(user, new PushSubscription(endpoint, P256DH, AUTH)));
        // the first is used again, so the second is the oldest
        subscriptions.save(user, new PushSubscription(endpoints.getFirst(), P256DH, AUTH));

        subscriptions.save(user, new PushSubscription(endpoints.getLast(), P256DH, AUTH));

        val left = subscriptions.of(user).stream().map(PushSubscription::endpoint).toList();
        assertEquals(PushSubscriptions.PER_USER, left.size());
        assertTrue(left.containsAll(List.of(endpoints.getFirst(), endpoints.getLast())));
        assertFalse(left.contains(endpoints.get(1)));
    }

    // The server posts to the address the client gives: only to a browser's push service.
    @Test
    void onlyABrowsersPushServiceIsAnEndpoint() throws Exception {
        val session = login();
        for (val endpoint : List.of("https://updates.push.services.mozilla.com/wpush/v2/" + UUID.randomUUID(),
                "https://web.push.apple.com/" + UUID.randomUUID(),
                "https://wns2-par02p.notify.windows.com/w/?token=" + UUID.randomUUID(),
                "https://fcm.googleapis.com:443/fcm/send/" + UUID.randomUUID())) {
            subscribe(session, endpoint).andExpect(status().isNoContent());
        }
        expectApps(session, 4);
        for (val endpoint : List.of("http://fcm.googleapis.com/fcm/send/a", "https://localhost/a", "https://169.254.169.254/a",
                "https://fcm.googleapis.com.example.com/a", "https://example.com/fcm.googleapis.com",
                "https://fcm.googleapis.com@example.com/a", "https://adama@fcm.googleapis.com/a",
                "https://fcm.googleapis.com:8443/a", "https://notify.windows.com.example.com/a", "fcm.googleapis.com/a",
                "https://fcm.googleapis.com/" + "a".repeat(2_000), "not an address", "")) {
            subscribe(session, endpoint).andExpect(status().isBadRequest());
        }
        expectApps(session, 4);
    }

    @Test
    void aSubscriptionNeedsItsKeys() throws Exception {
        val session = login();
        for (val body : List.of("{}", "{\"endpoint\":\"%s\"}".formatted(endpoint()),
                body(endpoint(), P256DH, "c2hvcnQ"), body(endpoint(), AUTH, AUTH), body(endpoint(), "?", AUTH),
                body(endpoint(), WebPushSenderTest.NO_POINT, AUTH),
                "{\"keys\":{\"p256dh\":\"%s\",\"auth\":\"%s\"}}".formatted(P256DH, AUTH))) {
            send(post("/api/me/push-subscriptions"), session, body).andExpect(status().isBadRequest());
        }
        expectApps(session, 0);
    }

    private static String endpoint() {
        return "https://fcm.googleapis.com/fcm/send/" + UUID.randomUUID();
    }

    private static String body(String endpoint, String p256dh, String auth) {
        return "{\"endpoint\":\"%s\",\"expirationTime\":null,\"keys\":{\"p256dh\":\"%s\",\"auth\":\"%s\"}}"
                .formatted(endpoint, p256dh, auth);
    }

    private ResultActions subscribe(Cookie session, String endpoint) {
        return send(post("/api/me/push-subscriptions"), session, body(endpoint, P256DH, AUTH));
    }

    private ResultActions unsubscribe(Cookie session, String endpoint) {
        return send(delete("/api/me/push-subscriptions"), session, "{\"endpoint\":\"" + endpoint + "\"}");
    }

    @SneakyThrows
    private ResultActions send(MockHttpServletRequestBuilder request, Cookie session, String body) {
        return mvc.perform(request.cookie(session).with(csrf()).contentType(APPLICATION_JSON).content(body));
    }

    private void expectApps(Cookie session, int apps) throws Exception {
        mvc.perform(get("/api/me/notifications").cookie(session)).andExpect(jsonPath("$.pushApps").value(apps));
    }

    private Cookie login() throws Exception {
        val name = "Dee " + UUID.randomUUID().toString().substring(0, 6);
        return mvc.perform(post("/api/dev/login").with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
    }
}
