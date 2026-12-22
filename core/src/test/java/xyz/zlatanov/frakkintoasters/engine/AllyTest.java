package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TraumaFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ally.DrawAllyEvent;
import xyz.zlatanov.frakkintoasters.event.ally.EncounterAllyEvent;
import xyz.zlatanov.frakkintoasters.event.ally.MoveAnywhereEvent;
import xyz.zlatanov.frakkintoasters.event.ally.PlaceTraumaOnAllyEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.DamageLocationEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PlaceAllyEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndOfMovementStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ReceiveSkillsStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.ally.AllyEncounter;
import xyz.zlatanov.frakkintoasters.state.ally.AllyInPlay;
import xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval;
import xyz.zlatanov.frakkintoasters.state.ally.AllySkip;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.ALLY;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.*;

/**
 * The allies (rules 7.5, 8.3.6, A3.10): the first three, the encounter and its outcomes, the draws and their skips, and
 * the replacements. Their results are {@code AllyCardsTest}'s. Kara "Starbuck" Thrace is player 1 and the current
 * player, William Adama player 2, Laura Roslin player 3. A test stacks the Ally deck and fills the pool itself.
 */
class AllyTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    // At setup, the allies of the chosen characters leave the game, and each of the three gets a pool token.
    @Test
    void theFirstThreeAlliesComeWithPoolTokens() {
        for (val seed : new long[]{11L, 12L, 13L, 14L, 15L}) {
            engine = GameEngine.start(5, seed, IONIAN_NEBULA);
            playToTheFirstTurn(seed);

            val allies = game().allies().inPlay();
            assertEquals(3, allies.size(), "seed " + seed);
            val chosen = game().players().stream().map(player -> player.character()).toList();
            for (val ally : allies) {
                assertNotNull(ally.token(), "seed " + seed);
                assertNull(ally.placedBy());
                assertTrue(ally.card().characters().stream().noneMatch(chosen::contains), ally + ", seed " + seed);
            }
            assertEquals(38 - 2 - 3 * 5 - 3, game().trauma().poolSize());
            facts(AllyFact.AllySkipped.class).forEach(skipped -> {
                assertEquals(AllySkip.CHARACTER_IN_PLAY, skipped.reason());
                assertTrue(game().removedComponents().contains(skipped.card()));
            });
            assertRestoresTheSameGame(5);
        }
    }

    @Test
    void aKobolGameHasNoAllies() {
        engine = GameEngine.start(4, 11L, KOBOL);
        playToTheFirstTurn(11L);

        assertTrue(game().allies().inPlay().isEmpty());
        assertTrue(game().decks().deck(ALLY).isEmpty());
        assertTrue(engine.journal().facts().stream().noneMatch(AllyFact.class::isInstance));
    }

    // The upper result, then the next ally that fits: William Adama's is out, as player 2 has him. Kara puts one of her
    // tokens on it, which only she sees.
    @Test
    void aBenevolentTokenResolvesTheUpperResultAndTheNextAllyGetsHerToken() {
        start(all(setUp(), stack(LOUANNE_KAT_KATRAINE, AllyCard.WILLIAM_ADAMA, BILLY_KEIKEYA), pool(1, 0, 0),
                single(new PlaceAllyEvent(LOUANNE_KAT_KATRAINE)), pool(0, 1, 0), draw(1, 1),
                single(new EndOfMovementStepEvent()), single(new ReceiveSkillsStepEvent())));

        assertTrue(facts().contains(new AllyFact.AllyEncountered(1, LOUANNE_KAT_KATRAINE, BENEVOLENT, null)));
        // the turn panel shows it to everyone until the turn ends
        assertEquals(new AllyEncounter(LOUANNE_KAT_KATRAINE, BENEVOLENT),
                GameProjection.of(engine.view(), engine.pendingInput(), Viewer.player(2)).turn().allyEncounter());
        assertEquals(3, game().player(1).skillCards().cards().stream()
                .filter(card -> card.type().color() == SkillCardColor.PILOTING).count());
        assertTrue(facts().contains(new AllyFact.AllySkipped(AllyCard.WILLIAM_ADAMA, AllySkip.CHARACTER_IN_PLAY)));
        assertEquals(1, game().trauma().pool().get(BENEVOLENT)); // back in the pool as it was revealed
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlaceTraumaOnAllyEvent.class)));

        play(engine -> engine.submit(1, new PlaceTraumaOnAllyEvent(1, BILLY_KEIKEYA, ANTAGONISTIC)));

        assertEquals(List.of(new AllyInPlay(BILLY_KEIKEYA, 1, ANTAGONISTIC, 1)), game().allies().inPlay());
        assertEquals(List.of(), game().player(1).trauma());
        assertEquals(ANTAGONISTIC, ally(Viewer.player(1), BILLY_KEIKEYA).token());
        val othersView = ally(Viewer.player(2), BILLY_KEIKEYA);
        assertNull(othersView.token());
        assertTrue(othersView.hasToken());
        assertEquals(1, othersView.placedBy());
    }

    // The revealed token is back in the pool before the lower result, which draws it. The empty deck draws nothing.
    @Test
    void anAntagonisticTokenIsBackInThePoolBeforeTheLowerResult() {
        start(all(setUp(), at(WEAPONS_CONTROL), stack(MARGARET_RACETRACK_EDMONDSON), pool(0, 1, 0),
                single(new PlaceAllyEvent(MARGARET_RACETRACK_EDMONDSON)), single(new EndOfMovementStepEvent()),
                CYLONS_WIN));

        assertTrue(facts().contains(new AllyFact.AllyRemoved(MARGARET_RACETRACK_EDMONDSON, AllyRemoval.ENCOUNTERED)));
        assertEquals(List.of(ANTAGONISTIC), game().player(1).trauma());
        assertTrue(game().allies().inPlay().isEmpty());
        assertTrue(GameProjection.of(engine.view(), engine.pendingInput(), Viewer.player(2)).ionianNebula().alliesOut()
                .contains(MARGARET_RACETRACK_EDMONDSON));
    }

    // The encounter names whose token it reveals, for the log: here Kara's own, which she put on the ally she drew.
    @Test
    void theEncounterNamesWhoPlacedTheToken() {
        start(all(setUp(), at(WEAPONS_CONTROL), stack(MARGARET_RACETRACK_EDMONDSON), pool(0, 1, 0), draw(1, 1),
                single(new DrawAllyEvent(1, true)), single(new EndOfMovementStepEvent()), CYLONS_WIN));
        play(engine -> engine.submit(1, new PlaceTraumaOnAllyEvent(1, MARGARET_RACETRACK_EDMONDSON, ANTAGONISTIC)));

        assertEquals(List.of(new AllyFact.AllyEncountered(1, MARGARET_RACETRACK_EDMONDSON, ANTAGONISTIC, 1)),
                facts(AllyFact.AllyEncountered.class));
    }

    // A disaster on an ally resolves neither result and executes nobody.
    @Test
    void aDisasterResolvesNoResult() {
        start(all(setUp(), stack(LOUANNE_KAT_KATRAINE), pool(0, 0, 1), single(new PlaceAllyEvent(LOUANNE_KAT_KATRAINE)),
                single(new EndOfMovementStepEvent()), single(new ReceiveSkillsStepEvent())));

        assertTrue(facts().contains(new AllyFact.AllyEncountered(1, LOUANNE_KAT_KATRAINE, DISASTER, null)));
        assertEquals(1, game().trauma().pool().get(DISASTER));
        assertTrue(game().player(1).skillCards().cards().isEmpty());
        assertEquals(Character.KARA_STARBUCK_THRACE, game().player(1).character());
    }

    @Test
    void withSeveralAlliesThereSheEncountersTheOneSheChooses() {
        start(all(setUp(), stack(LOUANNE_KAT_KATRAINE, CALLANDRA_CALLY_TYROL), pool(2, 0, 0),
                single(new PlaceAllyEvent(LOUANNE_KAT_KATRAINE)), single(new PlaceAllyEvent(CALLANDRA_CALLY_TYROL)),
                single(new EndOfMovementStepEvent()), single(new ReceiveSkillsStepEvent())));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, EncounterAllyEvent.class)));
        play(engine -> engine.submit(1, new EncounterAllyEvent(1, CALLANDRA_CALLY_TYROL)));

        assertEquals(List.of(LOUANNE_KAT_KATRAINE), game().allies().inPlay().stream().map(AllyInPlay::card).toList());
    }

    // Only the end of her Movement step encounters (rule 8.3.6.2).
    @Test
    void aMoveOutsideTheMovementStepEncountersNone() {
        start(all(setUp(), stack(KENDRA_SHAW), pool(1, 0, 0), single(new PlaceAllyEvent(KENDRA_SHAW)),
                single(new MoveAnywhereEvent(1, WEAPONS_CONTROL)), single(new ReceiveSkillsStepEvent())));

        assertEquals(WEAPONS_CONTROL, game().locate(Character.KARA_STARBUCK_THRACE).orElseThrow());
        assertTrue(facts(AllyFact.AllyEncountered.class).isEmpty());
        assertEquals(1, game().allies().inPlay().size());
    }

    // The damaged location's ally leaves, its token back in the pool; with no Cylon holding trauma, the current player
    // draws the next one with a pool token, unseen.
    @Test
    void aDamagedLocationLosesItsAlly() {
        start(all(setUp(), stack(KENDRA_SHAW, BILLY_KEIKEYA), pool(1, 0, 0), single(new PlaceAllyEvent(KENDRA_SHAW)),
                pool(0, 1, 0), single(new DamageLocationEvent(WEAPONS_CONTROL)), single(new ReceiveSkillsStepEvent())));

        assertTrue(facts().contains(new AllyFact.AllyRemoved(KENDRA_SHAW, AllyRemoval.LOCATION_DAMAGED)));
        val ally = game().allies().inPlay().getFirst();
        assertEquals(List.of(BILLY_KEIKEYA), game().allies().inPlay().stream().map(AllyInPlay::card).toList());
        assertEquals(1, ally.drawnBy());
        assertNull(ally.placedBy());
        assertEquals(1, game().trauma().poolSize());
        assertNotEquals(ally.token(), game().trauma().pool().get(BENEVOLENT) == 1 ? BENEVOLENT : ANTAGONISTIC);
    }

    // A revealed Cylon encounters nobody, but she holds the most trauma of the Cylons, so she replaces the damaged
    // location's ally with one of her tokens.
    @Test
    void theCylonWithTheMostTraumaReplacesTheAlly() {
        start(all(setUp(), deal(1), single(new ActionStepEvent()), stack(KENDRA_SHAW, BILLY_KEIKEYA), pool(1, 0, 0),
                single(new PlaceAllyEvent(KENDRA_SHAW)), pool(0, 2, 0), draw(1, 2),
                single(new MoveCharacterEvent(Character.KARA_STARBUCK_THRACE, WEAPONS_CONTROL)),
                single(new EndOfMovementStepEvent()), single(new DamageLocationEvent(WEAPONS_CONTROL)), CYLONS_WIN));
        act(1);
        play(engine -> engine.submit(1, new RevealCylonEvent(1, CYLON_SEND_TO_BRIG)));
        while (engine.pendingInput().orElseThrow() instanceof AwaitingChoice choice) {
            play(engine -> engine.choose(choice.player(), choice.options().iterator().next()));
        }

        assertTrue(game().player(1).isRevealedCylon());
        assertTrue(facts(AllyFact.AllyEncountered.class).isEmpty());
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlaceTraumaOnAllyEvent.class)));
        play(engine -> engine.submit(1, new PlaceTraumaOnAllyEvent(1, BILLY_KEIKEYA, ANTAGONISTIC)));

        assertEquals(List.of(new AllyInPlay(BILLY_KEIKEYA, 1, ANTAGONISTIC, 1)), game().allies().inPlay());
        assertEquals(List.of(ANTAGONISTIC), game().player(1).trauma());
    }

    // Her new character's ally leaves after she draws her trauma, and the executed character's own ally is skipped.
    @Test
    void aNewCharactersAllyIsReplacedAfterHerTrauma() {
        start(all(setUp(), stack(SHERMAN_COTTLE, AllyCard.KARA_STARBUCK_THRACE, BILLY_KEIKEYA), pool(1, 0, 0),
                single(new PlaceAllyEvent(SHERMAN_COTTLE)), pool(1, 0, 0), draw(1, 1), pool(0, 0, 1), draw(1, 2),
                CYLONS_WIN));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class)));

        play(engine -> engine.submit(1, new SelectCharacterEvent(1, Character.SHERMAN_DOC_COTTLE)));

        val removed = facts().indexOf(new AllyFact.AllyRemoved(SHERMAN_COTTLE, AllyRemoval.CHARACTER_CHOSEN));
        val lastTraumaDraw = IntStream.range(0, facts().size())
                .filter(i -> facts().get(i) instanceof TraumaFact.TokenDrawn)
                .max()
                .orElseThrow();
        assertTrue(removed > lastTraumaDraw, "the ally left before her trauma");
        assertTrue(facts().contains(new AllyFact.AllySkipped(AllyCard.KARA_STARBUCK_THRACE, AllySkip.CHARACTER_EXECUTED)));
        assertEquals(List.of(BILLY_KEIKEYA), game().allies().inPlay().stream().map(AllyInPlay::card).toList());
        assertEquals(1, game().allies().inPlay().getFirst().drawnBy());
    }

    private static Followup setUp() {
        return all(
                new SelectCharacterEvent(1, Character.KARA_STARBUCK_THRACE),
                new SelectCharacterEvent(2, Character.WILLIAM_ADAMA),
                new SelectCharacterEvent(3, Character.LAURA_ROSLIN),
                new MoveCharacterEvent(Character.KARA_STARBUCK_THRACE, HANGAR_DECK),
                new MoveCharacterEvent(Character.WILLIAM_ADAMA, COMMAND),
                new MoveCharacterEvent(Character.LAURA_ROSLIN, PRESIDENTS_OFFICE));
    }

    private static Followup stack(AllyCard... topFirst) {
        return single(new StackDeckEvent(ALLY, List.of(topFirst)));
    }

    private static Followup pool(int benevolent, int antagonistic, int disaster) {
        return single(new FillTraumaPoolEvent(benevolent, antagonistic, disaster));
    }

    private static Followup draw(int playerNumber, int count) {
        return single(new DrawTraumaEvent(playerNumber, count));
    }

    private static Followup at(Location location) {
        return single(new MoveCharacterEvent(Character.KARA_STARBUCK_THRACE, location));
    }

    private static Followup deal(int playerNumber) {
        return all(new StackDeckEvent(LOYALTY, List.of(CYLON_SEND_TO_BRIG)),
                new DealLoyaltyCardsEvent(playerNumber, 1, false));
    }

    private GameProjection.AllyProjection ally(Viewer viewer, AllyCard card) {
        return GameProjection.of(engine.view(), engine.pendingInput(), viewer).ionianNebula().allies().stream()
                .filter(ally -> ally.card() == card)
                .findFirst()
                .orElseThrow();
    }

    private List<Fact> facts() {
        return engine.journal().facts();
    }

    private <T extends Fact> List<T> facts(Class<T> type) {
        return facts().stream().filter(type::isInstance).map(type::cast).toList();
    }

    private void start(Followup script) {
        engine = new GameEngine(3, Randomness.seeded(42), IONIAN_NEBULA, new ScriptEvent(script));
        assertRestoresTheSameGame(3);
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame(3);
    }

    private void act(int player) {
        val choice = (AwaitingChoice) engine.pendingInput().orElseThrow();
        val option = single(new PlayerDecisionEvent<>(player, ActionEvent.class));
        assertTrue(choice.options().contains(option), choice.options().toString());
        play(engine -> engine.choose(player, option));
    }

    private void playToTheFirstTurn(long seed) {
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

    private Game game() {
        return (Game) engine.view();
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame(int players) {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(statuses(engine, players), statuses(restored, players));
    }

    private static List<EngineStatus> statuses(GameEngine engine, int players) {
        return IntStream.rangeClosed(1, players).mapToObj(engine::status).toList();
    }
}
