package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;

/**
 * The Ionian Nebula's next jump after 8 distance draws no Destination Card: the End Game decides (rules 15.4.2, 16.1).
 * The Destination deck is stacked so that the first 4 jumps offer known cards: 3, 2, 2 and 1 distance, as in
 * {@link JumpAndKobolTest}; the fourth begins the Crossroads phase, which has no card or token here. William Adama,
 * player 2, is the Admiral.
 */
class IonianEndGameTest {

    private static final int ADMIRAL = 2;

    private static final List<List<DestinationCard>> FOUR_JUMPS = List.of(List.of(DESOLATE_MOON, GAS_GIANT),
            List.of(BARREN_PLANET, ALGAE_PLANET), List.of(DEEP_SPACE, DYING_STAR), List.of(ALGAE_PLANET, GAS_GIANT));

    private GameEngine engine;

    @Test
    void theJumpAfterEightDistanceEndsTheGame() {
        start(Followup.NONE, 5);

        for (val pair : FOUR_JUMPS) {
            play(engine -> engine.choose(ADMIRAL, destination(pair.get(0), pair.get(1))));
        }

        assertEquals(8, engine.view().distanceTraveled());
        assertEquals(new EngineStatus.Finished(Team.HUMANS), engine.status(1));
    }

    // An eliminated player has lost, whatever his side (rule 16.4).
    @Test
    void anEliminatedHumanIsNotAmongTheWinners() {
        start(single(new EliminatePlayerEvent(4)), 5);

        for (val pair : FOUR_JUMPS) {
            play(engine -> engine.choose(ADMIRAL, destination(pair.get(0), pair.get(1))));
        }

        assertEquals(new EngineStatus.Finished(Team.HUMANS), engine.status(1));
        assertEquals(List.of(1, 2, 3), engine.view().winners());
    }

    private void start(Followup beforeTheJumps, int jumps) {
        val script = all(
                all(new SelectCharacterEvent(1, LEE_ADAMA),
                        new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                        new SelectCharacterEvent(4, CHIEF_GALEN_TYROL),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new CreateDestinyDeckEvent()),
                single(new SetUpGalacticaEvent()),
                // each jump draws two cards and the one not chosen goes to the bottom
                single(new StackDeckEvent(DESTINATION, FOUR_JUMPS.stream().flatMap(List::stream).toList())),
                single(new StackDeckEvent(LOYALTY, Collections.nCopies(4, NOT_CYLON))),
                beforeTheJumps,
                all(Collections.nCopies(jumps, single(new JumpingTheFleetEvent())).toArray(Followup[]::new)));
        engine = new GameEngine(4, Randomness.seeded(42), IONIAN_NEBULA, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private static Followup destination(DestinationCard chosen, DestinationCard other) {
        return single(new ChooseDestinationEvent(ADMIRAL, chosen, List.of(other)));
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
