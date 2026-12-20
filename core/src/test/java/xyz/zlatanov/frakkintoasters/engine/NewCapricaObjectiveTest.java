package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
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
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.NEW_CAPRICA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;

/**
 * The New Caprica Objective Card is a start parameter, which GameStarted journals (rule A2.3.1: the Sleeper Agent phase
 * at 4 distance, the New Caprica phase at 7). Until new-caprica-plan.md builds its rules, a New Caprica game plays
 * Kobol's: its final jump comes after 8 distance. The Destination deck is stacked so that the first 4 jumps offer known
 * cards: 3, 2, 2 and 1 distance, as in {@link JumpAndKobolTest}. William Adama, player 2, is the Admiral.
 */
class NewCapricaObjectiveTest {

    private static final int ADMIRAL = 2;

    private static final List<List<DestinationCard>> FOUR_JUMPS = List.of(List.of(DESOLATE_MOON, GAS_GIANT),
            List.of(BARREN_PLANET, ALGAE_PLANET), List.of(DEEP_SPACE, DYING_STAR), List.of(ALGAE_PLANET, GAS_GIANT));

    private GameEngine engine;

    @Test
    void aNewCapricaGameStartsWithItsObjective() {
        engine = GameEngine.start(4, 11L, NEW_CAPRICA);

        assertEquals(new GameStarted(4, NEW_CAPRICA), engine.journal().facts().getFirst());
        assertEquals(NEW_CAPRICA, engine.view().objective());
        assertEquals(4, NEW_CAPRICA.sleeperAgentDistance());
        assertEquals(7, NEW_CAPRICA.newCapricaDistance());
        assertRestoresTheSameGame();
        assertEquals(NEW_CAPRICA, GameEngine.restore(engine.journal()).view().objective());
    }

    // Its setup (rule A3.6.1) adds nothing yet: the same seed deals what a Kobol game deals.
    @Test
    void itStartsAsAKobolGameDoes() {
        val newCaprica = GameEngine.start(4, 11L, NEW_CAPRICA).journal().facts();
        val kobol = GameEngine.start(4, 11L, KOBOL).journal().facts();

        assertEquals(kobol.subList(1, kobol.size()), newCaprica.subList(1, newCaprica.size()));
    }

    @Test
    void theJumpAfterEightDistanceEndsTheGame() {
        start();

        for (val pair : FOUR_JUMPS) {
            play(engine -> engine.choose(ADMIRAL, destination(pair.get(0), pair.get(1))));
        }

        assertEquals(8, engine.view().distanceTraveled());
        assertEquals(new EngineStatus.Finished(Team.HUMANS), engine.status(1));
        assertEquals(List.of(1, 2, 3, 4), engine.view().winners());
    }

    private void start() {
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
                all(Collections.nCopies(5, single(new JumpingTheFleetEvent())).toArray(Followup[]::new)));
        engine = new GameEngine(4, Randomness.seeded(42), NEW_CAPRICA, new ScriptEvent(script));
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
