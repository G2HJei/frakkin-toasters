package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.history.PlayerHistory;
import xyz.zlatanov.frakkintoasters.backend.history.SiteHistory;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpGalacticaEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

/**
 * The lists of the games show an eliminated player by the last character he played, while the game runs and once it is
 * over, though he has none any more.
 */
class EliminatedSeatsTest extends BackendTest {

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
    SiteHistory   site;

    @Test
    void theListsKeepTheLastCharacterOfAnEliminatedPlayer() {
        val users = List.of(createUser("Starbuck"), createUser("Adama"), createUser("Roslin"));
        val game = lobby.host(users.getFirst(), "The Trial").id();
        users.subList(1, 3).forEach(user -> lobby.join(game, user, Role.PLAYER));
        for (int seat = 1; seat <= 3; seat++) {
            seats.take(game, seat, users.get(seat - 1));
        }
        bundles.playerCount(game, 3);
        sessions.start(game, eliminatesTheSecond());

        val adama = users.get(1);
        val ongoing = history.ongoing(adama).getFirst();
        assertEquals(WILLIAM_ADAMA, ongoing.character());
        assertTrue(ongoing.eliminated());
        val listed = mine(adama, game);
        assertEquals(WILLIAM_ADAMA, listed.character());
        assertTrue(listed.eliminated());
        assertEquals(KARA_STARBUCK_THRACE, mine(users.getFirst(), game).character());
        assertFalse(mine(users.getFirst(), game).eliminated());

        val token = sessions.status(game, Viewer.player(1)).token();
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1), token, codec.writeEvent(new NoOpEvent(1))));

        val finished = history.finished(adama, 1).getFirst();
        assertEquals(WILLIAM_ADAMA, finished.character());
        assertTrue(finished.eliminated());
        assertEquals(false, finished.won());
        assertFalse(history.finished(users.getFirst(), 1).getFirst().eliminated());
        val last = site.lastGame().orElseThrow();
        assertEquals(game, last.id());
        assertEquals(List.of(KARA_STARBUCK_THRACE, WILLIAM_ADAMA, LAURA_ROSLIN), last.seats().stream().map(SiteHistory.Seat::character).toList());
        assertEquals(List.of(false, true, false), last.seats().stream().map(SiteHistory.Seat::eliminated).toList());
    }

    static GameEngine eliminatesTheSecond() {
        return TestEngines.start(3, 1L, IONIAN_NEBULA, new ScriptEvent(all(
                single(new SelectCharacterEvent(1, KARA_STARBUCK_THRACE)),
                single(new SelectCharacterEvent(2, WILLIAM_ADAMA)),
                single(new SelectCharacterEvent(3, LAURA_ROSLIN)),
                single(new SetUpGalacticaEvent()),
                single(new EliminatePlayerEvent(2)),
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)),
                single(new CylonsWinEvent()))));
    }

    private Lobby.GameSummary mine(UUID user, UUID game) {
        return lobby.games(user).mine().stream().filter(summary -> summary.id().equals(game)).findFirst().orElseThrow();
    }
}
