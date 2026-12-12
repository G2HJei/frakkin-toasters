package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.state.Game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;

// The Ionian Nebula is a start parameter like the other objectives: GameStarted journals it (rule A3.6.2).
class IonianSetupTest {

    @Test
    void anIonianGameJournalsItsObjective() {
        val engine = GameEngine.start(4, 11L, IONIAN_NEBULA);

        assertEquals(new GameStarted(4, IONIAN_NEBULA), engine.journal().facts().getFirst());
        assertEquals(IONIAN_NEBULA, engine.view().objective());
        val restored = GameEngine.restore(engine.journal());
        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IONIAN_NEBULA, restored.view().objective());
    }
}
