package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.val;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.InvalidKeyException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * The encryption of a push message for one app (RFC 8291, with the {@code aes128gcm} coding of RFC 8188), and the keys
 * on P-256 as Web Push writes them: raw, in base64url. On the JDK alone: the known library is no longer maintained.
 */
@UtilityClass
class WebPush {

    static final int AUTH = 16;

    private static final int PUBLIC_KEY  = 65;
    private static final int SALT        = 16;
    private static final int COORDINATE  = 32;
    // the one record a message is, which the push services cap at the same size
    private static final int RECORD_SIZE = 4096;
    // an uncompressed point, and the delimiter of the last record
    private static final byte UNCOMPRESSED = 4;
    private static final byte LAST_RECORD  = 2;

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Throws an {@link IllegalArgumentException} when the app's key isn't one.
     */
    static byte[] encrypt(byte[] message, byte[] appKey, byte[] auth) {
        val salt = new byte[SALT];
        RANDOM.nextBytes(salt);
        return encrypt(message, appKey, auth, newKeys(), salt);
    }

    // RFC 8291 3.4, and the header of RFC 8188 2.1
    @SneakyThrows
    static byte[] encrypt(byte[] message, byte[] appKey, byte[] auth, KeyPair server, byte[] salt) {
        val serverKey = raw((ECPublicKey) server.getPublic());
        val agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(server.getPrivate());
        try {
            agreement.doPhase(publicKey(appKey), true);
        } catch (InvalidKeyException e) {
            throw new IllegalArgumentException("Not a point of the curve", e);
        }

        val secret = hkdf(auth, agreement.generateSecret(), join(text("WebPush: info\0"), appKey, serverKey), 32);
        val key = hkdf(salt, secret, text("Content-Encoding: aes128gcm\0"), 16);
        val nonce = hkdf(salt, secret, text("Content-Encoding: nonce\0"), 12);
        val cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        val header = ByteBuffer.allocate(SALT + Integer.BYTES + 1 + PUBLIC_KEY)
                .put(salt).putInt(RECORD_SIZE).put((byte) PUBLIC_KEY).put(serverKey);
        return join(header.array(), cipher.doFinal(join(message, new byte[]{LAST_RECORD})));
    }

    // one block of HKDF (RFC 5869), as every key here is at most as long
    private static byte[] hkdf(byte[] salt, byte[] secret, byte[] info, int length) {
        return Arrays.copyOf(hmac(hmac(salt, secret), join(info, new byte[]{1})), length);
    }

    @SneakyThrows
    private static byte[] hmac(byte[] key, byte[] data) {
        val mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    @SneakyThrows
    static KeyPair newKeys() {
        val generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    @SneakyThrows
    static KeyPair keys(byte[] publicKey, byte[] privateKey) {
        return new KeyPair(publicKey(publicKey),
                KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, privateKey), curve())));
    }

    @SneakyThrows
    private static ECPublicKey publicKey(byte[] raw) {
        if (raw.length != PUBLIC_KEY || raw[0] != UNCOMPRESSED) {
            throw new IllegalArgumentException("Not a raw P-256 public key");
        }
        val point = new ECPoint(new BigInteger(1, Arrays.copyOfRange(raw, 1, 1 + COORDINATE)),
                new BigInteger(1, Arrays.copyOfRange(raw, 1 + COORDINATE, PUBLIC_KEY)));
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, curve()));
    }

    @SneakyThrows
    private static ECParameterSpec curve() {
        val parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec("secp256r1"));
        return parameters.getParameterSpec(ECParameterSpec.class);
    }

    static byte[] raw(ECPublicKey key) {
        return join(new byte[]{UNCOMPRESSED}, unsigned(key.getW().getAffineX()), unsigned(key.getW().getAffineY()));
    }

    // a number of the curve in its 32 bytes, without BigInteger's sign and with the leading zeros it drops
    static byte[] unsigned(BigInteger number) {
        val bytes = number.toByteArray();
        val fixed = new byte[COORDINATE];
        val length = Math.min(bytes.length, COORDINATE);
        System.arraycopy(bytes, bytes.length - length, fixed, COORDINATE - length, length);
        return fixed;
    }

    static byte[] decode(String base64) {
        return Base64.getUrlDecoder().decode(base64);
    }

    static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] text(String ascii) {
        return ascii.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] join(byte[]... parts) {
        val joined = ByteBuffer.allocate(Arrays.stream(parts).mapToInt(part -> part.length).sum());
        Arrays.stream(parts).forEach(joined::put);
        return joined.array();
    }
}
