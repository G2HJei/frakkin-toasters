package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication.AppUserPrincipal;

/**
 * What this server notifies by, and the apps that receive its pushes. The settings themselves are the user's, at
 * {@code MeController}.
 */
@RestController
@RequiredArgsConstructor
class NotificationController {

    private final Notifier          notifier;
    private final PushSubscriptions subscriptions;

    /**
     * @param pushKey the key an app subscribes with, null while this server sends no pushes
     */
    record Channels(boolean email, String pushKey) {
    }

    // as the browser writes its PushSubscription
    record App(String endpoint, Keys keys) {

        record Keys(String p256dh, String auth) {
        }
    }

    @GetMapping("/api/notifications/channels")
    Channels channels() {
        return new Channels(notifier.mails(), notifier.pushKey());
    }

    @PostMapping("/api/me/push-subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void subscribe(@AuthenticationPrincipal AppUserPrincipal principal, @RequestBody App app) {
        if (app.keys() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The subscription needs its keys");
        }
        try {
            subscriptions.save(principal.id(), new PushSubscription(app.endpoint(), app.keys().p256dh(), app.keys().auth()));
        } catch (PushSubscriptions.Refused e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    @DeleteMapping("/api/me/push-subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unsubscribe(@AuthenticationPrincipal AppUserPrincipal principal, @RequestBody App app) {
        subscriptions.remove(principal.id(), app.endpoint());
    }
}
