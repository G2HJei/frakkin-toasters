package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TraumaFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetLocationTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ReceiveSkillsStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.drawExactly;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.*;

/**
 * The trauma tokens (rule 4.5): draws, disasters, the token on "Sickbay" and the "Brig" (rule 8.2.1), and what an
 * execution does with them (rule 7.6). The pool holds what the test put in it. Kara "Starbuck" Thrace is player 1 and
 * the current player, William Adama player 2, Laura Roslin player 3.
 */
class TraumaTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    // His tokens are his to see; the others count them. The game goes on, as an ended one shows everything.
    @Test
    void aDrawShowsItsTokensOnlyToItsHolder() {
        start(all(setUp(), pool(2, 0, 0), draw(1, 2), single(new ReceiveSkillsStepEvent())));

        assertEquals(List.of(BENEVOLENT, BENEVOLENT), game().player(1).trauma());
        assertEquals(0, game().trauma().poolSize());
        val ownView = trauma(Viewer.player(1), 1);
        assertEquals(List.of(BENEVOLENT, BENEVOLENT), ownView.cards());
        val othersView = trauma(Viewer.player(2), 1);
        assertEquals(2, othersView.count());
        assertNull(othersView.cards());
    }

    @Test
    void anEmptyPoolEndsTheDraw() {
        start(all(setUp(), pool(0, 1, 0), draw(1, 3), CYLONS_WIN));

        assertEquals(List.of(ANTAGONISTIC), game().player(1).trauma());
    }

    // A human who draws one is executed: he discards his tokens with the rest, and the disaster goes back into the pool.
    // The new character draws 3, a disaster set aside and back into the pool after (choices.md). At setup a new
    // character keeps the types even, so Doc Cottle, of the support type, replaces her.
    @Test
    void aHumanWhoDrawsADisasterIsExecuted() {
        start(all(setUp(), pool(1, 0, 0), draw(1, 1), pool(0, 0, 1), draw(1, 2), CYLONS_WIN));

        assertTrue(engine.journal().facts().contains(new TraumaFact.TokenRevealed(1, DISASTER)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class)));
        assertEquals(List.of(), game().player(1).trauma());
        assertEquals(Map.of(BENEVOLENT, 1, ANTAGONISTIC, 0, DISASTER, 1), game().trauma().pool());

        play(engine -> engine.submit(1, new SelectCharacterEvent(1, SHERMAN_DOC_COTTLE)));

        assertEquals(List.of(BENEVOLENT), game().player(1).trauma());
        assertEquals(Map.of(BENEVOLENT, 0, ANTAGONISTIC, 0, DISASTER, 1), game().trauma().pool());
    }

    // A Cylon draws 2 more instead, the disaster set aside until his draw is over.
    @Test
    void aCylonWhoDrawsADisasterDrawsTwoMore() {
        var disasterFirst = 0;
        for (long seed = 1; seed <= 12; seed++) {
            start(seed, all(setUp(), deal(1), single(new ActionStepEvent()), pool(0, 2, 1), draw(1, 1), CYLONS_WIN));
            act(1);
            play(engine -> engine.submit(1, new RevealCylonEvent(1, CYLON_SEND_TO_BRIG)));
            if (engine.pendingInput().orElseThrow() instanceof PendingInput.AwaitingChoice choice) {
                play(engine -> engine.choose(1, choice.options().iterator().next()));
            }

            assertTrue(game().player(1).isRevealedCylon());
            val revealed = engine.journal().facts().contains(new TraumaFact.TokenRevealed(1, DISASTER));
            assertEquals(revealed ? List.of(ANTAGONISTIC, ANTAGONISTIC) : List.of(ANTAGONISTIC),
                    game().player(1).trauma(), "seed " + seed);
            assertEquals(1, game().trauma().pool().get(DISASTER));
            disasterFirst += revealed ? 1 : 0;
        }
        assertTrue(disasterFirst > 0, "no seed drew the disaster first");
    }

    // She takes the token on "Sickbay" before her Skill Card, and another from the pool takes its place unseen.
    @Test
    void aTurnStartedInSickbayTakesItsToken() {
        start(all(setUp(), at(SICKBAY), pool(0, 1, 0), onLocation(SICKBAY, ANTAGONISTIC), pool(1, 0, 0),
                single(new ReceiveSkillsStepEvent()), CYLONS_WIN));

        assertEquals(List.of(ANTAGONISTIC), game().player(1).trauma());
        assertEquals(BENEVOLENT, game().trauma().on(SICKBAY));
        assertEquals(0, game().trauma().poolSize());
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, DrawSkillCardsEvent.class, drawExactly(1))));
        val locations = GameProjection.of(engine.view(), engine.pendingInput(), Viewer.player(1)).ionianNebula()
                .locationTrauma();
        assertTrue(locations.stream().allMatch(location -> location.token() == null), locations.toString());
    }

    // A disaster on the "Brig" executes her before she draws, and her turn ends.
    @Test
    void aDisasterOnTheBrigExecutesBeforeTheDraw() {
        start(all(setUp(), at(BRIG), pool(0, 0, 1), onLocation(BRIG, DISASTER), single(new ReceiveSkillsStepEvent()),
                CYLONS_WIN));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class)));
        assertTrue(game().turn().endedEarly());
        assertNull(game().trauma().on(BRIG)); // the pool was empty
        assertEquals(1, game().trauma().pool().get(DISASTER));
    }

    private static Followup setUp() {
        return all(
                new SelectCharacterEvent(1, KARA_STARBUCK_THRACE),
                new SelectCharacterEvent(2, WILLIAM_ADAMA),
                new SelectCharacterEvent(3, LAURA_ROSLIN),
                new MoveCharacterEvent(KARA_STARBUCK_THRACE, HANGAR_DECK),
                new MoveCharacterEvent(WILLIAM_ADAMA, COMMAND),
                new MoveCharacterEvent(LAURA_ROSLIN, PRESIDENTS_OFFICE));
    }

    private static Followup pool(int benevolent, int antagonistic, int disaster) {
        return single(new FillTraumaPoolEvent(benevolent, antagonistic, disaster));
    }

    private static Followup draw(int playerNumber, int count) {
        return single(new DrawTraumaEvent(playerNumber, count));
    }

    private static Followup at(Location location) {
        return single(new MoveCharacterEvent(KARA_STARBUCK_THRACE, location));
    }

    private static Followup onLocation(Location location, TraumaToken token) {
        return single(new SetLocationTraumaEvent(location, token));
    }

    private static Followup deal(int playerNumber) {
        return all(new StackDeckEvent(LOYALTY, List.of(CYLON_SEND_TO_BRIG)),
                new DealLoyaltyCardsEvent(playerNumber, 1, false));
    }

    private GameProjection.HiddenCards<TraumaToken> trauma(Viewer viewer, int playerNumber) {
        return GameProjection.of(engine.view(), engine.pendingInput(), viewer).players().get(playerNumber - 1).trauma();
    }

    private void start(Followup script) {
        start(42, script);
    }

    private void start(long seed, Followup script) {
        engine = new GameEngine(3, Randomness.seeded(seed), IONIAN_NEBULA, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void act(int player) {
        val choice = (PendingInput.AwaitingChoice) engine.pendingInput().orElseThrow();
        val option = single(new PlayerDecisionEvent<>(player, ActionEvent.class));
        assertTrue(choice.options().contains(option), choice.options().toString());
        play(engine -> engine.choose(player, option));
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(statuses(engine), statuses(restored));
    }

    private static List<EngineStatus> statuses(GameEngine engine) {
        return IntStream.rangeClosed(1, 3).mapToObj(engine::status).toList();
    }
}
