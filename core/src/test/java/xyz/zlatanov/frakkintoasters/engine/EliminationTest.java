package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.CrossroadsFact;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ViolentProtestEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.CrossroadsPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.PlayCrossroadsTokenEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.officials.GiveTitlesToNextInLineEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndTurnEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.VIOLENT_PROTEST;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CROSSROADS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.MUTINY;

/**
 * An eliminated player (rule 15.4.1.1) is skipped by every kind of loop over the players: the views, the turn's
 * passing, the deals, the titles' succession; his seat stays, marked. Kara "Starbuck" Thrace is player 1 and the
 * current player, William Adama player 2 and the Admiral, Laura Roslin player 3 and the President, Gaius Baltar player 4.
 */
class EliminationTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    @Test
    void theViewsLeaveHimOut() {
        start(eliminate(2), CYLONS_WIN);

        assertEquals(List.of(1, 3, 4), numbers(game().players()));
        assertEquals(List.of(1, 2, 3, 4), numbers(game().allPlayers()));
        assertEquals(List.of(1, 3, 4), numbers(FollowupUtils.playersFrom(game(), 1)));
        assertEquals(List.of(3, 4, 1), numbers(FollowupUtils.playersFrom(game(), 2)));
    }

    @Test
    void theTurnPassesOverHim() {
        start(eliminate(2), single(new EndTurnEvent()), CYLONS_WIN);

        assertEquals(3, game().turn().currentPlayerNumber());
    }

    @Test
    void anEliminatedCurrentPlayersTurnEnds() {
        start(eliminate(1), single(new EndTurnEvent()), CYLONS_WIN);

        assertEquals(2, game().turn().currentPlayerNumber());
    }

    @Test
    void hisTitlesPassPastHim() {
        start(eliminate(3), CYLONS_WIN);

        assertEquals(GAIUS_BALTAR, game().president());
    }

    @Test
    void theCrossroadsCardsAreDealtPastHim() {
        start(eliminate(2), single(new StackDeckEvent(CROSSROADS, List.of(THE_OPERA_HOUSE, PERJURY, SCANNED))),
                single(new CrossroadsPhaseEvent()), CYLONS_WIN);
        BattlePlacement.placeTheLastBasestar(engine);

        assertEquals(List.of(new CrossroadsFact.CardDealt(1, THE_OPERA_HOUSE), new CrossroadsFact.CardDealt(3, PERJURY),
                new CrossroadsFact.CardDealt(4, SCANNED)), engine.journal().facts().stream()
                .filter(CrossroadsFact.CardDealt.class::isInstance)
                .toList());
        // nobody holds trauma, so the first reveal waits for Kara's pick of the result
        assertEquals(1, ((AwaitingChoice) engine.pendingInput().orElseThrow()).player());
    }

    @Test
    void hisSeatStaysMarked() {
        start(eliminate(2), CYLONS_WIN);

        val seats = GameProjection.of(engine.view(), engine.pendingInput(), Viewer.player(1)).players();
        assertEquals(4, seats.size());
        assertTrue(seats.get(1).eliminated());
        assertNull(seats.get(1).character());
        assertEquals(WILLIAM_ADAMA, seats.get(1).eliminatedCharacter());
        assertFalse(seats.get(0).eliminated());
        assertNull(seats.get(0).eliminatedCharacter());
    }

    // He loses whatever his side, and the results mark him (rule 16.4).
    @Test
    void heIsAmongTheLosers() {
        start(eliminate(2), CYLONS_WIN);

        val report = GameReport.of(engine.journal().entries()).orElseThrow();
        assertFalse(report.winners().contains(2));
        assertEquals(List.of(false, true, false, false), report.players().stream().map(GameReport.PlayerReport::eliminated).toList());
    }

    // The last human gives his titles to nobody, and the cards that name the President still find him.
    @Test
    void theLastHumanStaysPresident() {
        start(eliminate(1), eliminate(2), eliminate(4), single(new GiveTitlesToNextInLineEvent(3)),
                single(new StackDeckEvent(MUTINY, List.of(VIOLENT_PROTEST))), single(new DrawMutinyCardEvent(3)),
                single(new ViolentProtestEvent(3)), CYLONS_WIN);

        assertEquals(LAURA_ROSLIN, game().president());
        assertEquals(LAURA_ROSLIN, game().admiral());
        assertEquals(LAURA_ROSLIN, game().cag());
        assertEquals(Optional.of(SICKBAY), game().locate(LAURA_ROSLIN));
    }

    // The Trial can come in the middle of an effect, whose events for him are left (rule 15.4.1.1).
    @Test
    void hisQueuedEventsDoNothing() {
        start(eliminate(2), single(new DrawMutinyCardEvent(2)), CYLONS_WIN);

        assertTrue(game().outcome().isPresent());
        assertEquals(0, game().player(2).mutinyCards().size());
    }

    @Test
    void hisQueuedDecisionsAreSkipped() {
        start(eliminate(2), single(new PlayerDecisionEvent<>(2, MoveEvent.class)), CYLONS_WIN);

        assertTrue(game().outcome().isPresent());
    }

    @Test
    void aSetOfDecisionsAsksTheOthers() {
        val left = new PlayerDecisionEvent<>(3, PlayCrossroadsTokenEvent.class);
        start(eliminate(2), FollowupUtils.simultaneous(List.of(new PlayerDecisionEvent<>(2, PlayCrossroadsTokenEvent.class), left)),
                CYLONS_WIN);

        assertEquals(Optional.of(new AwaitingDecisions(List.of(left))), engine.pendingInput());
    }

    // "Emotionally Fragile" isn't offered for the morale her own elimination cost.
    @Test
    void anEliminatedDeesMoraleLossOffersNothing() {
        start(ANASTASIA_DEE_DUALLA, single(new LoseResourceEvent(MORALE, 7)), eliminate(2), CYLONS_WIN);

        assertEquals(2, game().boards().galactica().morale());
        assertTrue(game().outcome().isPresent());
    }

    private static Followup eliminate(int playerNumber) {
        return single(new EliminatePlayerEvent(playerNumber));
    }

    private static List<Integer> numbers(List<? extends PlayerView> players) {
        return players.stream().map(PlayerView::number).toList();
    }

    private void start(Followup... steps) {
        start(WILLIAM_ADAMA, steps);
    }

    // Player 2's character; Gaius Baltar gives way to William Adama when another one is player 2's.
    private void start(Character second, Followup... steps) {
        val script = all(
                all(all(new SelectCharacterEvent(1, KARA_STARBUCK_THRACE),
                        new SelectCharacterEvent(2, second),
                        new SelectCharacterEvent(3, LAURA_ROSLIN),
                        new SelectCharacterEvent(4, second == WILLIAM_ADAMA ? GAIUS_BALTAR : WILLIAM_ADAMA),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new CreateDestinyDeckEvent()),
                        single(new SetUpGalacticaEvent())),
                all(steps));
        engine = new GameEngine(4, Randomness.seeded(42), IONIAN_NEBULA, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IntStream.rangeClosed(1, 4).mapToObj(engine::status).toList(),
                IntStream.rangeClosed(1, 4).mapToObj(restored::status).toList());
    }
}
