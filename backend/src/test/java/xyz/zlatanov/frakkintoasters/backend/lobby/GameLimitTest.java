package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants.Participant;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.sandbox.Sandboxes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GameLimitTest extends BackendTest {

    @Autowired
    Lobby                      lobby;
    @Autowired
    Sandboxes                  sandboxes;
    @Autowired
    GameLimit                  limit;
    @Autowired
    Seats                      seats;
    @Autowired
    PlatformTransactionManager transactions;

    @Test
    void aUserPlaysAtMost8GamesAtOnceSandboxesIncluded() {
        val tigh = createUser("Tigh");
        val adama = createUser("Adama");
        val joined = lobby.host(adama, "Galactica");
        lobby.join(joined.id(), tigh, Role.PLAYER);
        sandboxes.start(tigh, 3, 1L, null);
        val hosted = host(tigh, GameLimit.MAX_GAMES - 2);

        assertConflict(() -> lobby.host(tigh, "One more"));
        assertConflict(() -> sandboxes.start(tigh, 3, 1L, null));
        val elsewhere = lobby.host(adama, "Pegasus");
        assertConflict(() -> lobby.join(elsewhere.id(), tigh, Role.PLAYER));
        // watching doesn't count, a seat does
        lobby.join(elsewhere.id(), tigh, Role.OBSERVER);
        assertConflict(() -> lobby.join(elsewhere.id(), tigh, Role.PLAYER));

        // a finished game doesn't count, and neither does one he left
        lobby.cancel(hosted.getFirst(), tigh);
        lobby.join(elsewhere.id(), tigh, Role.PLAYER);
        lobby.leave(joined.id(), tigh);
        lobby.host(tigh, "Again");
    }

    @Test
    void aUserAtTheLimitTakesNoSeatAndIsLeftOutOfARematch() {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val starbuck = createUser("Starbuck");
        val game = lobby.host(adama, "Galactica").id();
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, starbuck, Role.PLAYER);
        lobby.start(game, adama);
        lobby.leave(game, starbuck);
        val tigh = createUser("Tigh");
        host(tigh, GameLimit.MAX_GAMES);

        assertConflict(() -> lobby.takeSeat(game, tigh, 3));

        lobby.vote(game, adama, VoteKind.ABANDON, 0);
        host(roslin, GameLimit.MAX_GAMES);
        val rematch = lobby.rematch(game, adama);

        assertEquals(List.of(adama), rematch.players().stream().map(Participant::userId).toList());
    }

    // a rematch locks its players in one order while another game's start writes rows that name them in another
    @Test
    void theLockOnAUserHoldsOffAnotherGameOfHisButNoRowThatNamesHim() {
        val tigh = createUser("Tigh");
        val game = lobby.host(createUser("Adama"), "Galactica").id();

        new TransactionTemplate(transactions).executeWithoutResult(ignored -> {
            limit.requireRoom(tigh);

            meanwhile(() -> seats.take(game, 2, tigh));
            assertThrows(DataAccessException.class, () -> meanwhile(() -> limit.hasRoom(tigh)));
        });

        assertEquals(List.of(tigh), seats.history(game).stream().map(Seats.SeatHolder::userId).toList());
    }

    // in a transaction beside the open one, which fails rather than wait for its locks
    private void meanwhile(Runnable work) {
        val beside = new TransactionTemplate(transactions);
        beside.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        beside.executeWithoutResult(ignored -> {
            jdbc.sql("SET LOCAL lock_timeout = '500ms'").update();
            work.run();
        });
    }

    private List<UUID> host(UUID userId, int games) {
        val hosted = new ArrayList<UUID>();
        for (int i = 0; i < games; i++) {
            hosted.add(lobby.host(userId, "Game " + i).id());
        }
        return hosted;
    }

    private static void assertConflict(Runnable call) {
        val refused = assertThrows(ResponseStatusException.class, call::run);
        assertEquals(HttpStatus.CONFLICT, refused.getStatusCode());
    }
}
