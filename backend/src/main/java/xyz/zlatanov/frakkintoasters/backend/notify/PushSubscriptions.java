package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.net.URI;
import java.net.URISyntaxException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The installed apps that receive each user's pushes, one row each. Only the app subscribes, not a browser's tab: the
 * server can't tell them apart, so the page decides.
 */
@Repository
public class PushSubscriptions {

    static final int PER_USER = 10;

    private static final int MAX_ENDPOINT = 2_000;

    private final JdbcClient   jdbc;
    private final List<String> hosts;

    /**
     * @param hosts the browsers' push services, {@code *.} for any host under a domain: the server sends to the address
     *              the client gives, which may lead nowhere else
     */
    public PushSubscriptions(JdbcClient jdbc, @Value("${frakkin.push.hosts:fcm.googleapis.com,"
            + "updates.push.services.mozilla.com,web.push.apple.com,*.notify.windows.com}") List<String> hosts) {
        this.jdbc = jdbc;
        this.hosts = hosts;
    }

    public static final class Refused extends RuntimeException {

        public Refused(String message) {
            super(message);
        }
    }

    /**
     * A browser has one subscription, which is its last user's. Saving it again makes it the newest: past
     * {@link #PER_USER} the user's oldest go.
     */
    public void save(UUID userId, PushSubscription app) {
        validate(app);
        jdbc.sql("""
                        INSERT INTO push_subscription (endpoint, user_id, p256dh, auth, created_at)
                        VALUES (:endpoint, :user, :p256dh, :auth, :now)
                        ON CONFLICT (endpoint) DO UPDATE
                        SET user_id = :user, p256dh = :p256dh, auth = :auth, created_at = :now""")
                .param("endpoint", app.endpoint())
                .param("user", userId)
                .param("p256dh", app.p256dh())
                .param("auth", app.auth())
                .param("now", Timestamp.from(Instant.now()))
                .update();
        jdbc.sql("""
                        DELETE FROM push_subscription WHERE endpoint IN (
                            SELECT endpoint FROM push_subscription WHERE user_id = :user
                            ORDER BY created_at DESC, endpoint OFFSET :most)""")
                .param("user", userId)
                .param("most", PER_USER)
                .update();
    }

    public void remove(UUID userId, String endpoint) {
        jdbc.sql("DELETE FROM push_subscription WHERE endpoint = :endpoint AND user_id = :user")
                .param("endpoint", endpoint)
                .param("user", userId)
                .update();
    }

    public List<PushSubscription> of(UUID userId) {
        return jdbc.sql("SELECT endpoint, p256dh, auth FROM push_subscription WHERE user_id = :user ORDER BY created_at")
                .param("user", userId)
                .query((row, ignored) -> new PushSubscription(row.getString("endpoint"), row.getString("p256dh"),
                        row.getString("auth")))
                .list();
    }

    private void validate(PushSubscription app) {
        if (app.endpoint() == null || app.endpoint().length() > MAX_ENDPOINT || !atAPushService(app.endpoint())) {
            throw new Refused("The endpoint isn't a browser's push service");
        }
        if (!usable(app)) {
            throw new Refused("The subscription's keys aren't those of an app");
        }
    }

    private static boolean usable(PushSubscription app) {
        if (app.p256dh() == null || app.auth() == null) {
            return false;
        }
        try {
            val auth = WebPush.decode(app.auth());
            WebPush.encrypt(new byte[0], WebPush.decode(app.p256dh()), auth);
            return auth.length == WebPush.AUTH;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean atAPushService(String endpoint) {
        final URI address;
        try {
            address = new URI(endpoint);
        } catch (URISyntaxException e) {
            return false;
        }
        val host = address.getHost();
        return "https".equals(address.getScheme()) && host != null && address.getRawUserInfo() == null
                && (address.getPort() == -1 || address.getPort() == 443)
                && hosts.stream().anyMatch(known -> known.startsWith("*.")
                ? host.endsWith(known.substring(1))
                : host.equals(known));
    }
}
