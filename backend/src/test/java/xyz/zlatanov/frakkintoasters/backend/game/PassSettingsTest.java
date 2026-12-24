package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Reason;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.backend.user.Users;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.AutoPassed;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

// Player 1 picks his character, then the window before a roll asks player 2, who holds "Strategic Planning", and the
// Cylons win after it.
class PassSettingsTest extends BackendTest {

    private static final String    PLANNING = PassToggles.card(STRATEGIC_PLANNING);
    private static final PassModes PASS     = new PassModes(Map.of(PLANNING, PassMode.PASS));
    private static final PassModes ONCE     = new PassModes(Map.of(PLANNING, PassMode.PASS_ONCE));

    @Autowired
    GameSessions sessions;
    @Autowired
    GameBundles  bundles;
    @Autowired
    Participants participants;
    @Autowired
    Users        users;
    @Autowired
    PassSettings settings;

    private UUID host;
    private UUID second;
    private UUID game;

    @BeforeEach
    void createGame() {
        host = createUser("host");
        second = createUser("second");
        game = bundles.create("test", host);
    }

    // The row copies the defaults when it is inserted, and a later change of the defaults leaves it alone.
    @Test
    void aParticipantStartsWithHisDefaultsAndKeepsHisOwn() {
        users.passDefaults(second, PASS);
        participants.add(game, second, 2);

        users.passDefaults(second, PassModes.NONE);

        assertEquals(Optional.of(PASS), settings.of(game, second));
        val later = bundles.create("later", host);
        participants.add(later, second, null);
        assertEquals(Optional.of(PassModes.NONE), settings.of(later, second));
    }

    // The session gives the engine the seats' toggles at the start and at a restore, and the engine passes for them.
    @Test
    void theEnginePassesForASeatsToggles() {
        seat(PASS);

        assertInstanceOf(Accepted.class, selectTheCharacter());

        assertTrue(sessions.journal(game).entries().stream().anyMatch(AutoPassed.class::isInstance));
        assertEquals(PASS, engine().passModes(2));
        sessions.evict(game);
        assertEquals(PASS, engine().passModes(2));
        assertEquals(PassModes.NONE, engine().passModes(1));
    }

    // A "Pass once" that a pass used up is stored with the pass, so a restore doesn't give it back.
    @Test
    void aPassOnceIsStoredUsedUp() {
        seat(ONCE);

        assertInstanceOf(Accepted.class, selectTheCharacter());

        assertEquals(Optional.of(PassModes.NONE), settings.of(game, second));
        sessions.evict(game);
        assertEquals(PassModes.NONE, engine().passModes(2));
    }

    // Set at the pause, the toggles pass it at once, and the row has them.
    @Test
    void aChangeAtThePausePassesIt() {
        seat(PassModes.NONE);
        assertInstanceOf(Accepted.class, selectTheCharacter());
        assertEquals(Optional.of(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class))),
                engine().pendingInput());

        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(2), PASS));

        assertTrue(engine().view().outcome().isPresent());
        assertEquals(Optional.of(PASS), settings.of(game, second));
        assertEquals(PassModes.NONE, engine().passModes(1));
    }

    // A toggle is a setting: only the pass it makes is a move. A seat's new player gets the time of one, whatever his
    // toggles.
    @Test
    void aToggleThatPassesNothingIsNoMoveOfTheGame() {
        seat(PassModes.NONE);
        assertInstanceOf(Accepted.class, selectTheCharacter());
        val moved = anHourSinceTheLastMove();

        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(1), PASS));
        assertEquals(moved, bundles.find(game).orElseThrow().updatedAt());

        sessions.seatsChanged(game);
        assertTrue(bundles.find(game).orElseThrow().updatedAt().isAfter(moved));

        val again = anHourSinceTheLastMove();
        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(2), PASS));
        assertTrue(bundles.find(game).orElseThrow().updatedAt().isAfter(again));
    }

    private Instant anHourSinceTheLastMove() {
        jdbc.sql("UPDATE game_bundle SET updated_at = updated_at - INTERVAL '1 hour' WHERE id = :game").param("game", game).update();
        return bundles.find(game).orElseThrow().updatedAt();
    }

    @Test
    void anObserverHasNoToggles() {
        seat(PassModes.NONE);

        val refused = (Rejected) sessions.changePassModes(game, Viewer.observer(), PASS);

        assertEquals(Reason.INVALID, refused.reason());
    }

    // A seat that changes hands plays by its new holder's toggles, which pass the pause it waits at; one left empty
    // has none.
    @Test
    void aSeatPlaysByItsHoldersToggles() {
        seat(PassModes.NONE);
        assertInstanceOf(Accepted.class, selectTheCharacter());
        val third = createUser("third");
        users.passDefaults(third, PASS);
        participants.seat(game, second, null);
        sessions.seatsChanged(game);
        assertFalse(engine().view().outcome().isPresent());

        participants.add(game, third, 2);
        sessions.seatsChanged(game);

        assertTrue(engine().view().outcome().isPresent());
        assertEquals(Optional.of(PASS), settings.of(game, third));
    }

    // A sandbox's one row is every seat's, and loses what any seat used up.
    @Test
    void aSandboxsTogglesAreEverySeats() {
        val sandbox = bundles.createSandbox("sandbox", host);
        participants.add(sandbox, host, null);
        settings.save(sandbox, host, ONCE);
        sessions.start(sandbox, script());
        val engine = sessions.cached(sandbox).orElseThrow().engine();
        assertEquals(List.of(ONCE, ONCE, ONCE), List.of(engine.passModes(1), engine.passModes(2), engine.passModes(3)));

        val token = sessions.status(sandbox, Viewer.sandbox()).token();
        assertInstanceOf(Accepted.class, sessions.submit(sandbox, Viewer.sandbox(), token, selection()));

        assertTrue(engine.view().outcome().isPresent());
        assertEquals(List.of(PassModes.NONE, PassModes.NONE, PassModes.NONE),
                List.of(engine.passModes(1), engine.passModes(2), engine.passModes(3)));
        assertEquals(Optional.of(PassModes.NONE), settings.of(sandbox, host));
    }

    // The host at seat 1, the second user at seat 2 with these toggles of the game's, a third at seat 3.
    private void seat(PassModes second) {
        participants.add(game, host, 1);
        participants.add(game, this.second, 2);
        participants.add(game, createUser("third"), 3);
        settings.save(game, this.second, second);
        sessions.start(game, script());
    }

    private static GameEngine script() {
        return TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(2, LAURA_ROSLIN), new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                        new CreateDestinyDeckEvent()),
                single(new GiveSkillCardEvent(2, new SkillCard(3, STRATEGIC_PLANNING))),
                single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class)),
                single(new KeepTabsOnVisitorFailEvent()),
                single(new CylonsWinEvent()))));
    }

    private CommandResult selectTheCharacter() {
        return sessions.submit(game, Viewer.player(1), sessions.status(game, Viewer.player(1)).token(), selection());
    }

    private tools.jackson.databind.JsonNode selection() {
        return tools.jackson.databind.node.JsonNodeFactory.instance.objectNode()
                .put("kind", "SelectCharacterEvent")
                .put("selectedCharacter", SAUL_TIGH.name());
    }

    private GameEngine engine() {
        sessions.status(game, Viewer.observer());
        return sessions.cached(game).orElseThrow().engine();
    }
}
