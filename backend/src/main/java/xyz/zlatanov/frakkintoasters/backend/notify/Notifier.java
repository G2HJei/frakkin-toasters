package xyz.zlatanov.frakkintoasters.backend.notify;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.GameAdvanced;
import xyz.zlatanov.frakkintoasters.backend.game.MoveNotices;
import xyz.zlatanov.frakkintoasters.backend.lobby.Presence;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSender.Delivery;
import xyz.zlatanov.frakkintoasters.backend.notify.Recipients.Line;
import xyz.zlatanov.frakkintoasters.backend.notify.Recipients.Recipient;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tells who is away from a running game that it waits for him, or that its chat goes on, by a push to his apps and an
 * email. He is told of a move once until he takes one ({@link MoveNotices}), and of the chat once until he opens the
 * game again ({@link Presence#claimChat}).
 * <p>
 * Everything is looked at only after a delay, so a connection that closes and opens within seconds (the start, a seat
 * that changes hands, a network that blinks) tells nobody. Who locked his phone counts as there until the server gives
 * up his silent connection: {@link Presence.Left} then looks once more.
 */
@Slf4j
@Component
public class Notifier {

    private final Recipients        recipients;
    private final MoveNotices       notices;
    private final Presence          presence;
    private final PushSubscriptions apps;
    // none while this server sends no pushes, or no mails
    private final PushSender        push;
    private final NotificationMail  mail;
    private final String            siteUrl;
    private final Duration          delay;
    private final boolean           sweeping;

    // since when each game waits for its seats: the asked ones, and those who may choose their cards ahead
    private final Map<UUID, Map<Integer, Instant>> waits   = new ConcurrentHashMap<>();
    // the checks, one at a time in their order: of two lines said at once, the first tells
    private final ScheduledExecutorService         checks  = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("notifier").factory());
    // a mail server that doesn't answer holds up only its own mail
    private final ExecutorService                  sends   = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicInteger                    pending = new AtomicInteger();
    private volatile boolean                       stopping;

    public Notifier(Recipients recipients, MoveNotices notices, Presence presence, PushSubscriptions apps,
                    ObjectProvider<PushSender> push, ObjectProvider<NotificationMail> mail,
                    @Value("${frakkin.site-url:}") String siteUrl,
                    @Value("${frakkin.notifications.delay:30s}") Duration delay,
                    @Value("${frakkin.notifications.sweeping:true}") boolean sweeping) {
        this.recipients = recipients;
        this.notices = notices;
        this.presence = presence;
        this.apps = apps;
        this.push = push.getIfAvailable();
        this.mail = mail.getIfAvailable();
        this.siteUrl = siteUrl.replaceFirst("/+$", "");
        this.delay = delay;
        this.sweeping = sweeping;
    }

    public boolean mails() {
        return mail != null;
    }

    /**
     * @return the key an app subscribes to the pushes with, null while this server sends none
     */
    public String pushKey() {
        return push == null ? null : push.publicKey();
    }

    // Under the game's lock: it only notes who waits, and queues the checks.
    @EventListener
    void advanced(GameAdvanced advanced) {
        val game = advanced.gameBundleId();
        val waiting = new HashSet<>(advanced.asked());
        waiting.addAll(advanced.ahead());
        val now = Instant.now();
        val began = new HashSet<Integer>();
        waits.compute(game, (ignored, before) -> {
            val since = new HashMap<Integer, Instant>();
            for (val seat : waiting) {
                val earlier = before == null ? null : before.get(seat);
                since.put(seat, earlier == null ? now : earlier);
                if (earlier == null) {
                    began.add(seat);
                }
            }
            return since.isEmpty() ? null : Map.copyOf(since);
        });
        began.forEach(seat -> later(() -> {
            // only this wait: one that began since has a check of its own
            if (now.equals(waitsSince(game, seat))) {
                checkMove(game, seat);
            }
        }));
    }

    @EventListener
    void said(Chat.Said said) {
        later(() -> checkChat(said.gameBundleId(), said.line().id()));
    }

    // The site's own line, a warning that the game is deleted soon. A seat line tells nobody.
    @EventListener
    void posted(Chat.Posted posted) {
        if (posted.line().admin()) {
            later(() -> checkChat(posted.gameBundleId(), posted.line().id()));
        }
    }

    @EventListener
    void left(Presence.Left left) {
        later(() -> checkWhoLeft(left.gameBundleId(), left.userId()));
    }

    // The sockets close as the server stops: the next start's sweep tells who is away then.
    @EventListener(ContextClosedEvent.class)
    void stopping() {
        stopping = true;
    }

    // Whom a check claimed counts as told: what is on its way goes out first.
    @PreDestroy
    void stop() throws InterruptedException {
        checks.shutdownNow();
        sends.shutdown();
        if (!sends.awaitTermination(5, TimeUnit.SECONDS)) {
            log.warn("The server stops with notifications that didn't go out");
        }
    }

    // The first comes a period after the start, when the pages have connected again.
    @Scheduled(fixedDelayString = "${frakkin.notifications.sweep:5m}", initialDelayString = "${frakkin.notifications.sweep:5m}")
    void scheduledSweep() {
        if (sweeping) {
            later(() -> sweep(null));
        }
    }

    /**
     * Tells everyone a running game asks who is away and wasn't told: the checks a restart lost, and a notification that
     * didn't go out.
     *
     * @param only one game's, or every game's when null: a test's sweep leaves alone the games of the other contexts
     */
    public void sweep(UUID only) {
        val now = Instant.now();
        for (val asked : recipients.asked(only)) {
            val tracked = waitsSince(asked.gameBundleId(), asked.seat());
            val since = tracked == null ? asked.movedAt() : tracked;
            if (!since.plus(delay).isAfter(now)) { // a younger wait has its check still to come
                tellMove(asked, since);
            }
        }
    }

    /**
     * Whether no check is to come and nothing is on its way, for the tests.
     */
    public boolean idle() {
        return pending.get() == 0;
    }

    private void later(Runnable check) {
        if (stopping) {
            return;
        }
        pending.incrementAndGet();
        try {
            checks.schedule(() -> {
                try {
                    if (!stopping) {
                        check.run();
                    }
                } catch (RuntimeException e) {
                    log.error("A notification's check failed", e);
                } finally {
                    pending.decrementAndGet();
                }
            }, delay.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            log.debug("The server stops: no check", e);
        }
    }

    private Instant waitsSince(UUID game, int seat) {
        return waits.getOrDefault(game, Map.of()).get(seat);
    }

    private void checkMove(UUID game, int seat) {
        val since = waitsSince(game, seat);
        if (since == null) {
            return;
        }
        val seated = recipients.of(game);
        if (seated.isEmpty()) {
            waits.remove(game); // it is over, or one that tells nobody
            return;
        }
        seated.stream().filter(one -> one.seat() == seat).findFirst().ifPresent(one -> tellMove(one, since));
    }

    private void checkChat(UUID game, long line) {
        recipients.line(line).ifPresent(said -> recipients.of(game).forEach(one -> tellChat(one, said)));
    }

    private void checkWhoLeft(UUID game, UUID userId) {
        val one = recipientOf(game, userId);
        if (one.isEmpty()) {
            return;
        }
        checkMove(game, one.get().seat());
        // read again: told of his move just now, he isn't told of the chat too
        recipientOf(game, userId).ifPresent(left ->
                recipients.newestLine(game, userId).ifPresent(said -> tellChat(left, said)));
    }

    private Optional<Recipient> recipientOf(UUID game, UUID userId) {
        return recipients.of(game).stream().filter(one -> one.userId().equals(userId)).findFirst();
    }

    private boolean awaySince(Recipient one, Instant since) {
        return !presence.online(one.gameBundleId()).contains(one.userId())
                && presence.lastSeen(one.gameBundleId(), one.userId()).isBefore(since);
    }

    private void tellMove(Recipient one, Instant since) {
        if (one.toldToMove() || !awaySince(one, since)) {
            return;
        }
        val channels = channels(one);
        if (channels.none() || !notices.claim(one.gameBundleId(), one.userId())) {
            return;
        }
        send(one, channels, Notification.yourMove(one.gameBundleId(), one.gameName()),
                () -> notices.release(one.gameBundleId(), one.userId())); // the sweep tries again
    }

    private void tellChat(Recipient one, Line said) {
        if (one.userId().equals(said.writerId()) || one.toldToMove() || !awaySince(one, said.at())) {
            return;
        }
        val channels = channels(one);
        if (channels.none() || !presence.claimChat(one.gameBundleId(), one.userId())) {
            return;
        }
        send(one, channels, Notification.chat(one.gameBundleId(), one.gameName(), said.writer(), said.text()),
                () -> presence.releaseChat(one.gameBundleId(), one.userId()));
    }

    /**
     * @param email null when he isn't mailed
     */
    private record Channels(List<PushSubscription> apps, String email) {

        boolean none() {
            return apps.isEmpty() && email == null;
        }
    }

    private Channels channels(Recipient one) {
        return new Channels(push != null && one.settings().push() ? apps.of(one.userId()) : List.of(),
                mail != null && one.settings().email() ? one.email() : null);
    }

    /**
     * @param unclaim once it went out on no channel
     */
    private void send(Recipient one, Channels channels, Notification notification, Runnable unclaim) {
        pending.incrementAndGet();
        sends.execute(() -> {
            try {
                if (!goesOut(one, channels, notification)) {
                    unclaim.run();
                }
            } catch (RuntimeException e) {
                log.error("The notification of game {} failed", one.gameBundleId(), e);
                unclaim.run();
            } finally {
                pending.decrementAndGet();
            }
        });
    }

    private boolean goesOut(Recipient one, Channels channels, Notification notification) {
        var sent = false;
        for (val app : channels.apps()) {
            val delivery = push.send(app, notification.push(), notification.urgency());
            sent |= delivery == Delivery.SENT;
            if (delivery == Delivery.GONE) {
                apps.remove(one.userId(), app.endpoint());
            }
        }
        if (channels.email() != null) {
            try {
                mail.send(channels.email(), notification.subject(), notification.mail(siteUrl));
                sent = true;
            } catch (RuntimeException e) {
                log.warn("The notification of game {} couldn't be mailed", one.gameBundleId(), e);
            }
        }
        return sent;
    }
}
