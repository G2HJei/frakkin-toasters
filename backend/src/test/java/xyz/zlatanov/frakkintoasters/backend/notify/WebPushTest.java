package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.SneakyThrows;
import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Instant;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class WebPushTest {

    // RFC 8291, Appendix A
    private static final String APP_KEY     = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH        = "BTBZMqHH6r4Tts7J_aSIgg";
    private static final String SERVER_KEY  = "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    private static final String SERVER_SEED = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    private static final String SALT        = "DGv6ra1nlYgDCS1FRnbzlw";
    private static final String MESSAGE     = "When I grow up, I want to be a watermelon";
    private static final String ENCRYPTED   = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml"
            + "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT"
            + "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    @Test
    void aMessageIsEncryptedAsTheRfcsExample() {
        val encrypted = WebPush.encrypt(MESSAGE.getBytes(StandardCharsets.UTF_8), WebPush.decode(APP_KEY),
                WebPush.decode(AUTH), WebPush.keys(WebPush.decode(SERVER_KEY), WebPush.decode(SERVER_SEED)),
                WebPush.decode(SALT));

        assertEquals(ENCRYPTED, WebPush.encode(encrypted));
    }

    // each with a key and a salt of its own
    @Test
    void theSameMessageIsNeverEncryptedAlike() {
        val message = MESSAGE.getBytes(StandardCharsets.UTF_8);

        val first = WebPush.encrypt(message, WebPush.decode(APP_KEY), WebPush.decode(AUTH));
        val second = WebPush.encrypt(message, WebPush.decode(APP_KEY), WebPush.decode(AUTH));

        assertEquals(WebPush.decode(ENCRYPTED).length, first.length);
        assertNotEquals(WebPush.encode(first), WebPush.encode(second));
    }

    @Test
    @SneakyThrows
    void aPushIsSignedForItsServiceWithTheServersKey() {
        val keys = VapidKeys.generate();
        val now = Instant.parse("2026-12-16T12:00:00Z");

        val header = keys.authorization(URI.create("https://fcm.googleapis.com/fcm/send/abc"), "mailto:adama@example.com", now);

        val parts = Pattern.compile("vapid t=([^.]+)\\.([^.]+)\\.([^,]+), k=(.+)").matcher(header);
        assertTrue(parts.matches(), header);
        assertEquals("{\"typ\":\"JWT\",\"alg\":\"ES256\"}", text(parts.group(1)));
        val claims = JournalCodec.parse(text(parts.group(2)));
        assertEquals("https://fcm.googleapis.com", claims.get("aud").stringValue());
        assertEquals("mailto:adama@example.com", claims.get("sub").stringValue());
        val expires = Instant.ofEpochSecond(claims.get("exp").longValue());
        assertTrue(expires.isAfter(now) && !expires.isAfter(now.plusSeconds(24 * 60 * 60)), expires.toString());
        assertEquals(keys.publicKey(), parts.group(4));

        val signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initVerify(keys.keys().getPublic());
        signature.update((parts.group(1) + "." + parts.group(2)).getBytes(StandardCharsets.US_ASCII));
        val signed = WebPush.decode(parts.group(3));
        assertEquals(64, signed.length);
        assertTrue(signature.verify(signed));
    }

    // what the settings hold, as ./gradlew :backend:vapidKeys prints them
    @Test
    void theServersKeysAreReadBackAndHaveToFit() {
        assertEquals(SERVER_KEY, VapidKeys.of(SERVER_KEY, SERVER_SEED).publicKey());

        assertThrows(IllegalStateException.class, () -> VapidKeys.of(APP_KEY, SERVER_SEED));
        assertThrows(IllegalStateException.class, () -> VapidKeys.of(SERVER_SEED, SERVER_KEY));
        assertThrows(IllegalStateException.class, () -> VapidKeys.of("not base64!", SERVER_SEED));
    }

    private static String text(String base64) {
        return new String(WebPush.decode(base64), StandardCharsets.UTF_8);
    }
}
