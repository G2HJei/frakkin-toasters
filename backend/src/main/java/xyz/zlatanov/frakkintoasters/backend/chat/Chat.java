package xyz.zlatanov.frakkintoasters.backend.chat;

import lombok.val;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import xyz.zlatanov.frakkintoasters.backend.chat.ChatMessages.Stored;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameMode;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GamePoint;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One chat for everyone at the table, players and observers: no private messages, the rules forbid them. It starts in
 * the game's lobby and goes on at the table. The bots say their lines in it too, and hear the others' there
 * (agents/bots.md, "Talk").
 */
@Service
public class Chat {

    public static final int MAX_LENGTH = 500;
    public static final int HISTORY    = 3000;
    static final int        BURST      = 5;
    static final Duration   WINDOW     = Duration.ofSeconds(10);

    private final ChatMessages                messages;
    private final GameBundles                 bundles;
    private final GameSessions                sessions;
    private final Participants                participants;
    private final ApplicationEventPublisher   events;
    private final Clock                       clock;
    private final Map<String, Deque<Instant>> recent = new ConcurrentHashMap<>();

    /**
     * Its writer only by id: the room names the users in the game, the {@link ChatLog} the writers of its lines. An admin
     * line is the site's own: no user wrote it, so it has no {@code userId} and no seat. A seat line is the site's too,
     * with {@code seatChange}: its user took the seat or left it (a lobby's line names no seat), and the page words it
     * from that, without text.
     *
     * @param bot        whether a bot said it: not a seat line about one
     * @param understood whether the bots at the table took it for a line they know, whoever said it
     * @param after      how many entries of the viewer's own log came before it: none outside a running game, and once
     *                   an undo went back past it
     */
    public record ChatLine(long id, String userId, Integer playerNumber, String text, String at, boolean admin,
                           boolean bot, boolean understood, SeatChange seatChange, Integer after) {

        private ChatLine placed(Integer after) {
            return new ChatLine(id, userId, playerNumber, text, at, admin, bot, understood, seatChange, after);
        }
    }

    /**
     * How a seat changed hands, which a seat line tells: a person or a bot took it, or left it and why. An observer's
     * coming and going changes no seat.
     */
    public enum SeatChange {
        TOOK,
        LEFT,
        VOTED_OUT,
        KICKED,
        BANNED,
        // the host took a bot out of its seat
        REMOVED,
        // a live game's player ran out of time
        TIMED_OUT
    }

    /**
     * @param names the name of each user who wrote one of the messages, by id, once: a user who left the game is in no
     *              room
     */
    public record ChatLog(List<ChatLine> messages, Map<String, String> names) {

        public static final ChatLog EMPTY = new ChatLog(List.of(), Map.of());
    }

    /**
     * An application event: a line was posted, or an undo took its place in the log away. Every connection that reads the
     * chat gets it as its viewer sees it ({@link #seenBy}).
     */
    public record Posted(UUID gameBundleId, Stored stored) {

        /**
         * Whether a person said it in his seat at a running game's table, where the bots hear him.
         */
        public boolean heardOfPerson() {
            val line = stored.line();
            return stored.sequence() != null && line.playerNumber() != null && !line.bot() && line.seatChange() == null;
        }
    }

    public static final class Refused extends RuntimeException {

        public Refused(String message) {
            super(message);
        }
    }

    @Autowired
    public Chat(ChatMessages messages, GameBundles bundles, GameSessions sessions, Participants participants,
                ApplicationEventPublisher events) {
        this(messages, bundles, sessions, participants, events, Clock.systemUTC());
    }

    Chat(ChatMessages messages, GameBundles bundles, GameSessions sessions, Participants participants,
         ApplicationEventPublisher events, Clock clock) {
        this.messages = messages;
        this.bundles = bundles;
        this.sessions = sessions;
        this.participants = participants;
        this.events = events;
        this.clock = clock;
    }

    public static boolean reads(Viewer viewer) {
        return !(viewer instanceof Viewer.Sandbox) && !(viewer instanceof Viewer.SandboxObserver);
    }

    public ChatLine post(UUID gameBundleId, UUID userId, String text) {
        val bundle = bundles.find(gameBundleId).orElseThrow(() -> new Refused("No such game"));
        if (bundle.mode() == GameMode.SANDBOX) {
            throw new Refused("A sandbox has no chat");
        }
        val participant = participants.find(gameBundleId, userId)
                .orElseThrow(() -> new Refused("Only the players and observers of the game write in its chat"));
        val message = text == null ? "" : text.strip();
        if (message.isEmpty()) {
            throw new Refused("The message is empty");
        }
        if (message.length() > MAX_LENGTH) {
            throw new Refused("A message has at most " + MAX_LENGTH + " characters");
        }
        throttle(gameBundleId, userId);
        return sessions.said(gameBundleId, at -> {
            val understood = at != null && participant.playerNumber() != null
                    && sessions.understood(gameBundleId, participant.playerNumber(), message);
            val stored = messages.add(gameBundleId, userId, participant.playerNumber(), message, clock.instant(),
                    at == null ? null : at.sequence(), understood);
            events.publishEvent(new Posted(gameBundleId, stored));
            return stored.line();
        });
    }

    /**
     * Posts what a bot thought of at that point of the game: later it may be about something that has passed.
     *
     * @return whether the game still stands there
     */
    public boolean say(UUID gameBundleId, UUID botId, int playerNumber, String text, GamePoint thoughtAt) {
        return sessions.said(gameBundleId, at -> {
            if (!thoughtAt.equals(at)) {
                return false;
            }
            messages.addOfBot(gameBundleId, botId, playerNumber, text, clock.instant(), at.sequence())
                    .ifPresent(stored -> events.publishEvent(new Posted(gameBundleId, stored)));
            return true;
        });
    }

    /**
     * Posts an admin line, which the page shows under the site's name as the play page's chat has them.
     *
     * @return what its caller publishes to tell the tables
     */
    public Posted announce(UUID gameBundleId, String text) {
        return new Posted(gameBundleId, messages.addOfSite(gameBundleId, text, clock.instant()));
    }

    /**
     * Posts a seat line, in the transaction of the change it tells.
     *
     * @param playerNumber the running game's seat; none in a lobby, whose seats the start closes up
     * @return what its caller publishes to tell the tables, once the change is committed
     */
    public Posted seatChanged(UUID gameBundleId, UUID userId, Integer playerNumber, SeatChange change) {
        return new Posted(gameBundleId, messages.addSeatChange(gameBundleId, userId, playerNumber, change, clock.instant()));
    }

    /**
     * The chat of a lobby, whose lines have no place in a log.
     */
    public ChatLog history(UUID gameBundleId) {
        return history(gameBundleId, null);
    }

    public ChatLog history(UUID gameBundleId, Viewer viewer) {
        val stored = messages.last(gameBundleId, HISTORY);
        val names = new LinkedHashMap<String, String>();
        stored.stream()
                .filter(one -> one.line().userId() != null)
                .forEach(one -> names.put(one.line().userId(), one.writer()));
        return new ChatLog(seenBy(gameBundleId, stored, viewer), names);
    }

    /**
     * @param viewer none for a connection to a lobby
     */
    public ChatLine seenBy(Posted posted, Viewer viewer) {
        return seenBy(posted.gameBundleId(), List.of(posted.stored()), viewer).getFirst();
    }

    private List<ChatLine> seenBy(UUID gameBundleId, List<Stored> stored, Viewer viewer) {
        val said = stored.stream().map(Stored::sequence).filter(Objects::nonNull).toList();
        if (viewer == null || said.isEmpty()) {
            return stored.stream().map(Stored::line).toList();
        }
        val places = sessions.entriesBefore(gameBundleId, said, viewer);
        return stored.stream()
                .map(one -> one.sequence() == null ? one.line() : one.line().placed(places.get(one.sequence())))
                .toList();
    }

    private void throttle(UUID gameBundleId, UUID userId) {
        val now = clock.instant();
        val times = recent.computeIfAbsent(gameBundleId + ":" + userId, ignored -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && !times.peekFirst().isAfter(now.minus(WINDOW))) {
                times.pollFirst();
            }
            if (times.size() >= BURST) {
                throw new Refused("Slow down: at most " + BURST + " messages in " + WINDOW.toSeconds() + " seconds");
            }
            times.addLast(now);
        }
    }
}
