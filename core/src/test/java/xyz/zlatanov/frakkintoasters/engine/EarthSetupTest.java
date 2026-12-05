package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DeckShuffled;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.EARTH;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.MISSION;

// The objective is a start parameter: GameStarted journals it, and the Earth setup (rule A3.6.3) shuffles the Mission
// deck. A Kobol game has none.
class EarthSetupTest {

    @Test
    void anEarthGameStartsWithTheMissionDeck() {
        val engine = GameEngine.start(4, 11L, EARTH);

        assertEquals(new GameStarted(4, EARTH), engine.journal().facts().getFirst());
        assertEquals(EARTH, engine.view().objective());
        val missions = engine.view().decks().deck(MISSION);
        assertEquals(Set.of(MissionCard.values()), Set.copyOf(missions.cards()));
        assertEquals(MissionCard.values().length, missions.size());
        assertRestoresTheSameGame(engine);
    }

    @Test
    void aKobolGameHasNoMissionDeck() {
        val engine = GameEngine.start(4, 11L);

        assertEquals(new GameStarted(4, KOBOL), engine.journal().facts().getFirst());
        assertTrue(engine.view().decks().deck(MISSION).isEmpty());
        assertTrue(engine.journal().facts().stream()
                .noneMatch(fact -> fact instanceof DeckShuffled shuffled && shuffled.deck() == MISSION));
    }

    private static void assertRestoresTheSameGame(GameEngine engine) {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(EARTH, restored.view().objective());
    }
}
