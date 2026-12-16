package xyz.zlatanov.frakkintoasters.backend.notify;

/**
 * Sends a notification to a user's email address. Without one, this server mails none, and the settings page offers
 * none.
 */
public interface NotificationMail {

    void send(String to, String subject, String text);
}
