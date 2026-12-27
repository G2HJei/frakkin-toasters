package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.EndReason;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.history.PlayerHistory;
import xyz.zlatanov.frakkintoasters.backend.history.PlayerHistory.FinishedGame;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants.Participant;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.LeaveReason;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.SeatHolder;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.GamesPlayed;
import xyz.zlatanov.frakkintoasters.backend.statistics.StatisticsStore;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The exit of milestone D: a game of four played over "three days", restored from the rows twice a day, whose second
 * seat is handed over mid-game by a vote of the others to an observer who goes on in it, until the game ends with the
 * engine's winner, the results' report, the seat's history and each holder's history of games.
 */
class SessionExitTest extends BackendTest {

    private static final long SEED       = 12L;
    private static final int  INPUT_CAP  = 20_000;
    // the game "restarts" this often: the session is dropped, and the next command restores it from the rows
    private static final int  RESTART_AT = 40;

    @Autowired
    Lobby         lobby;
    @Autowired
    Seats         seats;
    @Autowired
    GameBundles   bundles;
    @Autowired
    GameSessions  sessions;
    @Autowired
    JournalCodec  codec;
    @Autowired
    PlayerHistory history;
    @Autowired
    StatisticsStore statistics;

    @Test
    void aGameOverDaysWithAPlayerReplacedMidGameFinishesWithItsResults() {
        val names = List.of("Adama", "Roslin", "Starbuck", "Apollo");
        val users = new ArrayList<UUID>();
        names.forEach(name -> users.add(createUser(name)));
        val dualla = createUser("Dualla");
        val room = lobby.host(users.getFirst(), "Three days");
        users.subList(1, 4).forEach(user -> lobby.join(room.id(), user, Role.PLAYER));
        lobby.join(room.id(), dualla, Role.OBSERVER);
        val game = room.id();
        // what the lobby's start does, with a seeded engine, so the game is the same every run
        for (int seat = 1; seat <= 4; seat++) {
            seats.take(game, seat, users.get(seat - 1));
        }
        bundles.playerCount(game, 4);
        sessions.start(game, GameEngine.start(4, SEED));

        val random = new Random(SEED);
        var replaced = false;
        var restarts = 0;
        for (int input = 1; input <= INPUT_CAP; input++) {
            if (bundles.find(game).orElseThrow().status() == GameStatus.FINISHED) {
                break;
            }
            if (input % RESTART_AT == 0) {
                sessions.evict(game);
                restarts++;
            }
            if (!replaced && input == 150) {
                lobby.vote(game, users.get(2), VoteKind.VACATE, 2);
                val voted = lobby.vote(game, users.get(3), VoteKind.VACATE, 2);
                assertEquals(List.of(2), voted.vacantSeats());
                val taken = lobby.takeSeat(game, dualla, 2);
                assertEquals(dualla, holder(taken.players(), 2));
                replaced = true;
            }
            answer(game, random);
        }

        val bundle = bundles.find(game).orElseThrow();
        assertEquals(GameStatus.FINISHED, bundle.status(), "the game ends");
        assertEquals(EndReason.WON, bundle.endReason());
        assertTrue(replaced, "the seat was handed over mid-game");
        assertTrue(restarts >= 4);
        val session = sessions.cached(game).orElseThrow();
        val outcome = session.view().outcome().orElseThrow();
        assertEquals(outcome, bundle.winnerTeam());
        val report = session.report().orElseThrow();
        assertEquals(outcome, report.winner());
        assertEquals(session.view().winners(), report.winners());
        sessions.evict(game);
        assertEquals(outcome, sessions.history(game, Viewer.observer()).report().winner());
        val second = lobby.room(game).seatHistory().stream().filter(holder -> holder.playerNumber() == 2).toList();
        assertEquals(List.of(users.get(1), dualla), second.stream().map(SeatHolder::userId).toList());
        assertEquals(LeaveReason.VOTED_OUT, second.getFirst().reason());

        // each holder's history has the seat's result, from the report
        val holders = List.of(users.get(0), dualla, users.get(2), users.get(3));
        for (val player : report.players()) {
            val played = lastGame(holders.get(player.number() - 1));
            assertEquals(game, played.id());
            assertEquals(outcome, played.winnerTeam());
            assertEquals(player.number(), played.playerNumber());
            assertTrue(played.heldToTheEnd());
            assertEquals(player.character(), played.character());
            assertEquals(report.winners().contains(player.number()), played.won());
            assertEquals(player.cylon(), played.cylon());
        }
        val votedOut = lastGame(users.get(1));
        assertEquals(2, votedOut.playerNumber());
        assertFalse(votedOut.heldToTheEnd(), "she left the seat before the end");
        // not hers: the game runs in seconds, and an answer in the second her seat was taken counts for its next holder
        holders.forEach(user -> assertTrue(history.averageResponseSeconds(user, 1).isPresent(), "each of them responded in it"));

        // what a seat did is its holder's, or of both who held it
        for (val seat : List.of(1, 3, 4)) {
            val played = played(holders.get(seat - 1));
            assertEquals(1, played.table().games());
            assertEquals(report.winners().contains(seat) ? 1 : 0, played.results().won().size());
            assertEquals(report.players().get(seat - 1).statistics(), played.play());
        }
        val left = played(users.get(1));
        assertEquals(1, left.left());
        assertEquals(0, left.table().games());
        val taken = played(dualla);
        assertEquals(1, taken.seatsFilled());
        assertEquals(1, taken.table().games());
        assertTrue(rolls(taken.play()) + rolls(left.play()) <= rolls(report.players().get(1).statistics()));
    }

    private static int rolls(PlayerStatistics play) {
        return play.dieRolls().values().stream().mapToInt(Integer::intValue).sum();
    }

    private GamesPlayed played(UUID user) {
        val counted = (Statistics) codec.values().read(statistics.ofUser(user), Statistics.class);
        return counted.objectives().get(ObjectiveCard.KOBOL).regular();
    }

    private FinishedGame lastGame(UUID user) {
        return history.finished(user, 1).getFirst();
    }

    private void answer(UUID game, Random random) {
        val status = sessions.status(game, Viewer.observer());
        val engine = sessions.cached(game).orElseThrow().engine();
        val result = switch (engine.pendingInput().orElseThrow()) {
            case AwaitingDecision(var decision) -> submit(game, status.token(), engine, decision, random);
            case AwaitingDecisions set -> submit(game, status.token(), engine,
                    set.decisionOf(set.players().get(random.nextInt(set.players().size()))).orElseThrow(), random);
            case AwaitingChoice(int player, var options) ->
                    sessions.choose(game, Viewer.player(player), status.token(), random.nextInt(options.size()));
        };
        if (result instanceof Rejected rejected) {
            fail("refused: " + rejected.message());
        }
    }

    private CommandResult submit(UUID game, String token, GameEngine engine, PlayerDecisionEvent<?> decision,
                                 Random random) {
        val answer = AnswerFinder.find(engine.view(), decision, random, finding -> {
        }).orElseThrow();
        return sessions.submit(game, Viewer.player(decision.playerNumber()), token, codec.writeEvent(answer));
    }

    private static UUID holder(List<Participant> players, int seat) {
        return players.stream().filter(player -> player.playerNumber() == seat).findFirst().orElseThrow().userId();
    }
}
