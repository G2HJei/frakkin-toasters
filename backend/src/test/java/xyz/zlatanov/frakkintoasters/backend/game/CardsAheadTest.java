package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Reason;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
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
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.LAUNCH_SCOUT;

// Player 1 acts at the "Admiral's Quarters" on Kara Thrace, and the players put their cards into its check from player 2
// on: player 3 chooses his while player 2 decides.
@RecordApplicationEvents
class CardsAheadTest extends BackendTest {

    private static final SkillCard ORDER = new SkillCard(2, EXECUTIVE_ORDER);
    private static final SkillCard SCOUT = new SkillCard(3, LAUNCH_SCOUT);

    @Autowired
    GameSessions sessions;
    @Autowired
    GameBundles  bundles;
    @Autowired
    Participants participants;
    @Autowired
    PassSettings settings;
    @Autowired
    JournalCodec codec;
    @Autowired
    ApplicationEvents events;

    private UUID third;
    private UUID game;

    @BeforeEach
    void startTheCheck() {
        val host = createUser("host");
        third = createUser("third");
        game = bundles.create("test", host);
        participants.add(game, host, 1);
        participants.add(game, createUser("second"), 2);
        participants.add(game, third, 3);
        sessions.start(game, script());

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1), token(1),
                codec.writeEvent(new AdmiralsQuartersEvent(1, 3))));
        assertEquals(Optional.of(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class))),
                engine().pendingInput());
    }

    // Only he sees them, and the engine puts them in as it reaches him.
    @Test
    void theCardsGoInAsTheEngineReachesHim() {
        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, SCOUT)));

        assertEquals(List.of(SCOUT), game(Viewer.player(3)).cardsAhead().cards());
        assertEquals(List.of(), game(Viewer.player(1)).cardsAhead().cards());
        assertNull(game(Viewer.player(2)).cardsAhead());
        assertNull(game(Viewer.observer()).cardsAhead());

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2), token(2), cardsInto(2, ORDER)));

        assertEquals(Optional.of(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayCardsIntoSkillCheckEvent.class))),
                engine().pendingInput());
        assertEquals(List.of(), engine().view().player(3).skillCards().cards());
        assertNull(game(Viewer.player(3)).cardsAhead());
    }

    // Judged as his answer: not a card he doesn't hold, nor an observer's. No event takes them back.
    @Test
    void theyAreJudgedAndTakenBack() {
        val notHeld = (Rejected) sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, ORDER));
        val observer = (Rejected) sessions.chooseCardsAhead(game, Viewer.observer(), third, cardsInto(3, SCOUT));
        assertEquals(List.of(Reason.INVALID, Reason.INVALID), List.of(notHeld.reason(), observer.reason()));

        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, SCOUT)));
        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, null));

        assertEquals(List.of(), game(Viewer.player(3)).cardsAhead().cards());
    }

    // A "Pass once" of the cards into a check is stored used up with its pass, so a restore doesn't give it back.
    @Test
    void aPassOnceIsStoredUsedUp() {
        val passOnce = new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE));
        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(3), passOnce));
        assertEquals(Optional.of(passOnce), settings.of(game, third));

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2), token(2), cardsInto(2, ORDER)));

        assertEquals(Optional.of(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayCardsIntoSkillCheckEvent.class))),
                engine().pendingInput());
        assertEquals(List.of(SCOUT), engine().view().player(3).skillCards().cards());
        assertEquals(Optional.of(PassModes.NONE), settings.of(game, third));
        sessions.evict(game);
        assertEquals(PassModes.NONE, engine().passModes(3));
    }

    // A sandbox's one row is every seat's, and loses the "Pass once" a seat used up.
    @Test
    void aPassOnceOfASandboxIsStoredUsedUp() {
        val host = createUser("sandbox");
        val sandbox = bundles.createSandbox("sandbox", host);
        participants.add(sandbox, host, null);
        sessions.start(sandbox, script());
        assertInstanceOf(Accepted.class, sessions.submit(sandbox, Viewer.sandbox(),
                sessions.status(sandbox, Viewer.sandbox()).token(), codec.writeEvent(new AdmiralsQuartersEvent(1, 3))));
        val passOnce = new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE));

        assertInstanceOf(Accepted.class, sessions.changePassModes(sandbox, Viewer.sandbox(), passOnce));

        val engine = sessions.cached(sandbox).orElseThrow().engine();
        assertEquals(List.of(PassModes.NONE, PassModes.NONE, PassModes.NONE),
                List.of(engine.passModes(1), engine.passModes(2), engine.passModes(3)));
        assertEquals(Optional.of(PassModes.NONE), settings.of(sandbox, host));
    }

    // The "Pass once" of the cards into a check that they drop is stored, as a pass stores the one it used up.
    @Test
    void theyDropAPassOnceOfTheCardsIntoTheCheck() {
        val passOnce = new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE));
        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(3), passOnce));

        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, SCOUT)));

        assertEquals(Optional.of(PassModes.NONE), settings.of(game, third));
    }

    // Player 1 puts his cards in last: both who wait may choose ahead, but not one who passes this check anyway, nor one
    // who chose his cards.
    @Test
    void theGameNamesTheSeatsThatMayChooseAhead() {
        assertEquals(List.of(1, 3), advanced().ahead());
        assertEquals(List.of(2), advanced().asked());

        val passOnce = new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE));
        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(3), passOnce));
        assertEquals(List.of(1), advanced().ahead());
        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, null));
        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(3), PassModes.NONE));
        assertEquals(List.of(1, 3), advanced().ahead());
        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, SCOUT)));
        assertEquals(List.of(1), advanced().ahead());

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2), token(2), cardsInto(2, ORDER)));
        assertEquals(List.of(1), advanced().asked());
        assertEquals(List.of(), advanced().ahead());
    }

    private GameAdvanced advanced() {
        return events.stream(GameAdvanced.class).filter(one -> one.gameBundleId().equals(game)).toList().getLast();
    }

    // The game's last move is the last play: choosing cards ahead and taking them back are none.
    @Test
    void choosingAheadIsNoMoveOfTheGame() {
        val moved = anHourSinceTheLastMove();

        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, SCOUT)));
        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, null));
        assertEquals(moved, bundles.find(game).orElseThrow().updatedAt());

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2), token(2), cardsInto(2, ORDER)));
        assertTrue(bundles.find(game).orElseThrow().updatedAt().isAfter(moved));
    }

    private Instant anHourSinceTheLastMove() {
        jdbc.sql("UPDATE game_bundle SET updated_at = updated_at - INTERVAL '1 hour' WHERE id = :game").param("game", game).update();
        return bundles.find(game).orElseThrow().updatedAt();
    }

    // no move of the game, but a sign that he is there
    @Test
    void choosingAheadClearsThatHeWasTold() {
        tellEveryone();

        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, SCOUT)));

        assertEquals(List.of(1, 2), told());
    }

    // A setting is no move, but a "Pass once" leaves player 3 nothing to choose, and answers for player 2. Then player 1,
    // who could choose his cards ahead, is asked for them: another wait.
    @Test
    void aPassOnceOfTheCheckClearsThatHeWasTold() {
        val passOnce = new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE));
        tellEveryone();

        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(3), PassModes.RECOMMENDED));
        assertEquals(List.of(1, 2, 3), told());

        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(3), passOnce));
        assertEquals(List.of(1, 2), told());
        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(2), passOnce));
        assertEquals(List.of(), told());
    }

    private void tellEveryone() {
        jdbc.sql("UPDATE participant SET notified_to_move = true, notified_ahead = true WHERE game_bundle_id = :game")
                .param("game", game).update();
    }

    private List<Integer> told() {
        return jdbc.sql("""
                        SELECT player_number FROM participant
                        WHERE game_bundle_id = :game AND (notified_to_move OR notified_ahead) ORDER BY player_number""")
                .param("game", game).query(Integer.class).list();
    }

    // A seat that changes hands loses the cards its last holder chose.
    @Test
    void aSeatThatChangesHandsLosesThem() {
        assertInstanceOf(Accepted.class, sessions.chooseCardsAhead(game, Viewer.player(3), third, cardsInto(3, SCOUT)));

        participants.seat(game, third, null);
        sessions.seatsChanged(game);

        assertEquals(List.of(), engine().cardsAhead(3).orElseThrow().cards());
    }

    private static GameEngine script() {
        return TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, GAIUS_BALTAR_ALT), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent()),
                all(new GiveSkillCardEvent(1, new SkillCard(3, EXECUTIVE_ORDER)), new GiveSkillCardEvent(2, ORDER),
                        new GiveSkillCardEvent(3, SCOUT)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                single(new CylonsWinEvent()))));
    }

    private JsonNode cardsInto(int player, SkillCard card) {
        return codec.writeEvent(new PlayCardsIntoSkillCheckEvent(player, List.of(card)));
    }

    private String token(int player) {
        return sessions.status(game, Viewer.player(player)).token();
    }

    private GameProjection game(Viewer viewer) {
        return sessions.status(game, viewer).game();
    }

    private GameEngine engine() {
        sessions.status(game, Viewer.observer());
        return sessions.cached(game).orElseThrow().engine();
    }
}
