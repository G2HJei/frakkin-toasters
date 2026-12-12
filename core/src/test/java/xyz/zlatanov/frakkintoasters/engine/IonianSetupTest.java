package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TraumaFact;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.BASESTAR_DAMAGE;

// The Ionian Nebula is a start parameter like the other objectives: GameStarted journals it (rule A3.6.2). Its setup
// fills the trauma pool, puts a token face down on "Sickbay" and the "Brig" (rule A3.6.4), and each player draws 3
// tokens before the first turn, then the first three allies are dealt (rule A3.10).
class IonianSetupTest {

    @Test
    void anIonianGameJournalsItsObjective() {
        val engine = GameEngine.start(4, 11L, IONIAN_NEBULA);

        assertEquals(new GameStarted(4, IONIAN_NEBULA), engine.journal().facts().getFirst());
        assertEquals(IONIAN_NEBULA, engine.view().objective());
        assertRestoresTheSameGame(engine);
        assertEquals(IONIAN_NEBULA, GameEngine.restore(engine.journal()).view().objective());
    }

    @Test
    void eachPlayerStartsWithThreeTokensAndNoDisaster() {
        for (val seed : new long[]{11L, 12L, 13L, 14L, 15L}) {
            val engine = GameEngine.start(5, seed, IONIAN_NEBULA);
            assertEquals(new TraumaFact.PoolFilled(18, 18, 2), engine.journal().facts().stream()
                    .filter(TraumaFact.PoolFilled.class::isInstance).findFirst().orElseThrow());
            assertNotNull(engine.view().trauma().on(SICKBAY));
            assertNotNull(engine.view().trauma().on(BRIG));

            playToTheFirstTurn(engine, seed);

            for (val player : engine.view().players()) {
                assertEquals(3, player.trauma().size(), "player " + player.number() + ", seed " + seed);
                assertFalse(player.trauma().contains(TraumaToken.DISASTER), "seed " + seed);
            }
            assertEquals(38 - 2 - 3 * 5 - 3, engine.view().trauma().poolSize()); // and one on each of the 3 allies
            assertRestoresTheSameGame(engine);
        }
    }

    // the alternate tokens in place of the core four (rule A3.1); Kobol keeps the four
    @Test
    void theBasestarDamageDeckHoldsTheAlternateTokens() {
        val ionian = GameEngine.start(4, 11L, IONIAN_NEBULA).view().decks().<BasestarDamage>deck(BASESTAR_DAMAGE).cards();
        val kobol = GameEngine.start(4, 11L, KOBOL).view().decks().<BasestarDamage>deck(BASESTAR_DAMAGE).cards();

        assertEquals(Set.of(BasestarDamage.values()), Set.copyOf(ionian));
        assertEquals(6, ionian.size());
        assertEquals(Set.copyOf(BasestarDamage.CORE), Set.copyOf(kobol));
        assertEquals(4, kobol.size());
    }

    @Test
    void aKobolGameHasNoTrauma() {
        val engine = GameEngine.start(4, 11L, KOBOL);
        playToTheFirstTurn(engine, 11L);

        assertEquals(0, engine.view().trauma().poolSize());
        assertTrue(engine.view().trauma().onLocations().isEmpty());
        assertTrue(engine.view().players().stream().allMatch(player -> player.trauma().isEmpty()));
        assertTrue(engine.journal().facts().stream().noneMatch(TraumaFact.class::isInstance));
    }

    private static void playToTheFirstTurn(GameEngine engine, long seed) {
        val random = new Random(seed);
        while (engine.view().turn().number() == 0) {
            switch (engine.pendingInput().orElseThrow()) {
                case AwaitingDecision(var decision) -> engine.submit(decision.playerNumber(),
                        AnswerFinder.find(engine.view(), decision, random, finding -> {}).orElseThrow());
                case AwaitingChoice choice -> engine.choose(choice.player(), choice.options().iterator().next());
                case AwaitingDecisions(var decisions) -> engine.submit(decisions.getFirst().playerNumber(),
                        AnswerFinder.find(engine.view(), decisions.getFirst(), random, finding -> {}).orElseThrow());
                default -> fail("Waiting for " + engine.pendingInput() + " during the setup");
            }
        }
    }

    private static void assertRestoresTheSameGame(GameEngine engine) {
        val restored = GameEngine.restore(engine.journal());
        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
    }
}
