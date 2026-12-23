package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.CrossroadsFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ally.DrawAllyEvent;
import xyz.zlatanov.frakkintoasters.event.ally.PlaceTraumaOnAllyEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.ChooseTrialEliminationEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.CrossroadsPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetInfiltrateEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.AddReachedDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveTraumaTokenEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PlaceAllyEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetLocationTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndTurnEvent;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.ALLY;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

/**
 * The Trial (rule 15.4.1) and the eliminations it brings (15.4.1.1). The Crossroads deck is empty, so the phase goes
 * from the battle straight to the Trial with the tokens the test gives. Kara "Starbuck" Thrace is player 1 and the
 * current player, William Adama player 2 and the Admiral, Laura Roslin player 3 and the President, Gaius Baltar player 4.
 */
class TrialTest {

    private static final TraumaToken B = BENEVOLENT;
    private static final TraumaToken A = ANTAGONISTIC;

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private static final PlayerDecisionEvent<?> ALLYS_TOKEN = new PlayerDecisionEvent<>(1, PlaceTraumaOnAllyEvent.class);
    private static final Followup.OneOf         NEXT        = (Followup.OneOf) one(new DrawMutinyCardEvent(2), new NoOpEvent(2));

    private GameEngine engine;

    // The tokens on "Sickbay" and the allies go (step 1), each shows his (step 2), the humans' benevolent ones go (step
    // 2), so do the last 2 or fewer (step 3), and Kara, with the most left, is eliminated. Her turn ends and the next
    // player's begins.
    @Test
    void theTrialEliminatesThePlayerWithTheMostTokensLeft() {
        start(all(all(new SetLocationTraumaEvent(SICKBAY, B),
                        new StackDeckEvent(ALLY, List.of(AllyCard.BILLY_KEIKEYA)), new PlaceAllyEvent(AllyCard.BILLY_KEIKEYA)), give(1, A, A, A, B),
                give(2, A, A), give(3, B, B, B), give(4, A, B)), single(new EndTurnEvent()));

        assertTrue(facts().contains(new CrossroadsFact.TrialCleared()));
        assertTrue(game().trauma().onLocations().isEmpty());
        assertTrue(game().allies().inPlay().isEmpty());
        assertTrue(game().removedComponents().contains(AllyCard.BILLY_KEIKEYA));
        val crossroads = game().crossroads();
        assertEquals(List.of(A, A, A, B), crossroads.shown().get(1));
        assertEquals(List.of(B), crossroads.trialDiscarded().get(1));
        assertEquals(List.of(A, A), crossroads.trialDiscarded().get(2));
        assertEquals(List.of(B, B, B), crossroads.trialDiscarded().get(3));
        assertEquals(List.of(B, A), crossroads.trialDiscarded().get(4));
        assertEquals(List.of(new PlayerFact.Eliminated(1)), facts(PlayerFact.Eliminated.class));
        assertTrue(game().player(1).eliminated());
        assertNull(game().player(1).character());
        assertEquals(List.of(2, 3, 4), game().players().stream().map(player -> player.number()).toList());
        assertNotEquals(KARA_STARBUCK_THRACE, game().cag());
        assertEquals(CrossroadsStep.OVER, crossroads.step());
        assertEquals(0, game().trauma().poolSize());
        assertEquals(2, game().turn().currentPlayerNumber());
    }

    // The President picks among the tied humans, also when he is one of them; his title then passes on.
    @Test
    void thePresidentPicksAmongTiedHumans() {
        start(all(give(1, A, A, A), give(3, A, A, A)), NONE);

        assertEquals(new AwaitingChoice(3, Set.of(single(new ChooseTrialEliminationEvent(3, 1)),
                single(new ChooseTrialEliminationEvent(3, 3)))), engine.pendingInput().orElseThrow());

        play(engine -> engine.choose(3, single(new ChooseTrialEliminationEvent(3, 3))));

        assertEquals(List.of(new PlayerFact.Eliminated(3)), facts(PlayerFact.Eliminated.class));
        assertEquals(GAIUS_BALTAR, game().president());
    }

    // An unrevealed Cylon counts as a human: he discards his benevolent tokens, and as he is eliminated he reveals his
    // card as an executed Cylon would, without the humans' morale loss.
    @Test
    void anUnrevealedCylonIsJudgedAsAHuman() {
        start(all(cylon(4), give(4, A, A, A, B), give(1, A, A)), NONE);

        assertEquals(List.of(B), game().crossroads().trialDiscarded().get(4));
        assertTrue(facts().contains(new PlayerFact.LoyaltyCardRevealed(4, CYLON_SEND_TO_BRIG)));
        assertEquals(List.of(new PlayerFact.Eliminated(4)), facts(PlayerFact.Eliminated.class));
    }

    // The Cylons discard their antagonistic tokens, and every tied Cylon is eliminated.
    @Test
    void tiedCylonsAreAllEliminated() {
        start(all(revealedCylon(2), revealedCylon(4), give(2, A, B, B, B), give(4, B, B, B), give(1, A, A), give(3, A)),
                NONE);

        assertEquals(List.of(A), game().crossroads().trialDiscarded().get(2));
        assertEquals(List.of(new PlayerFact.Eliminated(2), new PlayerFact.Eliminated(4)), facts(PlayerFact.Eliminated.class));
    }

    // Every tied Cylon goes, and one human, whom the President picks; in turn order from the current player.
    @Test
    void aMixedTieTakesEveryCylonAndOneHuman() {
        start(all(revealedCylon(2), revealedCylon(4), give(1, A, A, A), give(2, B, B, B), give(3, A, A, A),
                give(4, B, B, B)), NONE);

        play(engine -> engine.choose(3, single(new ChooseTrialEliminationEvent(3, 1))));

        assertEquals(List.of(new PlayerFact.Eliminated(1), new PlayerFact.Eliminated(2), new PlayerFact.Eliminated(4)),
                facts(PlayerFact.Eliminated.class));
        assertFalse(game().player(3).eliminated());
    }

    // Nobody holds a token after step 3: nobody is eliminated (choices.md).
    @Test
    void nobodyIsEliminatedWithoutTokensLeft() {
        start(all(give(1, A, A), give(2, B, B, B), give(4, A)), NONE);

        assertTrue(facts(PlayerFact.Eliminated.class).isEmpty());
        assertTrue(facts().contains(new CrossroadsFact.TokensBoxed()));
    }

    // The last human eliminated leaves no human player: the Cylons win, and the eliminated player is not among them.
    @Test
    void noHumanLeftMeansTheCylonsWin() {
        start(all(revealedCylon(2), revealedCylon(3), revealedCylon(4), give(1, A, A, A)), NONE);

        assertEquals(new EngineStatus.Finished(Team.CYLONS), engine.status(1));
        assertEquals(List.of(2, 3, 4), game().winners());
    }

    // A Cylon Leader who was Infiltrating as the phase began is judged as a human, so his benevolent tokens go.
    @Test
    void anInfiltratingCylonLeaderIsJudgedAsAHuman() {
        startWithALeader(true, give(1, B, B, B), give(2, A));

        assertTrue(facts().contains(new CrossroadsFact.PhaseStarted(List.of(1), List.of())));
        assertEquals(List.of(B, B, B), game().crossroads().trialDiscarded().get(1));
        assertTrue(facts(PlayerFact.Eliminated.class).isEmpty());
    }

    // One who wasn't is judged as a Cylon: he keeps them, and is eliminated without moving to the "Resurrection Ship".
    @Test
    void aCylonLeaderOnTheCylonsSideKeepsHisBenevolentTokens() {
        startWithALeader(false, give(1, B, B, B), give(2, A));

        assertTrue(facts().contains(new CrossroadsFact.PhaseStarted(List.of(), List.of(1))));
        assertEquals(List.of(new PlayerFact.Eliminated(1)), facts(PlayerFact.Eliminated.class));
    }

    // A setup begins the phase while Kara puts a token on an ally, and the Trial eliminates her: nobody is asked for the
    // token any more, the log says nothing of it, and an undo asks her again.
    @Test
    void anEliminatedPlayersPendingDecisionIsSkipped() {
        startAtAnAllysToken(give(1, A, A, A, B));
        val asked = engine.pendingInput();
        assertEquals(Optional.of(new AwaitingDecision(ALLYS_TOKEN)), asked);

        reachTheCrossroads();

        assertTrue(game().player(1).eliminated());
        assertEquals(Optional.of(new AwaitingChoice(2, NEXT.options())), engine.pendingInput());
        assertTrue(LiveUpdateProjection.of(engine.journal().entries(), Viewer.sandbox()).entries().stream()
                .noneMatch(entry -> entry instanceof ScopeLog log && log.event() == PlayerDecisionEvent.class));

        play(GameEngine::undo); // the basestar's area
        play(GameEngine::undo);

        assertEquals(asked, engine.pendingInput());
    }

    // She stays in the game, but the Trial took the tokens and the allies, so she has nothing to answer with.
    @Test
    void aPendingDecisionASetupLeftWithoutAnAnswerIsSkipped() {
        startAtAnAllysToken(give(1, A, B));

        reachTheCrossroads();

        assertFalse(game().player(1).eliminated());
        assertEquals(Optional.of(new AwaitingChoice(2, NEXT.options())), engine.pendingInput());
    }

    // Without a setup a decision nobody can answer is a bug, which the fuzzer finds by the game that waits.
    @Test
    void aDecisionQueuedWithoutAnAnswerStays() {
        start(NONE, single(ALLYS_TOKEN));

        assertEquals(Optional.of(new AwaitingDecision(ALLYS_TOKEN)), engine.pendingInput());
    }

    // Kara draws an ally and is asked for her token on it; Adama's choice comes next.
    private void startAtAnAllysToken(Followup tokens) {
        start(all(tokens, single(new StackDeckEvent(ALLY, List.of(AllyCard.BILLY_KEIKEYA))), single(new DrawAllyEvent(1, true)),
                NEXT), NONE);
    }

    private void reachTheCrossroads() {
        while (game().crossroads() == null) {
            val farthest = game().decks().<DestinationCard>deck(DESTINATION).cards().stream()
                    .max(Comparator.comparingInt(DestinationCard::distance))
                    .orElseThrow();
            play(engine -> engine.inject(new AddReachedDestinationEvent(farthest)));
        }
        play(BattlePlacement::placeTheLastBasestar);
    }

    private void start(Followup beforeThePhase, Followup afterThePhase) {
        val script = all(
                all(new SelectCharacterEvent(1, KARA_STARBUCK_THRACE),
                        new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, LAURA_ROSLIN),
                        new SelectCharacterEvent(4, GAIUS_BALTAR),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new CreateDestinyDeckEvent()),
                single(new SetUpGalacticaEvent()),
                single(new FillTraumaPoolEvent(12, 12, 0)),
                beforeThePhase,
                single(new CrossroadsPhaseEvent()),
                afterThePhase,
                CYLONS_WIN);
        engine = new GameEngine(4, Randomness.seeded(42), IONIAN_NEBULA, new ScriptEvent(script));
        if (game().crossroads() != null) { // unless the setup waits for something before the phase
            BattlePlacement.placeTheLastBasestar(engine);
        }
        assertRestoresTheSameGame();
    }

    // Caprica Six is player 1, Kara player 2, William Adama player 3 and Laura Roslin player 4.
    private void startWithALeader(boolean infiltrating, Followup... tokens) {
        val script = all(
                all(new SelectCharacterEvent(1, CAPRICA_SIX),
                        new SelectCharacterEvent(2, KARA_STARBUCK_THRACE),
                        new SelectCharacterEvent(3, WILLIAM_ADAMA),
                        new SelectCharacterEvent(4, LAURA_ROSLIN),
                        new MakePresidentEvent(LAURA_ROSLIN),
                        new MakeAdmiralEvent(WILLIAM_ADAMA),
                        new CreateDestinyDeckEvent()),
                single(new SetUpGalacticaEvent()),
                infiltrating
                        ? all(new MoveCharacterEvent(CAPRICA_SIX, HUMAN_FLEET), new HumanFleetInfiltrateEvent(1, COMMAND))
                        : NONE,
                single(new FillTraumaPoolEvent(12, 12, 0)),
                all(tokens),
                single(new CrossroadsPhaseEvent()),
                CYLONS_WIN);
        engine = new GameEngine(4, Randomness.seeded(42), IONIAN_NEBULA, new ScriptEvent(script));
        BattlePlacement.placeTheLastBasestar(engine);
        assertRestoresTheSameGame();
    }

    private static Followup give(int playerNumber, TraumaToken... tokens) {
        return all(Arrays.stream(tokens)
                .map(token -> single(new GiveTraumaTokenEvent(playerNumber, token)))
                .toArray(Followup[]::new));
    }

    private static Followup cylon(int playerNumber) {
        return all(new StackDeckEvent(LOYALTY, List.of(CYLON_SEND_TO_BRIG)), new DealLoyaltyCardsEvent(playerNumber, 1, false));
    }

    // Executed, he reveals his card and plays on as a Cylon (rule 7.1).
    private static Followup revealedCylon(int playerNumber) {
        return all(cylon(playerNumber), single(new ExecuteEvent(playerNumber)));
    }

    private List<Fact> facts() {
        return engine.journal().facts();
    }

    private <T extends Fact> List<T> facts(Class<T> type) {
        return facts().stream().filter(type::isInstance).map(type::cast).toList();
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IntStream.rangeClosed(1, 4).mapToObj(engine::status).toList(),
                IntStream.rangeClosed(1, 4).mapToObj(restored::status).toList());
    }
}
