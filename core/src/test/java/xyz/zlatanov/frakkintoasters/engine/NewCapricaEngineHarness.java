package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.KeepCrisisCardInPlayEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ObjectiveInstructionsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.ASTEROID_FIELD;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.DESOLATE_MOON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * A scripted New Caprica game of four players, restored after every input. The character a test names is player 1 and
 * the current player, William Adama player 2 and the Admiral, Laura Roslin player 3 and the President, Galen Tyrol
 * player 4. The fleet has gone 6 distance before the script of the test.
 */
abstract class NewCapricaEngineHarness {

    // Only the end of the game empties the agenda, so the script ends it.
    protected static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    protected GameEngine engine;

    protected void start(Character first, long seed, Followup script) {
        engine = new GameEngine(4, Randomness.seeded(seed), ObjectiveCard.NEW_CAPRICA, new ScriptEvent(all(setUp(first), script)));
        assertRestoresTheSameGame();
    }

    // "Legendary Discovery" takes the fleet from 6 to 7 distance, with the jump track at 2, then the script goes on.
    protected void startAwayFromAJump(Character first, long seed, Followup then) {
        start(first, seed, all(
                single(new SetJumpPreparationEvent(JumpPreparation.POSITION_2)),
                all(new KeepCrisisCardInPlayEvent(SkillCheckType.LEGENDARY_DISCOVERY), new ObjectiveInstructionsEvent(6)),
                then));
    }

    private static Followup setUp(Character first) {
        return all(
                all(new SelectCharacterEvent(1, first),
                        new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, LAURA_ROSLIN),
                        new SelectCharacterEvent(4, CHIEF_GALEN_TYROL),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new CreateDestinyDeckEvent()),
                all(new SetUpGalacticaEvent(), new SetUpNewCapricaEvent()),
                all(new ReachDestinationEvent(ASTEROID_FIELD), new ReachDestinationEvent(DESOLATE_MOON)));
    }

    protected void assertRefused(int player, Event event) {
        assertThrows(InvalidActionException.class, () -> engine.submit(player, event), event.toString());
    }

    protected void choose(int player, Followup option) {
        val choice = (AwaitingChoice) engine.pendingInput().orElseThrow();
        assertTrue(choice.options().contains(option), choice.options().toString());
        play(engine -> engine.choose(player, option));
    }

    protected List<Fact> facts() {
        return engine.journal().facts();
    }

    protected Game game() {
        return (Game) engine.view();
    }

    protected void play(Consumer<GameEngine> input) {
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
