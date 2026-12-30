package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import xyz.zlatanov.frakkintoasters.backend.achievement.AchievementStore;
import xyz.zlatanov.frakkintoasters.backend.achievement.AchievementStore.Unlocked;
import xyz.zlatanov.frakkintoasters.backend.bot.BotUsers;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.Posted;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.SeatChange;
import xyz.zlatanov.frakkintoasters.backend.game.Disconnect;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.EndReason;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameMode;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.game.RoomChanged;
import xyz.zlatanov.frakkintoasters.backend.history.SiteHistory;
import xyz.zlatanov.frakkintoasters.backend.history.SiteHistory.LastGame;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants.Participant;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.Ballot;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.LeaveReason;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.SeatHolder;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.user.Users;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.PracticeOptions;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The start closes the seats up to 1..n, because the engine numbers the players that way and the numbers are the
 * clockwise order.
 */
@Service
@RequiredArgsConstructor
public class Lobby {

    public static final int MIN_PLAYERS = 3;
    public static final int MAX_PLAYERS = 7;
    static final int        MAX_NAME    = 60;

    // the bots a practice game's lobby opens with, from seat 2 on
    private static final List<BotPreset> PRACTICE_BOTS = List.of(BotPreset.STEADY, BotPreset.BOLD, BotPreset.WARY);

    // what a player of a live game may have for the whole of it
    static final Set<Integer> MINUTES_PER_PLAYER = Set.of(30, 60, 120, 180);

    private final GameBundles               bundles;
    private final BotUsers                  botUsers;
    private final Participants              participants;
    private final Seats                     seats;
    private final GameLimit                 limit;
    private final Presence                  presence;
    private final OnlineUsers               onlineUsers;
    private final GameSessions              sessions;
    private final SiteHistory               history;
    private final AchievementStore          achievements;
    private final Chat                      chat;
    private final TransactionTemplate       transaction;
    private final JdbcClient                jdbc;
    private final ApplicationEventPublisher events;

    public enum Role {
        PLAYER,
        OBSERVER
    }

    /**
     * @param startedAt   the table's game clock runs from it, to {@code endedAt} once the game ended
     * @param objective   the host's choice in the lobby, which the game starts with
     * @param options     the host's choices in the lobby too, whose problem says why a game of the players who sit there
     *                    (at least {@link #MIN_PLAYERS}) can't start with them, none when it can or did
     * @param startingCylon the seat of a practice game's lobby whose player starts as a Cylon, none once the game started
     * @param closedSeats the lobby's seats the host closed, its highest free ones; none once the game started
     * @param pace        the host's choice in the lobby too, with the minutes each player of a live game has
     * @param outOfTime   the vacant seats of a live game with no time left, which only a bot takes: never one somebody
     *                    holds, which would tell whom a secret pause asks
     * @param achievements what the finished game earned who held its seats to the end
     * @param ranks        in the lobby, the rank of each person there by his id, without those who have none yet
     */
    public record Room(UUID id, String name, GameStatus status, GameMode mode, UUID hostUserId, ObjectiveCard objective,
                       GameOptions options, String optionsProblem, Integer startingCylon, int closedSeats, Pace pace, int minutesPerPlayer, boolean practice,
                       List<Participant> players, List<Participant> observers, Team winnerTeam,
                       boolean openable, String unavailableReason, Long seed, EndReason endReason,
                       Instant startedAt, Instant endedAt,
                       Integer playerCount, List<Integer> vacantSeats, List<Integer> outOfTime, List<Vote> votes,
                       List<SeatHolder> seatHistory,
                       List<Unlocked> achievements, Map<UUID, Integer> ranks,
                       UUID rematchId, List<UUID> online) {
    }

    public record Vote(VoteKind kind, int playerNumber, List<UUID> voters, int needed) {
    }

    private record Start(int playerCount, ObjectiveCard objective, GameOptions options) {
    }

    /**
     * @param seats       a lobby's open seats, the closed ones left out; a running game's, vacant ones too
     * @param vacantSeats the seats nobody holds, of a lobby or a running standard game, never a closed one
     * @param newChat     its chat has a line of someone else's, or of the site's, since the user, who holds a seat, last
     *                    had the game open; never while he has
     * @param character   the one the user's seat plays, none before it picked one, nor without a seat
     * @param eliminated  whether the Trial eliminated the user, whose last character it then is
     * @param waitingFor  whom a running standard game waits for, as its table tells everyone: none while it asks in
     *                    secret, or several at once
     * @param waitingForCount how many players it waits for in the open: 0 while it asks in secret
     */
    public record GameSummary(UUID id, String name, GameStatus status, GameMode mode, int turn, UUID hostUserId,
                              String hostName, int players, int seats, boolean participant, Integer myPlayerNumber,
                              boolean waitingForMe, Instant updatedAt, boolean openable, int vacantSeats,
                              Instant createdAt, boolean practice, Pace pace, boolean newChat,
                              ObjectiveCard objective, Character character, boolean eliminated, WaitingFor waitingFor,
                              int waitingForCount) {
    }

    /**
     * @param userId    the seat's holder, with his name: none for a vacant seat
     * @param character none before the seat picked one
     */
    public record WaitingFor(int playerNumber, UUID userId, String name, Character character) {
    }

    /**
     * Only the games still to play: the open lobbies, the newest first, the running games, the live ones before the
     * others and each by their last move, and everyone's sandboxes by their last change, each the user's own too; and
     * the user's own, the games he holds a seat of and his sandboxes, by their last change. A game he only observes
     * isn't his own: having it open makes him its observer. Of the finished ones, only the site's last game played to
     * its end, the same for everyone: a user's own are in his history.
     *
     * @param online who is on the site, the same for everyone ({@link OnlineUsers})
     */
    public record Games(List<GameSummary> open, List<GameSummary> mine, List<GameSummary> running,
                        List<GameSummary> sandboxes, LastGame lastGame, List<Users.Listed> online) {
    }

    // What a change of the seats leaves to do once its transaction is committed: the connections of the user it moved
    // close (everyone's, after a cancel), an abandon deletes the game under its lock, which mustn't wait for the row this
    // transaction locks, a seat of the running game that changed hands takes its new holder's toggles and clock, a live
    // game gets the time it was given, and the seat lines it wrote in the chat reach the tables.
    private record Change(Map<UUID, Disconnect> disconnect, Disconnect everyone, boolean abandon, boolean seats,
                          ExtraTime extraTime, List<Posted> told) {

        static Change none() {
            return new Change(Map.of(), null, false, false, null, List.of());
        }

        static Change disconnect(UUID userId, Disconnect why) {
            return new Change(Map.of(userId, why), null, false, why == Disconnect.SEAT_CHANGED, null, List.of());
        }

        static Change abandon(boolean abandon) {
            return new Change(Map.of(), null, abandon, false, null, List.of());
        }

        static Change everyone(Disconnect why) {
            return new Change(Map.of(), why, false, false, null, List.of());
        }

        static Change seatChanged() {
            return none().seatChangedIf(true);
        }

        Change seatChangedIf(boolean changed) {
            return new Change(disconnect, everyone, abandon, seats || changed, extraTime, told);
        }

        // the bots don't play on alone: a change that leaves no person in a seat abandons the game
        Change abandonedIf(boolean nobodyLeft) {
            return new Change(disconnect, everyone, abandon || nobodyLeft, seats, extraTime, told);
        }

        Change adding(ExtraTime time) {
            return new Change(disconnect, everyone, abandon, seats, time, told);
        }

        Change telling(Posted line) {
            val all = new ArrayList<>(told);
            all.add(line);
            return new Change(disconnect, everyone, abandon, seats, extraTime, List.copyOf(all));
        }
    }

    /**
     * @param playerNumber the host's seat, none without one or for a vote
     */
    private record ExtraTime(Integer playerNumber, boolean voted) {
    }

    public Room host(UUID userId, String name) {
        return room(host(userId, name, false));
    }

    private UUID host(UUID userId, String name, boolean practice) {
        val gameName = name == null || name.isBlank() ? "A new game" : name.strip();
        if (gameName.length() > MAX_NAME) {
            throw refused(HttpStatus.BAD_REQUEST, "A name has at most " + MAX_NAME + " characters");
        }
        return transaction.execute(ignored -> {
            limit.requireRoom(userId);
            val created = bundles.create(gameName, userId, practice);
            if (practice) {
                bundles.options(created, PracticeOptions.of(ObjectiveCard.KOBOL));
            }
            participants.add(created, userId, 1);
            return created;
        });
    }

    /**
     * A practice game: the user hosts a lobby of the name he gives it, as hosting takes it, with the
     * {@link #PRACTICE_BOTS} in the next seats and the options recommended for Kobol ({@link PracticeOptions}). He adds
     * or removes bots and picks the objective there, and starts it. A game like any other: it counts toward his games,
     * and the table's tools work on it. Only the play page's all games tell it apart, which hide it unless asked.
     */
    public Room practice(UUID userId, String name) {
        val id = host(userId, name, true);
        for (int i = 0; i < PRACTICE_BOTS.size(); i++) {
            addBot(id, userId, PRACTICE_BOTS.get(i), i + 2);
        }
        return room(id);
    }

    public Room room(UUID gameBundleId) {
        val bundle = bundles.find(gameBundleId).orElseThrow(() -> refused(HttpStatus.NOT_FOUND, "No such game"));
        val everyone = participants.of(gameBundleId);
        val players = everyone.stream().filter(Participant::isPlayer).toList();
        val unavailable = bundle.openable()
                ? null
                : "Saved by another version of the game (format " + bundle.formatVersion() + ")";
        val here = presence.online(gameBundleId);
        val vacant = vacantSeats(bundle, players);
        return new Room(bundle.id(), bundle.name(), bundle.status(), bundle.mode(), bundle.hostUserId(),
                bundle.objective(), bundle.options(), bundle.status() == GameStatus.LOBBY
                ? bundle.options().problem(Math.max(players.size(), MIN_PLAYERS)).orElse(null)
                : null,
                bundle.status() == GameStatus.LOBBY ? participants.startingCylon(gameBundleId).orElse(null) : null,
                bundle.status() == GameStatus.LOBBY ? bundle.closedSeats() : 0,
                bundle.pace(), bundle.minutesPerPlayer(), bundle.practice(), players, everyone.stream().filter(participant -> !participant.isPlayer()).toList(),
                bundle.winnerTeam(), unavailable == null, unavailable, bundle.seed(), bundle.endReason(),
                bundle.startedAt(), bundle.endedAt(), bundle.playerCount(), vacant,
                vacant.stream().filter(bundle::outOfTime).toList(),
                bundle.status() == GameStatus.RUNNING ? votes(gameBundleId, players) : List.of(),
                seats.history(gameBundleId),
                bundle.status() == GameStatus.FINISHED ? achievements.ofGame(gameBundleId) : List.of(),
                bundle.status() == GameStatus.LOBBY ? achievements.ranks(gameBundleId) : Map.of(), bundle.rematchId(),
                everyone.stream().map(Participant::userId).filter(here::contains).toList());
    }

    /**
     * In a lobby the connection gets only the room, as the seats change. An observer who joins a running game connects
     * again, to get the game. A finished game keeps who was in it: anyone watches it without joining.
     */
    public Room join(UUID gameBundleId, UUID userId, Role role) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            if (bundle.mode() == GameMode.SANDBOX) {
                throw refused(HttpStatus.FORBIDDEN, "Nobody else can join a sandbox");
            }
            if (bundle.endReason() == EndReason.CANCELLED) {
                throw refused(HttpStatus.CONFLICT, "The host canceled this game");
            }
            requireNotOver(bundle);
            if (seats.banned(gameBundleId, userId)) {
                throw refused(HttpStatus.FORBIDDEN, "The host banned you from this game");
            }
            val everyone = participants.of(gameBundleId);
            val me = find(everyone, userId);
            if (me.isPresent() && me.get().isPlayer() == (role == Role.PLAYER)) {
                throw refused(HttpStatus.CONFLICT, "You are in this game already");
            }
            if (me.isPresent() && bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "You can't switch once the game has started");
            }
            if (role == Role.OBSERVER) {
                // only a lobby's player switches: he gets up to watch
                if (me.isPresent()) {
                    participants.seat(gameBundleId, userId, null);
                    return Change.none().telling(tell(bundle, userId, me.get().playerNumber(), SeatChange.LEFT));
                }
                participants.add(gameBundleId, userId, null);
                return bundle.status() == GameStatus.LOBBY ? Change.none() : Change.disconnect(userId, Disconnect.SEAT_CHANGED);
            }
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "Only observers can join once the game has started");
            }
            val seat = openSeats(bundle, everyone.stream().filter(Participant::isPlayer).toList()).stream().findFirst()
                    .orElseThrow(() -> refused(HttpStatus.CONFLICT, "The game is full"));
            limit.requireRoom(userId);
            if (me.isPresent()) {
                participants.seat(gameBundleId, userId, seat);
            } else {
                participants.add(gameBundleId, userId, seat);
            }
            return Change.none().telling(tell(bundle, userId, seat, SeatChange.TOOK));
        });
    }

    public Room leave(UUID gameBundleId, UUID userId) {
        return leave(gameBundleId, userId, false, null);
    }

    /**
     * @param toBot a bot of the preset takes the seat he leaves at once, asking nobody: to play it again he needs the
     *              host to remove the bot
     */
    public Room leave(UUID gameBundleId, UUID userId, boolean toBot, BotPreset preset) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            val me = find(participants.of(gameBundleId), userId)
                    .orElseThrow(() -> refused(HttpStatus.CONFLICT, "You aren't in this game"));
            requireNotOver(bundle);
            val host = bundle.hostUserId().equals(userId);
            if (toBot && (bundle.status() != GameStatus.RUNNING || !me.isPlayer())) {
                throw refused(HttpStatus.CONFLICT, "Only a seat of a running game goes to a bot");
            }
            if (bundle.status() == GameStatus.LOBBY) {
                if (host) {
                    throw refused(HttpStatus.CONFLICT, "The host can't leave his game");
                }
                // a player leaves his seat and observes, as in a running game; an observer leaves the game
                if (me.isPlayer()) {
                    participants.seat(gameBundleId, userId, null);
                    return Change.none().telling(tell(bundle, userId, me.playerNumber(), SeatChange.LEFT));
                }
                participants.remove(gameBundleId, userId);
                return Change.none();
            }
            if (me.isPlayer()) {
                val seat = me.playerNumber();
                vacate(gameBundleId, me, LeaveReason.LEFT);
                val left = Change.disconnect(userId, Disconnect.SEAT_CHANGED).telling(tell(bundle, userId, seat, SeatChange.LEFT));
                return personLeft(gameBundleId, toBot
                        ? left.telling(tell(bundle, seatBot(gameBundleId, seat, preset, true), seat, SeatChange.TOOK))
                        : left);
            }
            if (host) {
                throw refused(HttpStatus.CONFLICT, "The host can't leave his game");
            }
            participants.remove(gameBundleId, userId);
            return Change.disconnect(userId, Disconnect.LEFT);
        });
    }

    public Room kick(UUID gameBundleId, UUID hostId, UUID userId, boolean ban) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host removes a user");
            if (userId.equals(hostId)) {
                throw refused(HttpStatus.CONFLICT, "The host can't be removed");
            }
            if (bundle.status() == GameStatus.FINISHED) {
                throw refused(HttpStatus.CONFLICT, "The game is over");
            }
            val target = find(participants.of(gameBundleId), userId)
                    .orElseThrow(() -> refused(HttpStatus.NOT_FOUND, "The user isn't in this game"));
            if (!target.isPerson()) {
                throw refused(HttpStatus.CONFLICT, "Remove the bot from its seat instead");
            }
            val seated = bundle.status() == GameStatus.RUNNING && target.isPlayer();
            if (seated) {
                seats.leave(gameBundleId, target.playerNumber(), ban ? LeaveReason.BANNED : LeaveReason.KICKED);
            }
            seats.withdrawAll(gameBundleId, userId);
            participants.remove(gameBundleId, userId);
            if (ban) {
                seats.ban(gameBundleId, userId);
            }
            val gone = Change.disconnect(userId, ban ? Disconnect.BANNED : Disconnect.REMOVED).seatChangedIf(seated);
            val removed = seated ? personLeft(gameBundleId, gone) : gone;
            return target.isPlayer()
                    ? removed.telling(tell(bundle, userId, target.playerNumber(), ban ? SeatChange.BANNED : SeatChange.KICKED))
                    : removed;
        });
    }

    public Room cancel(UUID gameBundleId, UUID hostId) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host cancels the game");
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "Only a game that hasn't started can be canceled");
            }
            bundles.end(gameBundleId, EndReason.CANCELLED);
            return Change.everyone(Disconnect.CANCELLED);
        });
    }

    /**
     * The host seats a bot of the preset: in a lobby's open seat, the one given or the next, or in a vacant seat of a
     * running game, where it takes over at once.
     */
    public Room addBot(UUID gameBundleId, UUID hostId, BotPreset preset, Integer playerNumber) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host seats a bot");
            requireNotOver(bundle);
            if (bundle.mode() != GameMode.STANDARD) {
                throw refused(HttpStatus.FORBIDDEN, "A sandbox has one user, who holds every seat");
            }
            val players = participants.of(gameBundleId).stream().filter(Participant::isPlayer).toList();
            if (bundle.status() == GameStatus.RUNNING) {
                val vacant = vacantSeats(bundle, players);
                val seat = playerNumber == null ? vacant.stream().findFirst() : Optional.of(playerNumber).filter(vacant::contains);
                val taken = seat.orElseThrow(() -> refused(HttpStatus.CONFLICT, playerNumber == null
                        ? "No seat is vacant"
                        : "Seat " + playerNumber + " isn't vacant"));
                return Change.seatChanged().telling(tell(bundle, seatBot(gameBundleId, taken, preset, true), taken, SeatChange.TOOK));
            }
            // a game needs a person
            if (players.stream().filter(player -> !player.isPerson()).count() >= MAX_PLAYERS - 1) {
                throw refused(HttpStatus.CONFLICT, "A game takes at most " + (MAX_PLAYERS - 1) + " bots");
            }
            val open = openSeats(bundle, players);
            if (open.isEmpty()) {
                throw refused(HttpStatus.CONFLICT, "The game is full");
            }
            if (playerNumber != null && !open.contains(playerNumber)) {
                throw refused(HttpStatus.CONFLICT, "Seat " + playerNumber + " isn't free");
            }
            val seat = playerNumber != null ? playerNumber : open.getFirst();
            return Change.none().telling(tell(bundle, seatBot(gameBundleId, seat, preset, false), seat, SeatChange.TOOK));
        });
    }

    /**
     * The host takes a bot out of its seat: in a running game the seat is vacant then, and the game waits there until
     * someone takes it or the host seats another bot. A bot that leaves a seat leaves the game.
     */
    public Room removeBot(UUID gameBundleId, UUID hostId, int playerNumber) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host removes a bot");
            requireNotOver(bundle);
            val bot = participants.of(gameBundleId).stream()
                    .filter(participant -> Integer.valueOf(playerNumber).equals(participant.playerNumber()))
                    .filter(participant -> !participant.isPerson())
                    .findFirst()
                    .orElseThrow(() -> refused(HttpStatus.CONFLICT, "No bot holds seat " + playerNumber));
            participants.remove(gameBundleId, bot.userId());
            val told = tell(bundle, bot.userId(), playerNumber, SeatChange.REMOVED);
            if (bundle.status() == GameStatus.RUNNING) {
                seats.leave(gameBundleId, playerNumber, LeaveReason.REMOVED);
                return Change.seatChanged().telling(told);
            }
            return Change.none().telling(told);
        });
    }

    public Room takeSeat(UUID gameBundleId, UUID userId, int playerNumber) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            requireRunningGame(bundle);
            if (seats.banned(gameBundleId, userId)) {
                throw refused(HttpStatus.FORBIDDEN, "The host banned you from this game");
            }
            if (playerNumber < 1 || playerNumber > bundle.playerCount()) {
                throw refused(HttpStatus.BAD_REQUEST, "No seat " + playerNumber);
            }
            val everyone = participants.of(gameBundleId);
            if (everyone.stream().anyMatch(participant -> Integer.valueOf(playerNumber).equals(participant.playerNumber()))) {
                throw refused(HttpStatus.CONFLICT, "The seat is taken");
            }
            if (bundle.outOfTime(playerNumber)) {
                throw refused(HttpStatus.CONFLICT, "That seat has no time left. The host can give it to a bot.");
            }
            val me = find(everyone, userId);
            if (me.isPresent() && me.get().isPlayer()) {
                throw refused(HttpStatus.CONFLICT, "You hold a seat already");
            }
            val held = seats.history(gameBundleId).stream()
                    .filter(holder -> holder.userId().equals(userId))
                    .map(SeatHolder::playerNumber)
                    .filter(seat -> seat != playerNumber)
                    .findFirst();
            if (held.isPresent()) {
                throw refused(HttpStatus.CONFLICT, "You held seat " + held.get() + ": only that one can be yours");
            }
            limit.requireRoom(userId);
            if (me.isPresent()) {
                participants.seat(gameBundleId, userId, playerNumber);
            } else {
                participants.add(gameBundleId, userId, playerNumber);
            }
            seats.take(gameBundleId, playerNumber, userId);
            return Change.disconnect(userId, Disconnect.SEAT_CHANGED).telling(tell(bundle, userId, playerNumber, SeatChange.TOOK));
        });
    }

    public Room vote(UUID gameBundleId, UUID userId, VoteKind kind, int playerNumber) {
        return change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            requireRunningGame(bundle);
            val players = participants.of(gameBundleId).stream().filter(Participant::isPlayer).toList();
            val host = bundle.hostUserId().equals(userId);
            if (!host && find(players, userId).isEmpty()) {
                throw refused(HttpStatus.FORBIDDEN, "Only the players vote");
            }
            if (kind == VoteKind.ABANDON) {
                if (!host) {
                    seats.vote(gameBundleId, kind, 0, userId);
                }
                return Change.abandon(host || passes(gameBundleId, kind, 0, players));
            }
            if (kind == VoteKind.EXTRA_TIME) {
                if (bundle.pace() != Pace.LIVE) {
                    throw refused(HttpStatus.CONFLICT, "Only a live game has a clock");
                }
                if (host) {
                    seats.clearVotes(gameBundleId, kind, 0);
                    return Change.none().adding(new ExtraTime(find(players, userId).map(Participant::playerNumber).orElse(null), false));
                }
                seats.vote(gameBundleId, kind, 0, userId);
                return votedTime(gameBundleId, Change.none());
            }
            val holder = players.stream()
                    .filter(player -> player.playerNumber() == playerNumber)
                    .findFirst()
                    .orElseThrow(() -> refused(HttpStatus.CONFLICT, "Nobody holds seat " + playerNumber));
            if (holder.userId().equals(userId)) {
                throw refused(HttpStatus.CONFLICT, "Leave your seat instead");
            }
            if (!holder.isPerson()) {
                throw refused(HttpStatus.CONFLICT, "The host removes a bot");
            }
            if (!host) {
                seats.vote(gameBundleId, kind, playerNumber, userId);
            }
            if (host || passes(gameBundleId, kind, playerNumber, players)) {
                vacate(gameBundleId, holder, LeaveReason.VOTED_OUT);
                return personLeft(gameBundleId, Change.disconnect(holder.userId(), Disconnect.SEAT_CHANGED)
                        .telling(tell(bundle, holder.userId(), playerNumber, SeatChange.VOTED_OUT)));
            }
            return Change.none();
        });
    }

    /**
     * The player of a live game's seat with no time left loses it, as by a vote. Not if he got more time since, or
     * somebody else holds the seat.
     */
    public void timeOut(UUID gameBundleId, int playerNumber) {
        change(gameBundleId, () -> {
            val bundle = lock(gameBundleId);
            val holder = participants.of(gameBundleId).stream()
                    .filter(participant -> Integer.valueOf(playerNumber).equals(participant.playerNumber()))
                    .filter(Participant::isPerson)
                    .findFirst();
            if (bundle.status() != GameStatus.RUNNING || !bundle.outOfTime(playerNumber) || holder.isEmpty()) {
                return Change.none();
            }
            val user = holder.get().userId();
            vacate(gameBundleId, holder.get(), LeaveReason.TIMED_OUT);
            return personLeft(gameBundleId, Change.disconnect(user, Disconnect.SEAT_CHANGED)
                    .telling(tell(bundle, user, playerNumber, SeatChange.TIMED_OUT)));
        });
    }

    public Room withdraw(UUID gameBundleId, UUID userId, VoteKind kind, int playerNumber) {
        transaction.executeWithoutResult(ignored -> {
            requireRunningGame(lock(gameBundleId));
            seats.withdraw(gameBundleId, kind, kind == VoteKind.VACATE ? playerNumber : 0, userId);
        });
        return changed(gameBundleId);
    }

    public Room rematch(UUID gameBundleId, UUID hostId) {
        val id = transaction.execute(ignored -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host opens a rematch");
            if (bundle.mode() != GameMode.STANDARD || bundle.status() != GameStatus.FINISHED
                    || bundle.endReason() != EndReason.WON) {
                throw refused(HttpStatus.CONFLICT, "Only a game that was played has a rematch");
            }
            if (bundle.rematchId() != null) {
                throw refused(HttpStatus.CONFLICT, "The rematch is open already");
            }
            val name = bundle.name().startsWith("Rematch: ") ? bundle.name() : "Rematch: " + bundle.name();
            val created = bundles.create(name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name, hostId,
                    bundle.practice());
            bundles.objective(created, bundle.objective());
            bundles.options(created, bundle.options());
            bundles.pace(created, bundle.pace(), bundle.minutesPerPlayer());
            // as many seats as the game's lobby had, which are enough for every holder at the end
            bundles.closedSeats(created, bundle.closedSeats());
            // A holder who plays as many games as there may be is left out, and can join once he has room; a bot plays
            // any number. The users' rows are locked in one order, so two rematches at once don't wait for each other.
            val seated = participants.of(gameBundleId).stream()
                    .filter(Participant::isPlayer)
                    .sorted(Comparator.comparing(Participant::userId))
                    .filter(player -> !player.isPerson() || limit.hasRoom(player.userId()))
                    .toList();
            seated.forEach(player -> participants.add(created, player.userId(), player.playerNumber()));
            participants.startingCylon(gameBundleId).ifPresent(seat -> participants.startingCylon(created, seat));
            if (find(seated, hostId).isEmpty()) {
                participants.add(created, hostId, null);
            }
            bundles.rematch(gameBundleId, created);
            return created;
        });
        // the old game's table offers the way to the rematch
        events.publishEvent(new RoomChanged(gameBundleId));
        return room(id);
    }

    /**
     * The host picks the Objective Card while the game is in its lobby.
     */
    public Room objective(UUID gameBundleId, UUID hostId, ObjectiveCard objective) {
        if (objective == null) {
            throw refused(HttpStatus.BAD_REQUEST, "Which objective?");
        }
        transaction.executeWithoutResult(ignored -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host picks the objective");
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "The game has started already");
            }
            bundles.objective(gameBundleId, objective);
        });
        return changed(gameBundleId);
    }

    /**
     * The host picks how the game's rules change while the game is in its lobby, all of the options at once. Bans that no
     * game could start with are refused here, those that leave too few characters for who sits there only at the start:
     * players still come and go.
     */
    public Room options(UUID gameBundleId, UUID hostId, GameOptions options) {
        if (options == null) {
            throw refused(HttpStatus.BAD_REQUEST, "Which options?");
        }
        if (options.startingCylon() != null) {
            // nobody would learn it, as the table doesn't tell
            throw refused(HttpStatus.BAD_REQUEST, "Who starts as a Cylon is picked at his seat");
        }
        options.problem(MIN_PLAYERS).ifPresent(problem -> {
            throw refused(HttpStatus.CONFLICT, problem);
        });
        transaction.executeWithoutResult(ignored -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host picks the options");
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "The game has started already");
            }
            bundles.options(gameBundleId, options);
        });
        return changed(gameBundleId);
    }

    /**
     * The host picks in the lobby of a practice game who starts as a Cylon ({@code GameOptions.startingCylon}), a bot too:
     * one player at most, in place of whom he picked before. Everyone in the lobby sees it, nobody at the table does. It
     * is the player's, who takes it to another seat as the start closes them up, and drops it as he leaves his.
     *
     * @param playerNumber his seat, {@code null} for nobody
     */
    public Room startingCylon(UUID gameBundleId, UUID hostId, Integer playerNumber) {
        transaction.executeWithoutResult(ignored -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host picks who starts as a Cylon");
            if (!bundle.practice()) {
                throw refused(HttpStatus.CONFLICT, "Only in a practice game a player starts as a Cylon");
            }
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "The game has started already");
            }
            if (playerNumber != null && participants.of(gameBundleId).stream()
                    .noneMatch(participant -> playerNumber.equals(participant.playerNumber()))) {
                throw refused(HttpStatus.CONFLICT, "Nobody holds seat " + playerNumber);
            }
            participants.startingCylon(gameBundleId, playerNumber);
        });
        return changed(gameBundleId);
    }

    /**
     * The host picks while the game is in its lobby whether it is played by email or live, and what each player of a
     * live game has for the whole of it.
     */
    public Room pace(UUID gameBundleId, UUID hostId, Pace pace, int minutesPerPlayer) {
        if (pace == null) {
            throw refused(HttpStatus.BAD_REQUEST, "Which game type?");
        }
        if (!MINUTES_PER_PLAYER.contains(minutesPerPlayer)) {
            throw refused(HttpStatus.BAD_REQUEST, "A player has 30 minutes, 1, 2 or 3 hours");
        }
        transaction.executeWithoutResult(ignored -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host picks the game type");
            if (bundle.mode() != GameMode.STANDARD) {
                throw refused(HttpStatus.FORBIDDEN, "A sandbox has no clock");
            }
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "The game has started already");
            }
            if (bundle.practice() && pace == Pace.LIVE) {
                throw refused(HttpStatus.CONFLICT, "A practice game is always played by email");
            }
            bundles.pace(gameBundleId, pace, minutesPerPlayer);
        });
        return changed(gameBundleId);
    }

    /**
     * The host closes seats of his lobby, or opens them again, to cap how many play: it takes {@link #MAX_PLAYERS} less
     * the closed ones, at least {@link #MIN_PLAYERS}, and never fewer than it seats already.
     */
    public Room closeSeats(UUID gameBundleId, UUID hostId, int count) {
        transaction.executeWithoutResult(ignored -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, hostId, "Only the host closes seats");
            if (bundle.mode() != GameMode.STANDARD) {
                throw refused(HttpStatus.FORBIDDEN, "A sandbox has one user, who holds every seat");
            }
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "The game has started already");
            }
            if (count < 0 || MAX_PLAYERS - count < MIN_PLAYERS) {
                throw refused(HttpStatus.BAD_REQUEST, "A game has " + MIN_PLAYERS + " to " + MAX_PLAYERS + " seats");
            }
            if (MAX_PLAYERS - count < participants.of(gameBundleId).stream().filter(Participant::isPlayer).count()) {
                throw refused(HttpStatus.CONFLICT, "A seat someone holds can't be closed");
            }
            bundles.closedSeats(gameBundleId, count);
        });
        return changed(gameBundleId);
    }

    public Room start(UUID gameBundleId, UUID userId) {
        val started = transaction.execute(ignored -> {
            val bundle = lock(gameBundleId);
            requireHost(bundle, userId, "Only the host starts the game");
            if (bundle.status() != GameStatus.LOBBY) {
                throw refused(HttpStatus.CONFLICT, "The game has started already");
            }
            val players = participants.of(gameBundleId).stream().filter(Participant::isPlayer).toList();
            if (players.size() < MIN_PLAYERS || players.size() > MAX_PLAYERS) {
                throw refused(HttpStatus.CONFLICT, "A game needs " + MIN_PLAYERS + " to " + MAX_PLAYERS + " players");
            }
            if (players.stream().noneMatch(Participant::isPerson)) {
                throw refused(HttpStatus.CONFLICT, "A game needs a person among its players");
            }
            bundle.options().problem(players.size()).ifPresent(problem -> {
                throw refused(HttpStatus.CONFLICT, problem);
            });
            if (bundle.pace() == Pace.LIVE) {
                requireEveryoneHere(gameBundleId, players);
            }
            // ascending, so a seat moves down to one that is free already
            for (int i = 0; i < players.size(); i++) {
                participants.seat(gameBundleId, players.get(i).userId(), i + 1);
                seats.take(gameBundleId, i + 1, players.get(i).userId());
            }
            // the lobby's chat goes on at the table: a line names the seat its writer plays from now on, none for an
            // observer or a user who left, as a lobby's seat names no player of the game; a seat line keeps its none
            jdbc.sql("""
                            UPDATE chat_message c SET player_number = (
                                SELECT p.player_number FROM participant p
                                WHERE p.game_bundle_id = c.game_bundle_id AND p.user_id = c.user_id)
                            WHERE c.game_bundle_id = :game AND c.seat_change IS NULL""")
                    .param("game", gameBundleId)
                    .update();
            bundles.playerCount(gameBundleId, players.size());
            val options = bundle.options().toBuilder()
                    .startingCylon(participants.startingCylon(gameBundleId).orElse(null)).build();
            return new Start(players.size(), bundle.objective(), options);
        });
        sessions.start(gameBundleId, started.playerCount(), started.objective(), started.options());
        // The lobby's connections have no game: each connects again, and the handshake gives it the viewer of its seat.
        sessions.disconnectEveryone(gameBundleId, Disconnect.SEAT_CHANGED);
        return changed(gameBundleId);
    }

    public Games games(UUID userId) {
        // the user's own first, so the cut never takes one of them, however long it rests, then the running live games
        val summaries = jdbc.sql("""
                        SELECT g.*, h.name AS host_name,
                               (SELECT count(*) FROM participant p WHERE p.game_bundle_id = g.id
                                AND p.player_number IS NOT NULL) AS players,
                               me.user_id AS my_user_id, me.player_number AS my_player_number,
                               me.player_number IS NOT NULL AND EXISTS (
                                   SELECT 1 FROM chat_message c LEFT JOIN app_user writer ON writer.id = c.user_id
                                   WHERE c.game_bundle_id = g.id AND c.user_id IS DISTINCT FROM me.user_id
                                   AND c.created_at > me.last_seen_at
                                   AND (writer.bot IS NULL OR c.seat_change IS NOT NULL)) AS new_chat,
                               mine.character AS my_character, mine.eliminated AS my_eliminated,
                               asked.player_number AS asked_player_number,
                               asked.count AS asked_count, holder.id AS asked_user_id, holder.name AS asked_name, theirs.character AS asked_character
                        FROM game_bundle g
                        JOIN app_user h ON h.id = g.host_user_id
                        LEFT JOIN participant me ON me.game_bundle_id = g.id AND me.user_id = :user
                        LEFT JOIN seat_result mine ON mine.game_bundle_id = g.id AND mine.player_number = me.player_number
                        CROSS JOIN LATERAL (SELECT CASE WHEN g.mode = 'STANDARD' AND NOT g.waiting_in_secret
                                                        THEN cardinality(g.waiting_for_player_numbers)
                                                        ELSE 0 END AS count) open
                        CROSS JOIN LATERAL (SELECT open.count, CASE WHEN open.count = 1
                                                        THEN g.waiting_for_player_numbers[1] END AS player_number) asked
                        LEFT JOIN participant seat ON seat.game_bundle_id = g.id AND seat.player_number = asked.player_number
                        LEFT JOIN app_user holder ON holder.id = seat.user_id
                        LEFT JOIN seat_result theirs ON theirs.game_bundle_id = g.id
                                                     AND theirs.player_number = asked.player_number
                        WHERE g.status IN ('LOBBY', 'RUNNING')
                        ORDER BY (me.player_number IS NOT NULL OR me.user_id IS NOT NULL AND g.mode = 'SANDBOX') DESC,
                                 (g.status = 'RUNNING' AND g.pace = 'LIVE') DESC, g.updated_at DESC
                        LIMIT 200""")
                .param("user", userId)
                .query((row, number) -> {
                    val bundle = bundles.map(row, number);
                    val participant = row.getObject("my_user_id") != null;
                    val seat = (Integer) row.getObject("my_player_number");
                    val players = row.getInt("players");
                    val waitingForMe = bundle.status() == GameStatus.RUNNING && participant
                            && (bundle.mode() == GameMode.SANDBOX
                            || seat != null && bundle.waitingForPlayerNumbers().contains(seat));
                    val seats = bundle.status() == GameStatus.LOBBY
                            ? lobbySeats(bundle)
                            : bundle.playerCount() != null ? bundle.playerCount() : players;
                    val vacant = bundle.mode() == GameMode.STANDARD ? Math.max(0, seats - players) : 0;
                    return new GameSummary(bundle.id(), bundle.name(), bundle.status(), bundle.mode(), bundle.turn(),
                            bundle.hostUserId(), row.getString("host_name"), players, seats, participant, seat, waitingForMe,
                            bundle.updatedAt(), bundle.openable(), vacant,
                            bundle.createdAt(), bundle.practice(), bundle.pace(),
                            row.getBoolean("new_chat") && !presence.online(bundle.id()).contains(userId),
                            bundle.objective(), character(row, "my_character"), row.getBoolean("my_eliminated"), waitingFor(row),
                            row.getInt("asked_count"));
                })
                .list();
        val standard = summaries.stream().filter(game -> game.mode() == GameMode.STANDARD).toList();
        return new Games(
                standard.stream().filter(game -> game.status() == GameStatus.LOBBY)
                        .sorted(Comparator.comparing(GameSummary::createdAt).reversed()).toList(),
                summaries.stream().filter(game -> game.participant()
                        && (game.mode() == GameMode.SANDBOX || game.myPlayerNumber() != null))
                        .sorted(Comparator.comparing(GameSummary::updatedAt).reversed()).toList(),
                standard.stream().filter(game -> game.status() == GameStatus.RUNNING)
                        .sorted(Comparator.comparing((GameSummary game) -> game.pace() != Pace.LIVE)
                                .thenComparing(GameSummary::updatedAt, Comparator.reverseOrder())).toList(),
                summaries.stream().filter(game -> game.mode() == GameMode.SANDBOX)
                        .sorted(Comparator.comparing(GameSummary::updatedAt).reversed()).toList(),
                history.lastGame().orElse(null),
                onlineUsers.askedBy(userId));
    }

    private static WaitingFor waitingFor(ResultSet row) throws SQLException {
        val asked = (Integer) row.getObject("asked_player_number");
        return asked == null
                ? null
                : new WaitingFor(asked, row.getObject("asked_user_id", UUID.class), row.getString("asked_name"),
                        character(row, "asked_character"));
    }

    private static Character character(ResultSet row, String column) throws SQLException {
        val character = row.getString(column);
        return character == null ? null : Character.valueOf(character);
    }

    // The change runs in a transaction that locks the game's row; what it leaves to do runs once it is committed. No room
    // is left of a game it abandoned.
    private Room change(UUID gameBundleId, java.util.function.Supplier<Change> change) {
        val done = transaction.execute(ignored -> change.get());
        if (done.abandon() && sessions.abandon(gameBundleId)) {
            events.publishEvent(new RoomChanged(gameBundleId));
            return null;
        }
        // First, so the room his connections are queued after the close never reaches them: a user out of the game hears
        // only why, and one whose seat changed gets the room on the connection he opens next.
        done.disconnect().forEach((userId, why) -> sessions.disconnect(gameBundleId, userId, why));
        if (done.everyone() != null) {
            sessions.disconnectEveryone(gameBundleId, done.everyone());
        }
        if (done.seats()) {
            sessions.seatsChanged(gameBundleId);
        }
        // before the room, which tells that a seat without time opened again
        if (done.extraTime() != null) {
            sessions.addTime(gameBundleId, done.extraTime().playerNumber(), done.extraTime().voted());
        }
        val room = changed(gameBundleId);
        // after the room, which names whoever took a seat
        done.told().forEach(events::publishEvent);
        return room;
    }

    // Everyone who has the game open, in its lobby or at its table, hears of the change over his socket.
    private Room changed(UUID gameBundleId) {
        events.publishEvent(new RoomChanged(gameBundleId));
        return room(gameBundleId);
    }

    // A free bot user of the preset takes the seat: in a running game as its holder, as a person's takeSeat does.
    private UUID seatBot(UUID gameBundleId, int seat, BotPreset preset, boolean running) {
        val kind = preset == null ? BotPreset.DEFAULT : preset;
        val bot = botUsers.free(gameBundleId, kind)
                .orElseThrow(() -> refused(HttpStatus.CONFLICT, "Every bot of that kind plays here already"));
        participants.add(gameBundleId, bot, seat);
        if (running) {
            seats.take(gameBundleId, seat, bot);
        }
        return bot;
    }

    // The chat tells who took a seat or left it, in the lobby and at the table, a bot too, never an observer's coming and
    // going. A lobby's line names no seat: the start closes the seats up, so a lobby's seat is no seat of the game.
    private Posted tell(GameBundle bundle, UUID userId, int seat, SeatChange change) {
        return chat.seatChanged(bundle.id(), userId, bundle.status() == GameStatus.LOBBY ? null : seat, change);
    }

    private boolean nobodySeated(UUID gameBundleId) {
        return participants.of(gameBundleId).stream().noneMatch(player -> player.isPlayer() && player.isPerson());
    }

    private void vacate(UUID gameBundleId, Participant holder, LeaveReason reason) {
        participants.seat(gameBundleId, holder.userId(), null);
        seats.leave(gameBundleId, holder.playerNumber(), reason);
        seats.withdrawAll(gameBundleId, holder.userId());
    }

    // A person left a seat of the running game: the open vote for more time may need fewer votes now.
    private Change personLeft(UUID gameBundleId, Change change) {
        return nobodySeated(gameBundleId) ? change.abandonedIf(true) : votedTime(gameBundleId, change);
    }

    private Change votedTime(UUID gameBundleId, Change change) {
        val players = participants.of(gameBundleId).stream().filter(Participant::isPlayer).toList();
        if (!passes(gameBundleId, VoteKind.EXTRA_TIME, 0, players)) {
            return change;
        }
        // so it can be held again
        seats.clearVotes(gameBundleId, VoteKind.EXTRA_TIME, 0);
        return change.adding(new ExtraTime(null, true));
    }

    private boolean passes(UUID gameBundleId, VoteKind kind, int playerNumber, List<Participant> players) {
        val vote = votes(gameBundleId, players).stream()
                .filter(open -> open.kind() == kind && open.playerNumber() == playerNumber)
                .findFirst();
        return vote.isPresent() && vote.get().voters().size() >= vote.get().needed();
    }

    // Bots never vote and don't count among the voters.
    private List<Vote> votes(UUID gameBundleId, List<Participant> players) {
        val seated = new HashSet<UUID>();
        players.stream().filter(Participant::isPerson).forEach(player -> seated.add(player.userId()));
        val byVote = new LinkedHashMap<String, List<Ballot>>();
        for (val ballot : seats.ballots(gameBundleId)) {
            if (seated.contains(ballot.userId())) {
                byVote.computeIfAbsent(ballot.kind() + ":" + ballot.playerNumber(), ignored -> new ArrayList<>()).add(ballot);
            }
        }
        return byVote.values().stream().map(ballots -> {
            val first = ballots.getFirst();
            val voters = first.kind() == VoteKind.VACATE ? seated.size() - 1 : seated.size();
            return new Vote(first.kind(), first.playerNumber(), ballots.stream().map(Ballot::userId).toList(), voters / 2 + 1);
        }).toList();
    }

    // A live game's clocks run from the start, so nobody may be away then. A bot always is there.
    private void requireEveryoneHere(UUID gameBundleId, List<Participant> players) {
        val here = presence.online(gameBundleId);
        val away = players.stream()
                .filter(player -> player.isPerson() && !here.contains(player.userId()))
                .map(Participant::name)
                .collect(Collectors.joining(", "));
        if (!away.isEmpty()) {
            throw refused(HttpStatus.CONFLICT, "A live game starts with everyone here. Away: " + away);
        }
    }

    private static int lobbySeats(GameBundle bundle) {
        return MAX_PLAYERS - bundle.closedSeats();
    }

    // A lobby's free seats a player may take, the lowest first: the highest free seats are the closed ones.
    private static List<Integer> openSeats(GameBundle bundle, List<Participant> players) {
        val taken = players.stream().map(Participant::playerNumber).toList();
        return IntStream.rangeClosed(1, MAX_PLAYERS).filter(seat -> !taken.contains(seat))
                .limit(Math.max(0, lobbySeats(bundle) - players.size()))
                .boxed().toList();
    }

    private static List<Integer> vacantSeats(GameBundle bundle, List<Participant> players) {
        if (bundle.status() != GameStatus.RUNNING || bundle.mode() != GameMode.STANDARD || bundle.playerCount() == null) {
            return List.of();
        }
        val taken = players.stream().map(Participant::playerNumber).toList();
        return IntStream.rangeClosed(1, bundle.playerCount()).filter(seat -> !taken.contains(seat)).boxed().toList();
    }

    private static Optional<Participant> find(List<Participant> participants, UUID userId) {
        return participants.stream().filter(participant -> participant.userId().equals(userId)).findFirst();
    }

    private static void requireHost(GameBundle bundle, UUID userId, String reason) {
        if (!bundle.hostUserId().equals(userId)) {
            throw refused(HttpStatus.FORBIDDEN, reason);
        }
    }

    // A finished game keeps its seats, observers and votes as they were: only its chat goes on, and its host's rematch.
    private static void requireNotOver(GameBundle bundle) {
        if (bundle.status() == GameStatus.FINISHED) {
            throw refused(HttpStatus.CONFLICT, "The game is over");
        }
    }

    private static void requireRunningGame(GameBundle bundle) {
        if (bundle.mode() != GameMode.STANDARD) {
            throw refused(HttpStatus.FORBIDDEN, "A sandbox has one user, who holds every seat");
        }
        if (bundle.status() != GameStatus.RUNNING) {
            throw refused(HttpStatus.CONFLICT, "The game isn't running");
        }
    }

    private GameBundle lock(UUID gameBundleId) {
        return bundles.findForUpdate(gameBundleId).orElseThrow(() -> refused(HttpStatus.NOT_FOUND, "No such game"));
    }

    private static ResponseStatusException refused(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }
}
