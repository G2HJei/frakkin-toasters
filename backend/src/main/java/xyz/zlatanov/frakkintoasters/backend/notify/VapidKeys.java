package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.SneakyThrows;
import lombok.val;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Duration;
import java.time.Instant;

/**
 * The server's key pair for the push services (VAPID, RFC 8292): an app subscribes with the public key, and a push is
 * signed with the private one, so nobody else pushes to the app. {@code ./gradlew :backend:vapidKeys} prints a new pair,
 * as the settings to set it with. Changing the pair voids every subscription.
 */
public record VapidKeys(KeyPair keys) {

    // a push service takes at most 24 hours (RFC 8292 2)
    private static final Duration VALID = Duration.ofHours(12);

    public static void main(String[] args) {
        val keys = generate();
        System.out.println("FRAKKIN_PUSH_PUBLICKEY=" + keys.publicKey());
        System.out.println("FRAKKIN_PUSH_PRIVATEKEY=" + keys.privateKey());
    }

    static VapidKeys generate() {
        return new VapidKeys(WebPush.newKeys());
    }

    static VapidKeys of(String publicKey, String privateKey) {
        final VapidKeys keys;
        try {
            keys = new VapidKeys(WebPush.keys(WebPush.decode(publicKey), WebPush.decode(privateKey)));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("The push keys aren't raw P-256 keys in base64url", e);
        }
        if (!keys.fit()) {
            throw new IllegalStateException("The private push key isn't the public one's");
        }
        return keys;
    }

    String publicKey() {
        return WebPush.encode(WebPush.raw((ECPublicKey) keys.getPublic()));
    }

    String privateKey() {
        return WebPush.encode(WebPush.unsigned(((ECPrivateKey) keys.getPrivate()).getS()));
    }

    /**
     * The {@code Authorization} header of a push.
     *
     * @param subject where the push service reaches the site: a {@code mailto:} or {@code https:} address
     */
    String authorization(URI endpoint, String subject, Instant now) {
        val header = JsonNodeFactory.instance.objectNode().put("typ", "JWT").put("alg", "ES256");
        val claims = JsonNodeFactory.instance.objectNode()
                .put("aud", endpoint.getScheme() + "://" + endpoint.getRawAuthority())
                .put("exp", now.plus(VALID).getEpochSecond())
                .put("sub", subject);
        val signed = json(header) + "." + json(claims);
        return "vapid t=" + signed + "." + WebPush.encode(sign(signed)) + ", k=" + publicKey();
    }

    private static String json(JsonNode node) {
        return WebPush.encode(JournalCodec.stringify(node).getBytes(StandardCharsets.UTF_8));
    }

    @SneakyThrows
    private byte[] sign(String text) {
        val signature = signature();
        signature.initSign(keys.getPrivate());
        signature.update(text.getBytes(StandardCharsets.US_ASCII));
        return signature.sign();
    }

    @SneakyThrows
    private boolean fit() {
        val signature = signature();
        signature.initVerify(keys.getPublic());
        signature.update("fit".getBytes(StandardCharsets.US_ASCII));
        return signature.verify(sign("fit"));
    }

    // the two numbers as they are, as a JWT takes them, not in ASN.1
    @SneakyThrows
    private static Signature signature() {
        return Signature.getInstance("SHA256withECDSAinP1363Format");
    }
}
