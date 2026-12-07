package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact.EngineRoomActivated;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.CrisisCardPlayed;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.JumpIconGiven;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.ENGINE_ROOM;
import static xyz.zlatanov.frakkintoasters.state.character.Character.CHIEF_GALEN_TYROL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.TOM_ZAREK;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RIOTS_NO_JUMP;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.GUTS_AND_INITIATIVE;
import static xyz.zlatanov.frakkintoasters.state.track.JumpPreparation.POSITION_1;

/**
 * The "Engine Room" in a turn: "Discard 2 Skill Cards to treat the next Crisis Card drawn this turn as if it had a
 * 'prepare for jump' icon." William Adama (Admiral) is player 1 and the current player, on the "Engine Room". Nobody
 * else holds a card, so no interrupt window asks anything.
 */
class EngineRoomTest {

    // Only the end of the game empties the agenda, so the script ends it after the steps.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private static final SkillCard FIRST  = new SkillCard(1, GUTS_AND_INITIATIVE);
    private static final SkillCard SECOND = new SkillCard(2, EXECUTIVE_ORDER);

    private GameEngine engine;

    // "Riots" has no icon of its own, so the fleet prepares for jump only for the Engine Room. The board shows the Engine
    // Room activated until the Crisis Card is drawn, not for the rest of the game.
    @Test
    void theNextCrisisCardCountsAsHavingTheJumpIcon() {
        start(all(setUp(RIOTS_NO_JUMP), single(new ActionStepEvent()), single(new CrisisStepEvent()),
                single(new PrepareForJumpStepEvent()), CYLONS_WIN));

        activateEngineRoom(); // the Crisis step follows at once and draws the card

        assertEquals(List.of(new EngineRoomActivated(), new CrisisCardPlayed(RIOTS_NO_JUMP), new JumpIconGiven(RIOTS_NO_JUMP)),
                engine.journal().facts().stream()
                        .filter(fact -> fact instanceof EngineRoomActivated || fact instanceof CrisisCardPlayed
                                || fact instanceof JumpIconGiven)
                        .toList());
        assertFalse(game().turn().engineRoomActivated());
        assertFalse(projection().pegasus().engineRoomActivated());
        assertEquals(Optional.of(RIOTS_NO_JUMP), game().turn().jumpIconGiven());

        choose(1, section(RIOTS_NO_JUMP)); // the Admiral's choice
        assertEquals(POSITION_1, game().boards().galactica().jumpPreparation());
        assertEquals(new EngineStatus.Finished(CYLONS), engine.status(1));
    }

    private GameProjection projection() {
        return GameProjection.of(engine.view(), engine.pendingInput(), Viewer.observer());
    }

    private void activateEngineRoom() {
        choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class)));
        play(engine -> engine.submit(1, new EngineRoomEvent(1, FIRST, SECOND)));
    }

    private static Followup setUp(CrisisCard... topToBottom) {
        val stacking = new ArrayList<Followup>();
        for (val card : List.of(topToBottom).reversed()) {
            stacking.add(single(new StackCrisisCardEvent(card)));
        }
        return all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA),
                        new SelectCharacterEvent(2, TOM_ZAREK),
                        new SelectCharacterEvent(3, CHIEF_GALEN_TYROL),
                        new MakeAdmiralEvent(WILLIAM_ADAMA),
                        new MakePresidentEvent(TOM_ZAREK),
                        new MoveCharacterEvent(WILLIAM_ADAMA, ENGINE_ROOM),
                        new GiveSkillCardEvent(1, FIRST),
                        new GiveSkillCardEvent(1, SECOND)),
                all(stacking.toArray(Followup[]::new)));
    }

    private static Followup section(CrisisCard card) {
        return single(new ChooseCrisisSectionEvent(1, card, TOP));
    }

    private void start(Followup script) {
        engine = new GameEngine(3, Randomness.seeded(42), new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void choose(int player, Followup option) {
        val choice = (AwaitingChoice) engine.pendingInput().orElseThrow();
        assertTrue(choice.options().contains(option), choice.options().toString());
        play(engine -> engine.choose(player, option));
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(statuses(engine), statuses(restored));
    }

    private static List<EngineStatus> statuses(GameEngine engine) {
        return IntStream.rangeClosed(1, 3).mapToObj(engine::status).toList();
    }
}
