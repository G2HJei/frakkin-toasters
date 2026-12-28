package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.history.SiteHistory;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants.Participant;
import xyz.zlatanov.frakkintoasters.backend.sandbox.Sandboxes;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class LobbyTest extends BackendTest {

    @Autowired
    Lobby       lobby;
    @Autowired
    GameBundles  bundles;
    @Autowired
    GameSessions sessions;
    @Autowired
    Sandboxes    sandboxes;
    @Autowired
    Participants participants;
    @Autowired
    Presence     presence;
    @Autowired
    Chat         chat;

    @Test
    void theHostTakesTheFirstSeatAndOthersTheNextFreeOne() {
        val host = createUser("Adama");
        val room = lobby.host(host, "Galactica");

        assertEquals(GameStatus.LOBBY, room.status());
        assertEquals(List.of(1), seats(room));
        val roslin = createUser("Roslin");
        assertEquals(List.of(1, 2), seats(lobby.join(room.id(), roslin, Role.PLAYER)));
        assertEquals(List.of(1, 2, 3), seats(lobby.join(room.id(), createUser("Starbuck"), Role.PLAYER)));
        lobby.leave(room.id(), roslin);
        assertEquals(List.of(1, 2, 3), seats(lobby.join(room.id(), createUser("Apollo"), Role.PLAYER)));
    }

    @Test
    void aUserIsInAGameOnceAndCanSwitchBeforeTheStart() {
        val host = createUser("Adama");
        val room = lobby.host(host, "Galactica");
        val tigh = createUser("Tigh");
        lobby.join(room.id(), tigh, Role.PLAYER);

        assertConflict(() -> lobby.join(room.id(), tigh, Role.PLAYER));
        val switched = lobby.join(room.id(), tigh, Role.OBSERVER);
        assertEquals(List.of(1), seats(switched));
        assertEquals(List.of(tigh), switched.observers().stream().map(Participant::userId).toList());
        assertEquals(List.of(1, 2), seats(lobby.join(room.id(), tigh, Role.PLAYER)));
        assertConflict(() -> lobby.leave(room.id(), host)); // the host stays
    }

    @Test
    void aPlayerWhoLeavesTheLobbyObservesItAndAnObserverWhoLeavesIsOut() {
        val host = createUser("Adama");
        val room = lobby.host(host, "Galactica");
        val tigh = createUser("Tigh");
        lobby.join(room.id(), tigh, Role.PLAYER);

        val left = lobby.leave(room.id(), tigh);

        assertEquals(List.of(1), seats(left));
        assertEquals(List.of(tigh), left.observers().stream().map(Participant::userId).toList());
        val out = lobby.leave(room.id(), tigh);
        assertEquals(List.of(), out.observers());
        assertConflict(() -> lobby.leave(room.id(), tigh));
    }

    @Test
    void theHostStartsWith3To7PlayersAndTheSeatsCloseUp() {
        val host = createUser("Adama");
        val room = lobby.host(host, "Galactica");
        val roslin = createUser("Roslin");
        lobby.join(room.id(), roslin, Role.PLAYER);
        assertConflict(() -> lobby.start(room.id(), host)); // 2 players
        val starbuck = createUser("Starbuck");
        lobby.join(room.id(), starbuck, Role.PLAYER);
        val apollo = createUser("Apollo");
        lobby.join(room.id(), apollo, Role.PLAYER);
        lobby.leave(room.id(), roslin);
        assertConflict(() -> lobby.start(room.id(), starbuck)); // not the host
        assertNull(room.startedAt());
        // the start writes the journal, in the format of the version that runs then
        assertNull(bundles.find(room.id()).orElseThrow().formatVersion());

        val started = lobby.start(room.id(), host);

        assertEquals(GameStatus.RUNNING, started.status());
        assertNotNull(started.startedAt());
        assertEquals(JournalCodec.FORMAT_VERSION, bundles.find(room.id()).orElseThrow().formatVersion());
        assertNull(started.endedAt());
        assertEquals(List.of(1, 2, 3), seats(started));
        assertEquals(List.of(host, starbuck, apollo), started.players().stream().map(Participant::userId).toList());
        // after the start, only observers join
        assertConflict(() -> lobby.join(room.id(), createUser("Gaeta"), Role.PLAYER));
        // Roslin, who left her seat in the lobby, and Dualla
        assertEquals(2, lobby.join(room.id(), createUser("Dualla"), Role.OBSERVER).observers().size());
        // a player who leaves now leaves his seat, see SeatsTest
        assertEquals(List.of(3), lobby.leave(room.id(), apollo).vacantSeats());
    }

    // The host's pick goes into the game's start (GameStarted journals it), and the rematch keeps it.
    @Test
    void theHostPicksTheObjectiveWhichTheGameAndItsRematchStartWith() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Earth").id();
        val roslin = createUser("Roslin");
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        assertEquals(ObjectiveCard.KOBOL, lobby.room(game).objective());

        assertEquals(ObjectiveCard.EARTH, lobby.objective(game, host, ObjectiveCard.EARTH).objective());
        assertConflict(() -> lobby.objective(game, roslin, ObjectiveCard.KOBOL));
        assertEquals(ObjectiveCard.EARTH, lobby.room(game).objective());
        lobby.start(game, host);

        assertEquals(new GameStarted(3, ObjectiveCard.EARTH), sessions.journal(game).facts().getFirst());
        assertConflict(() -> lobby.objective(game, host, ObjectiveCard.KOBOL));
        won(game);
        val rematch = lobby.rematch(game, host);
        assertEquals(ObjectiveCard.EARTH, rematch.objective());
        assertEquals(ObjectiveCard.EARTH, bundles.find(rematch.id()).orElseThrow().objective());
    }

    // As the objective: the game starts with the host's options, and the rematch keeps them.
    @Test
    void theHostPicksTheOptionsWhichTheGameAndItsRematchStartWith() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Options").id();
        val roslin = createUser("Roslin");
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        assertEquals(GameOptions.DEFAULT, lobby.room(game).options());
        val options = new GameOptions(List.of(Character.SAUL_TIGH, Character.CAVIL), 2, new ResourceModifiers(-3, 3, 0, 3),
                true, true, true, true, true, true, null);

        assertEquals(options, lobby.options(game, host, options).options());
        assertConflict(() -> lobby.options(game, roslin, GameOptions.DEFAULT));
        assertConflict(() -> lobby.options(game, host, null));
        assertConflict(() -> lobby.options(game, host, GameOptions.builder().resources(new ResourceModifiers(4, 0, 0, 0)).build()));
        assertConflict(() -> lobby.options(game, host, GameOptions.builder().bansPerPlayer(6).build()));
        assertConflict(() -> lobby.options(game, host, GameOptions.builder().startingCylon(1).build())); // a secret one
        assertEquals(options, lobby.room(game).options());
        lobby.start(game, host);

        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL, options), sessions.journal(game).facts().getFirst());
        assertConflict(() -> lobby.options(game, host, GameOptions.DEFAULT));
        won(game);
        assertEquals(options, lobby.rematch(game, host).options());
    }

    // Bans enough for 3 players are too many for 4: the room says why, and the host can't start.
    @Test
    void bansThatLeaveAPlayerWithoutACharacterHoldUpTheStart() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Bans").id();
        lobby.join(game, createUser("Roslin"), Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        val left = List.of(Character.WILLIAM_ADAMA, Character.LAURA_ROSLIN, Character.KARA_STARBUCK_THRACE);
        val options = GameOptions.builder().bannedCharacters(
                Stream.of(Character.values()).filter(character -> !left.contains(character)).toList()).build();
        assertNull(lobby.options(game, host, options).optionsProblem());
        val fourth = createUser("Gaeta");

        assertNotNull(lobby.join(game, fourth, Role.PLAYER).optionsProblem());
        assertConflict(() -> lobby.start(game, host));

        assertNull(lobby.leave(game, fourth).optionsProblem());
        lobby.start(game, host);
        assertEquals(GameStatus.RUNNING, lobby.room(game).status());
        assertNull(lobby.room(game).optionsProblem());
    }

    @Test
    void bansThatNoGameCouldStartWithAreRefused() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Too many bans").id();

        assertConflict(() -> lobby.options(game, host, GameOptions.builder().bannedCharacters(Stream.of(Character.values())
                .filter(character -> character.type() == CharacterType.PILOT).toList()).build()));
        assertEquals(GameOptions.DEFAULT, lobby.room(game).options());
    }

    @Test
    void aSandboxStartsWithItsOptions() {
        val me = createUser("Gaeta");
        val options = GameOptions.builder().personalGoals(true).build();

        val sandbox = sandboxes.start(me, 3, 1L, null, ObjectiveCard.KOBOL, options);

        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL, options), sessions.journal(sandbox).facts().getFirst());
        assertEquals(options, lobby.room(sandbox).options());
        assertConflict(() -> sandboxes.start(me, 3, 1L, null, ObjectiveCard.KOBOL,
                GameOptions.builder().bannedCharacters(List.of(Character.values())).build()));
    }

    @Test
    void theHostPicksTheGameTypeInTheLobbyAndTheRematchKeepsIt() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Evening").id();
        val roslin = createUser("Roslin");
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        assertEquals(Pace.PBEM, lobby.room(game).pace());

        val live = lobby.pace(game, host, Pace.LIVE, 120);
        assertEquals(Pace.LIVE, live.pace());
        assertEquals(120, live.minutesPerPlayer());
        assertEquals(Pace.LIVE, summary(lobby.games(roslin).open(), game).pace());
        assertConflict(() -> lobby.pace(game, roslin, Pace.PBEM, 120)); // not the host
        assertConflict(() -> lobby.pace(game, host, Pace.LIVE, 45));
        assertConflict(() -> lobby.pace(game, host, null, 60));
        assertEquals(120, lobby.room(game).minutesPerPlayer());
        // nobody has a connection here: LobbyLiveTest starts a live game
        lobby.pace(game, host, Pace.PBEM, 180);
        lobby.start(game, host);

        assertConflict(() -> lobby.pace(game, host, Pace.LIVE, 60));
        setPace(game, Pace.LIVE);
        won(game);
        val rematch = lobby.rematch(game, host);
        assertEquals(Pace.LIVE, rematch.pace());
        assertEquals(180, rematch.minutesPerPlayer());
    }

    @Test
    void aPracticeGameAndASandboxAreNeverLive() {
        val host = createUser("Kara");
        val practice = lobby.practice(host, "Toaster drill", null);
        assertTrue(practice.practice());

        assertConflict(() -> lobby.pace(practice.id(), host, Pace.LIVE, 60));
        assertEquals(Pace.PBEM, lobby.room(practice.id()).pace());
        val sandbox = sandboxes.start(host, 3, 1L, null);
        assertConflict(() -> lobby.pace(sandbox, host, Pace.LIVE, 60));
    }

    @Test
    void aPracticeGameStartsWithTheOptionsRecommendedForKobol() {
        val host = createUser("Kara");

        val practice = lobby.practice(host, "Toaster drill", null);

        assertEquals(ObjectiveCard.KOBOL, practice.objective());
        assertEquals(PracticeOptions.of(ObjectiveCard.KOBOL), practice.options());
        assertNull(practice.optionsProblem());
        assertEquals(GameOptions.DEFAULT, lobby.host(host, "Practice round").options(), "a hosted game changes nothing");

        val own = GameOptions.builder().finalFive(true).build();
        assertEquals(own, lobby.options(practice.id(), host, own).options(), "they are the host's to change");
        lobby.start(practice.id(), host);
        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL, own), sessions.journal(practice.id()).facts().getFirst());
    }

    // One at most, a bot too. The start closes the seats up, and the choice goes with the player.
    @Test
    void theHostPicksOnePlayerOfAPracticeGameWhoStartsAsACylon() {
        val host = createUser("Kara");
        val game = lobby.practice(host, "Toaster drill", null).id();
        assertNull(lobby.room(game).startingCylon());
        assertEquals(2, lobby.startingCylon(game, host, 2).startingCylon());
        assertNull(lobby.startingCylon(game, host, null).startingCylon());
        val roslin = createUser("Roslin");
        lobby.join(game, roslin, Role.PLAYER);
        assertConflict(() -> lobby.startingCylon(game, roslin, 4)); // not the host
        assertConflict(() -> lobby.startingCylon(game, host, 5)); // nobody's seat

        lobby.startingCylon(game, host, 2);
        assertEquals(4, lobby.startingCylon(game, host, 4).startingCylon());
        assertNull(lobby.room(game).options().startingCylon());
        lobby.addBot(game, host, null, null);
        lobby.removeBot(game, host, 2);
        lobby.start(game, host);

        assertEquals(new GameStarted(4, ObjectiveCard.KOBOL,
                        PracticeOptions.of(ObjectiveCard.KOBOL).toBuilder().startingCylon(3).build()),
                sessions.journal(game).facts().getFirst());
        assertNull(lobby.room(game).startingCylon(), "the table doesn't tell");
        assertConflict(() -> lobby.startingCylon(game, host, 1));
        won(game);
        assertEquals(3, lobby.rematch(game, host).startingCylon());
    }

    @Test
    void whoeverLeavesHisSeatStartsAsNoCylon() {
        val host = createUser("Kara");
        val game = lobby.practice(host, "Toaster drill", null).id();
        val roslin = createUser("Roslin");
        lobby.join(game, roslin, Role.PLAYER);
        lobby.startingCylon(game, host, 4);

        assertNull(lobby.leave(game, roslin).startingCylon());
        assertNull(lobby.join(game, roslin, Role.PLAYER).startingCylon());
        lobby.startingCylon(game, host, 2);
        lobby.removeBot(game, host, 2);
        assertNull(lobby.addBot(game, host, null, 2).startingCylon());
    }

    @Test
    void nobodyStartsAsACylonInAHostedGame() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Practice round").id();

        assertConflict(() -> lobby.startingCylon(game, host, 1));
        assertNull(lobby.room(game).startingCylon());
    }

    @Test
    void thePracticeOptionsGiveMoreResourcesByTheObjectiveAndNoCylonLeaders() {
        val resources = Map.of(
                ObjectiveCard.KOBOL, new ResourceModifiers(0, 1, 1, 2),
                ObjectiveCard.EARTH, new ResourceModifiers(1, 1, 1, 2),
                ObjectiveCard.IONIAN_NEBULA, new ResourceModifiers(0, 1, 2, 2),
                ObjectiveCard.NEW_CAPRICA, new ResourceModifiers(0, 1, 2, 3));
        val cylonLeaders = Stream.of(Character.values())
                .filter(character -> character.type() == CharacterType.CYLON_LEADER).toList();

        for (val objective : ObjectiveCard.values()) {
            val options = PracticeOptions.of(objective);
            assertEquals(GameOptions.builder().bannedCharacters(cylonLeaders).resources(resources.get(objective)).build(), options);
            assertTrue(options.problem(6).isEmpty(), "only a 7 player game needs a Leader");
        }
    }

    @Test
    void aLiveGameStartsOnlyWithEveryoneHere() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Evening").id();
        lobby.addBot(game, host, null, null);
        lobby.addBot(game, host, null, null);
        lobby.pace(game, host, Pace.LIVE, 60);

        val refused = assertThrows(ResponseStatusException.class, () -> lobby.start(game, host));

        assertEquals("A live game starts with everyone here. Away: " + lobby.room(game).players().getFirst().name(),
                refused.getReason(), "the bots never are away");
        assertEquals(GameStatus.LOBBY, lobby.room(game).status());
    }

    // The closed seats are the lobby's highest free ones: a join or a bot takes the lowest open one, and none is left once
    // the lobby seats as many as it has.
    @Test
    void theHostClosesSeatsToCapTheGame() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Four").id();
        val roslin = createUser("Roslin");
        lobby.join(game, roslin, Role.PLAYER);

        assertConflict(() -> lobby.closeSeats(game, roslin, 3)); // not the host
        assertConflict(() -> lobby.closeSeats(game, host, 5)); // 2 seats
        assertConflict(() -> lobby.closeSeats(game, host, -1));
        assertEquals(3, lobby.closeSeats(game, host, 3).closedSeats());
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        assertConflict(() -> lobby.addBot(game, host, null, 5)); // a closed seat
        assertEquals(List.of(1, 2, 3, 4), seats(lobby.addBot(game, host, null, null)));
        assertConflict(() -> lobby.join(game, createUser("Apollo"), Role.PLAYER));
        assertConflict(() -> lobby.addBot(game, host, null, null));
        assertConflict(() -> lobby.closeSeats(game, host, 4)); // 4 hold a seat

        // the seat she leaves is the open one
        lobby.leave(game, roslin);
        assertEquals(List.of(1, 2, 3, 4), seats(lobby.join(game, createUser("Helo"), Role.PLAYER)));
        lobby.closeSeats(game, host, 2);
        assertEquals(List.of(1, 2, 3, 4, 5), seats(lobby.join(game, roslin, Role.PLAYER)));
        lobby.start(game, host);

        assertEquals(0, lobby.room(game).closedSeats(), "the game's seats are its players'");
        assertConflict(() -> lobby.closeSeats(game, host, 0));
    }

    @Test
    void aClosedSeatOpensAgainAndTheRematchHasAsManySeats() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Three").id();
        lobby.closeSeats(game, host, 4);
        lobby.join(game, createUser("Roslin"), Role.PLAYER);
        lobby.join(game, createUser("Tigh"), Role.PLAYER);
        val gaeta = createUser("Gaeta");
        assertConflict(() -> lobby.join(game, gaeta, Role.PLAYER));

        lobby.closeSeats(game, host, 0);
        assertEquals(List.of(1, 2, 3, 4), seats(lobby.join(game, gaeta, Role.PLAYER)));
        lobby.leave(game, gaeta);
        lobby.closeSeats(game, host, 4);
        lobby.start(game, host);
        won(game);

        val rematch = lobby.rematch(game, host);
        assertEquals(4, rematch.closedSeats());
        assertConflict(() -> lobby.join(rematch.id(), createUser("Dualla"), Role.PLAYER));
    }

    // A lobby has its 7 seats less the closed ones, and as many vacant as nobody holds; a running game the seats it
    // started with.
    @Test
    void theListTellsALobbysSeatsWithoutTheClosedOnesAndTheVacantOnes() {
        val me = createUser("Gaeta");
        val open = lobby.host(me, "Open").id();
        lobby.join(open, createUser("Roslin"), Role.PLAYER);
        lobby.join(open, createUser("Tigh"), Role.PLAYER);
        lobby.closeSeats(open, me, 1);
        val full = lobby.host(createUser("Cain"), "Full").id();
        lobby.join(full, createUser("Fisk"), Role.PLAYER);
        lobby.join(full, createUser("Shaw"), Role.PLAYER);
        lobby.closeSeats(full, lobby.room(full).hostUserId(), 4);
        val running = started(createUser("Helo"), "Running");
        lobby.leave(running, lobby.room(running).players().getLast().userId());

        val games = lobby.games(me);

        val listedOpen = summary(games.open(), open);
        assertEquals(List.of(3, 6, 3), List.of(listedOpen.players(), listedOpen.seats(), listedOpen.vacantSeats()));
        val listedFull = summary(games.open(), full);
        assertEquals(List.of(3, 3, 0), List.of(listedFull.players(), listedFull.seats(), listedFull.vacantSeats()));
        val listedRunning = summary(games.running(), running);
        assertEquals(List.of(3, 4, 1), List.of(listedRunning.players(), listedRunning.seats(), listedRunning.vacantSeats()));
    }

    @Test
    void twoUsersRaceForTheLastSeat() throws Exception {
        val room = lobby.host(createUser("Adama"), "Galactica");
        for (int i = 2; i <= 6; i++) {
            lobby.join(room.id(), createUser("Pilot " + i), Role.PLAYER);
        }
        val racers = List.of(createUser("Kat"), createUser("Hotdog"));

        val start = new CountDownLatch(1);
        val outcomes = new ArrayList<String>();
        try (val threads = Executors.newFixedThreadPool(2)) {
            val futures = new ArrayList<Future<String>>();
            for (val racer : racers) {
                futures.add(threads.submit(() -> {
                    start.await();
                    try {
                        lobby.join(room.id(), racer, Role.PLAYER);
                        return "seated";
                    } catch (ResponseStatusException e) {
                        return "refused";
                    }
                }));
            }
            start.countDown();
            for (val future : futures) {
                outcomes.add(future.get());
            }
        }

        assertEquals(List.of("refused", "seated"), outcomes.stream().sorted().toList());
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), seats(lobby.room(room.id())));
    }

    // every game, mine too, and mine are the ones I hold a seat of and my sandboxes: one I only observe isn't
    @Test
    void theListShowsEveryGameAndMineAreTheGamesIHoldASeatOf() {
        val me = createUser("Gaeta");
        val mine = lobby.host(me, "Mine").id();
        val observed = lobby.host(createUser("Zarek"), "Observed").id();
        lobby.join(observed, me, Role.OBSERVER);
        val running = lobby.host(createUser("Cain"), "Running").id();
        lobby.join(running, createUser("Fisk"), Role.PLAYER);
        lobby.join(running, me, Role.PLAYER);
        lobby.start(running, lobby.room(running).hostUserId());
        val watched = started(createUser("Tigh"), "Watched");
        lobby.join(watched, me, Role.OBSERVER);
        val mySandbox = sandboxes.start(me, 3, 1L, null);
        val theirSandbox = sandboxes.start(createUser("Shaw"), 3, 2L, null);

        val games = lobby.games(me);

        assertEquals(Set.of(mine, running, mySandbox), Set.copyOf(ids(games.mine())));
        assertTrue(ids(games.open()).containsAll(List.of(mine, observed)));
        assertTrue(ids(games.running()).containsAll(List.of(running, watched)));
        assertTrue(ids(games.sandboxes()).containsAll(List.of(mySandbox, theirSandbox)));
        assertFalse(ids(games.open()).contains(running));
        for (val sandbox : List.of(mySandbox, theirSandbox)) {
            assertFalse(ids(games.open()).contains(sandbox));
            assertFalse(ids(games.running()).contains(sandbox));
        }
        assertFalse(ids(games.sandboxes()).contains(running));
        val theirs = games.sandboxes().stream().filter(game -> game.id().equals(theirSandbox)).findFirst().orElseThrow();
        assertFalse(theirs.participant(), "someone else's sandbox, which he only watches");
    }

    @Test
    @Transactional // rolled back: the 200 games would push those of the other tests out of their lists
    void theListKeepsMyGamesHoweverManyOthersChangedSince() {
        val me = createUser("Gaeta");
        val mine = lobby.host(me, "Mine").id();
        val mySandbox = bundles.createSandbox("My sandbox", me);
        participants.add(mySandbox, me, null);
        hoursAgo(mine, "updated_at", 40);
        hoursAgo(mySandbox, "updated_at", 20);
        val live = started(createUser("Cain"), "Live");
        setPace(live, Pace.LIVE);
        hoursAgo(live, "updated_at", 3);
        jdbc.sql("""
                        INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, mode)
                        SELECT gen_random_uuid(), 'Newer ' || n, 'LOBBY', :host, now(), now(),
                               CASE WHEN n % 2 = 0 THEN 'SANDBOX' ELSE 'STANDARD' END
                        FROM generate_series(1, 200) n""")
                .param("host", createUser("Zarek"))
                .update();

        val games = lobby.games(me);

        assertEquals(List.of(mySandbox, mine), ids(games.mine()), "by their last change");
        assertTrue(ids(games.open()).contains(mine));
        assertEquals(mySandbox, ids(games.sandboxes()).getLast(), "everyone's by their last change, mine not first");
        assertTrue(ids(games.running()).contains(live), "nor does the cut take a live game");
    }

    @Test
    void theListShowsTheNewestLobbiesFirstAndTheRunningGamesByTheirLastMoveTheLiveOnesFirst() {
        val older = lobby.host(createUser("Zarek"), "Older").id();
        val newer = lobby.host(createUser("Cain"), "Newer").id();
        val movedLast = started(createUser("Tigh"), "Moved last");
        val movedFirst = started(createUser("Helo"), "Moved first");
        val live = started(createUser("Gaeta"), "Live");
        val liveMovedFirst = started(createUser("Dualla"), "Live, moved first");
        setPace(live, Pace.LIVE);
        setPace(liveMovedFirst, Pace.LIVE);
        // the older lobby changed last, and the game that moved last started first: neither counts
        hoursAgo(older, "created_at", 2);
        hoursAgo(older, "updated_at", 0);
        hoursAgo(newer, "created_at", 1);
        hoursAgo(newer, "updated_at", 1);
        hoursAgo(movedLast, "started_at", 5);
        hoursAgo(movedLast, "updated_at", 1);
        hoursAgo(movedFirst, "started_at", 4);
        hoursAgo(movedFirst, "updated_at", 2);
        hoursAgo(live, "updated_at", 3);
        hoursAgo(liveMovedFirst, "updated_at", 4);

        val games = lobby.games(createUser("Hoshi"));

        assertEquals(List.of(newer, older), ids(games.open()).stream().filter(List.of(older, newer)::contains).toList());
        val running = List.of(live, liveMovedFirst, movedLast, movedFirst);
        assertEquals(running, ids(games.running()).stream().filter(running::contains).toList());
    }

    @Test
    void theListLeavesOutFinishedGamesAndAnnouncesTheSitesLastGamePlayedToItsEnd() {
        val me = createUser("Gaeta");
        val cain = createUser("Cain");
        val won = started(cain, "Won", cain, me);
        bundles.updateSummary(won, GameStatus.FINISHED, 9, Team.CYLONS, List.of(), false);
        // the result of seat 2, whose character the start recorded
        jdbc.sql("""
                        UPDATE seat_result SET character = 'GAIUS_BALTAR', won = true, cylon = true
                        WHERE game_bundle_id = :game AND player_number = 2""")
                .param("game", won)
                .update();
        val canceled = lobby.host(me, "Canceled").id();
        lobby.cancel(canceled, me);

        val games = lobby.games(me);

        val listed = Stream.of(games.open(), games.mine(), games.running()).flatMap(List::stream)
                .map(Lobby.GameSummary::id).toList();
        for (val finished : List.of(won, canceled)) {
            assertFalse(listed.contains(finished));
        }
        val last = games.lastGame();
        assertEquals(won, last.id());
        assertEquals(Team.CYLONS, last.winnerTeam());
        assertEquals(List.of(1, 2, 3), last.seats().stream().map(SiteHistory.Seat::playerNumber).toList());
        val baltar = last.seats().get(1);
        assertEquals(me, baltar.userId());
        assertEquals(Character.GAIUS_BALTAR, baltar.character());
        assertEquals(true, baltar.won());
        assertEquals(true, baltar.cylon());
        assertNull(last.seats().getFirst().character(), "a seat without a result");
        assertEquals(won, lobby.games(createUser("Dualla")).lastGame().id(), "the same for everyone");
    }

    // "Practice vs bots" marks its game, whatever its name, and the rematch of one is one too; a hosted game isn't.
    @Test
    void aPracticeGameIsListedAsOneAndSoIsItsRematch() {
        val me = createUser("Kara");
        val practice = lobby.practice(me, "Toaster drill", null).id();
        val hosted = lobby.host(me, "Practice round").id();

        val games = lobby.games(me);

        for (val list : List.of(games.open(), games.mine())) {
            assertTrue(summary(list, practice).practice());
            assertFalse(summary(list, hosted).practice(), "its name says nothing");
        }
        won(practice);
        val rematch = lobby.rematch(practice, me).id();
        assertTrue(bundles.find(rematch).orElseThrow().practice());
    }

    // Only someone else's line since he last had the game open, and the site's, and only for who holds a seat. Nobody has
    // a connection here: ChatLiveTest has one.
    @Test
    void aGameOfMineSaysThatItsChatHasSomethingNew() throws Exception {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val gaeta = createUser("Gaeta");
        val game = lobby.host(adama, "Chatter").id();
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, gaeta, Role.OBSERVER);
        for (val user : List.of(adama, roslin, gaeta)) {
            presence.seen(game, user, Instant.now());
        }
        assertFalse(summary(lobby.games(adama).mine(), game).newChat());
        // the clock ticks: a line of the moment he was last seen isn't new
        Thread.sleep(50);

        chat.post(game, roslin, "Good hunting");

        assertTrue(summary(lobby.games(adama).mine(), game).newChat());
        assertFalse(summary(lobby.games(roslin).mine(), game).newChat(), "her own words");
        assertFalse(summary(lobby.games(gaeta).open(), game).newChat(), "he only observes");
        presence.seen(game, adama, Instant.now());
        assertFalse(summary(lobby.games(adama).mine(), game).newChat(), "he read it");
        Thread.sleep(50);
        chat.announce(game, "This lobby will be deleted");
        assertTrue(summary(lobby.games(adama).mine(), game).newChat());
    }

    // A set of decisions asks several players at once: each of them is told the game waits for him.
    @Test
    void aGameWaitsForEveryPlayerItAsks() {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val tigh = createUser("Tigh");
        val room = lobby.host(adama, "Asks");
        lobby.join(room.id(), roslin, Role.PLAYER);
        lobby.join(room.id(), tigh, Role.PLAYER);
        lobby.start(room.id(), adama);

        bundles.updateSummary(room.id(), GameStatus.RUNNING, 1, null, List.of(2, 3), true);

        assertEquals(List.of(false, true, true), Stream.of(adama, roslin, tigh)
                .map(user -> lobby.games(user).mine().stream()
                        .filter(game -> game.id().equals(room.id()))
                        .findFirst().orElseThrow().waitingForMe())
                .toList());
    }

    // Whom a public input asks, with his character, as the table shows everyone, and the user's own character.
    @Test
    void theListNamesWhomARunningGameWaitsForAndTheCharacterTheUserPlays() {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val game = lobby.host(adama, "Waits").id();
        lobby.objective(game, adama, ObjectiveCard.EARTH);
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, createUser("Tigh"), Role.PLAYER);
        val inLobby = summary(lobby.games(adama).mine(), game);
        assertEquals(ObjectiveCard.EARTH, inLobby.objective());
        assertNull(inLobby.waitingFor());
        assertNull(inLobby.character());
        lobby.start(game, adama);
        character(game, 1, Character.WILLIAM_ADAMA);
        character(game, 2, Character.LAURA_ROSLIN);

        bundles.updateSummary(game, GameStatus.RUNNING, 1, null, List.of(2), false);

        val mine = summary(lobby.games(adama).mine(), game);
        assertEquals(ObjectiveCard.EARTH, mine.objective());
        assertEquals(Character.WILLIAM_ADAMA, mine.character());
        val name = lobby.room(game).players().get(1).name();
        val asked = new Lobby.WaitingFor(2, roslin, name, Character.LAURA_ROSLIN);
        assertEquals(asked, mine.waitingFor());
        val watched = summary(lobby.games(createUser("Gaeta")).running(), game);
        assertEquals(asked, watched.waitingFor(), "the same for everyone");
        assertNull(watched.character(), "he holds no seat");

        // the game waits for the seat all the same once nobody holds it
        lobby.leave(game, roslin);
        bundles.updateSummary(game, GameStatus.RUNNING, 1, null, List.of(2), false);
        assertEquals(new Lobby.WaitingFor(2, null, null, Character.LAURA_ROSLIN),
                summary(lobby.games(adama).mine(), game).waitingFor());
    }

    // Several players pick at once in the open: the list counts them, and names the last one.
    @Test
    void theListCountsThePlayersARunningGameWaitsFor() {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val game = started(adama, "Picks", adama, roslin);

        bundles.updateSummary(game, GameStatus.RUNNING, 1, null, List.of(1, 2, 3), false);

        val asked = summary(lobby.games(adama).mine(), game);
        assertNull(asked.waitingFor());
        assertEquals(3, asked.waitingForCount());
        assertTrue(asked.waitingForMe());

        bundles.updateSummary(game, GameStatus.RUNNING, 1, null, List.of(2), false);
        assertEquals(1, summary(lobby.games(adama).mine(), game).waitingForCount());
        assertEquals(2, summary(lobby.games(adama).mine(), game).waitingFor().playerNumber());
    }

    // Who is asked in secret tells who may hold a card: the list names nobody, not even to the player it asks.
    @Test
    void theListNamesNobodyWhileAGameAsksInSecret() {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val game = started(adama, "Secret", adama, roslin);

        bundles.updateSummary(game, GameStatus.RUNNING, 1, null, List.of(2), true);

        assertNull(summary(lobby.games(adama).mine(), game).waitingFor());
        assertEquals(0, summary(lobby.games(adama).mine(), game).waitingForCount());
        val asked = summary(lobby.games(roslin).mine(), game);
        assertNull(asked.waitingFor());
        assertTrue(asked.waitingForMe());
    }

    @Test
    void aSandboxNamesNobodyItWaitsFor() {
        val me = createUser("Gaeta");
        val sandbox = sandboxes.start(me, 3, 1L, null);

        val listed = summary(lobby.games(me).mine(), sandbox);

        assertNull(listed.waitingFor());
        assertNull(listed.character(), "he plays every seat");
        assertTrue(listed.waitingForMe());
    }

    @Test
    void theLobbyAndASandboxStartANewCapricaGame() {
        val host = createUser("Adama");
        val game = lobby.host(host, "New Caprica").id();
        lobby.join(game, createUser("Roslin"), Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        assertEquals(ObjectiveCard.NEW_CAPRICA, lobby.objective(game, host, ObjectiveCard.NEW_CAPRICA).objective());
        lobby.start(game, host);
        assertEquals(new GameStarted(3, ObjectiveCard.NEW_CAPRICA), sessions.journal(game).facts().getFirst());

        val me = createUser("Gaeta");
        val sandbox = sandboxes.start(me, 3, 1L, null, ObjectiveCard.NEW_CAPRICA, null);

        assertEquals(new GameStarted(3, ObjectiveCard.NEW_CAPRICA), sessions.journal(sandbox).facts().getFirst());
        assertEquals(ObjectiveCard.NEW_CAPRICA, lobby.room(sandbox).objective());
    }

    // a game of three players: the host and the others given, filled up with new users
    private UUID started(UUID host, String name, UUID... players) {
        val game = lobby.host(host, name).id();
        for (val player : players) {
            if (!player.equals(host)) {
                lobby.join(game, player, Role.PLAYER);
            }
        }
        for (int seat = players.length; seat < Lobby.MIN_PLAYERS; seat++) {
            lobby.join(game, createUser("Crew " + seat), Role.PLAYER);
        }
        lobby.start(game, host);
        return game;
    }

    private void character(UUID game, int seat, Character character) {
        jdbc.sql("UPDATE seat_result SET character = :character WHERE game_bundle_id = :game AND player_number = :seat")
                .param("character", character.name())
                .param("game", game)
                .param("seat", seat)
                .update();
    }

    private void setPace(UUID game, Pace pace) {
        jdbc.sql("UPDATE game_bundle SET pace = :pace WHERE id = :game")
                .param("pace", pace.name())
                .param("game", game)
                .update();
    }

    private void hoursAgo(UUID game, String column, int hours) {
        jdbc.sql("UPDATE game_bundle SET " + column + " = :at WHERE id = :game")
                .param("at", Timestamp.from(Instant.now().minus(Duration.ofHours(hours))))
                .param("game", game)
                .update();
    }

    private static List<Integer> seats(Lobby.Room room) {
        return room.players().stream().map(Participant::playerNumber).toList();
    }

    private static List<UUID> ids(List<Lobby.GameSummary> games) {
        return games.stream().map(Lobby.GameSummary::id).toList();
    }

    private static Lobby.GameSummary summary(List<Lobby.GameSummary> games, UUID id) {
        return games.stream().filter(game -> game.id().equals(id)).findFirst().orElseThrow();
    }

    private static void assertConflict(Runnable call) {
        assertThrows(ResponseStatusException.class, call::run);
    }
}
