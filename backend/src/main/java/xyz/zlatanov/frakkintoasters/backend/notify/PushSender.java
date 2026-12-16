package xyz.zlatanov.frakkintoasters.backend.notify;

/**
 * Sends a push to an installed app. Without one, this server sends no pushes, and the settings page offers none.
 */
public interface PushSender {

    // what a phone that saves its battery is woken for (RFC 8030 5.3)
    enum Urgency {
        HIGH,
        NORMAL
    }

    enum Delivery {
        SENT,
        // the app was uninstalled, or its user took the permission back: the subscription never works again
        GONE,
        FAILED
    }

    /**
     * @return the key an app subscribes with
     */
    String publicKey();

    Delivery send(PushSubscription app, String payload, Urgency urgency);
}
