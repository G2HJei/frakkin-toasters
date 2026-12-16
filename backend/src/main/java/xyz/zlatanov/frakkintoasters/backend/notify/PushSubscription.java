package xyz.zlatanov.frakkintoasters.backend.notify;

/**
 * An installed app that receives its user's pushes.
 *
 * @param endpoint where its browser's push service takes them: whoever knows it and has the server's key pushes to it
 * @param p256dh   the app's public key, in base64url as the browser gives it
 * @param auth     the secret the app shares with the server, in base64url too
 */
public record PushSubscription(String endpoint, String p256dh, String auth) {
}
