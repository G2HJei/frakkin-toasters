package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PutMissionCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIDGE;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.card.MissionCard.THE_SEARCH_FOR_HOME;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.EARTH;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.LOYALTY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;

/**
 * The Earth end game comes after 10 distance (rule A2.3.1), and the distance of a passed Mission Card counts toward it.
 * The Destination deck is stacked so that the first 4 jumps offer known cards: 3, 2, 2 and 1 distance, as in
 * {@link JumpAndKobolTest}. William Adama, player 2, is the Admiral; Lee Adama, player 1, stands on the "Bridge".
 */
class EarthEndGameTest {

    private static final int ADMIRAL = 2;

    private static final List<List<DestinationCard>> FOUR_JUMPS = List.of(List.of(DESOLATE_MOON, GAS_GIANT),
            List.of(BARREN_PLANET, ALGAE_PLANET), List.of(DEEP_SPACE, DYING_STAR), List.of(ALGAE_PLANET, GAS_GIANT));

    private GameEngine engine;

    // After the 8 distance that end a Kobol game, the next jump still draws Destination Cards.
    @Test
    void eightDistanceIsNotTheEnd() {
        start(Followup.NONE, 5);

        for (val pair : FOUR_JUMPS) {
            play(engine -> engine.choose(ADMIRAL, destination(pair.get(0), pair.get(1))));
        }

        assertEquals(8, engine.view().distanceTraveled());
        assertInstanceOf(AwaitingChoice.class, engine.pendingInput().orElseThrow());
        assertEquals(ADMIRAL, ((AwaitingChoice) engine.pendingInput().orElseThrow()).player());
        assertFalse(engine.status(1) instanceof EngineStatus.Finished);
    }

    // "The Search for Home" passed counts 2 at once and lies next to the Objective Card after the first jump, so the same
    // 4 destinations make 10, and the 5th jump is the end game.
    @Test
    void aPassedMissionBringsTheEndCloser() {
        val cards = IntStream.range(0, 7).mapToObj(i -> new SkillCard(5, CONSOLIDATE_POWER)).toList();
        start(all(single(new PutMissionCardOnTopEvent(THE_SEARCH_FOR_HOME)),
                all(cards.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(GiveSkillCardEvent[]::new)),
                single(new ActionStepEvent())), 5);

        play(engine -> engine.choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class))));
        play(engine -> engine.submit(1, new BridgeEvent(1)));
        for (val player : List.of(2, 3, 4, 1)) {
            assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(player, PlayCardsIntoSkillCheckEvent.class)));
            play(engine -> engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, player == 1 ? cards : List.of())));
        }
        passInterrupts();
        assertEquals(List.of(THE_SEARCH_FOR_HOME), engine.view().missions().reached());

        for (val pair : FOUR_JUMPS) {
            play(engine -> engine.choose(ADMIRAL, destination(pair.get(0), pair.get(1))));
        }

        assertEquals(10, engine.view().distanceTraveled());
        assertEquals(new EngineStatus.Finished(Team.HUMANS), engine.status(1));
    }

    private void start(Followup beforeTheJumps, int jumps) {
        val script = all(
                single(new SetUpEarthEvent()),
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
                single(new MoveCharacterEvent(LEE_ADAMA, BRIDGE)),
                beforeTheJumps,
                all(Collections.nCopies(jumps, single(new JumpingTheFleetEvent())).toArray(Followup[]::new)));
        engine = new GameEngine(4, Randomness.seeded(42), EARTH, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private static Followup destination(DestinationCard chosen, DestinationCard other) {
        return single(new ChooseDestinationEvent(ADMIRAL, chosen, List.of(other)));
    }

    private void passInterrupts() {
        while (engine.pendingInput().flatMap(input -> input.players().stream().findFirst()).orElse(null) instanceof Integer player
                && engine.pendingInput(player).orElseThrow() instanceof AwaitingDecision(var decision)
                && decision.action() == PlayInterruptCardEvent.class) {
            play(engine -> engine.submit(player, PlayInterruptCardEvent.pass(player)));
        }
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IntStream.rangeClosed(1, 4).mapToObj(engine::status).toList(),
                IntStream.rangeClosed(1, 4).mapToObj(restored::status).toList());
    }
}
