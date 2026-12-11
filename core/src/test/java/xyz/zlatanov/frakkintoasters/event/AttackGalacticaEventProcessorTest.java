package xyz.zlatanov.frakkintoasters.event;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.RollFor;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.RollKind.BASESTAR_ATTACK;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;

class AttackGalacticaEventProcessorTest extends EventTestHarness<AttackGalacticaEvent> {

    @Test
    void shouldRollForTheAttack() {
        int basestarId = basestarAt(GALACTICA_SPACE_2).id();

        execute(new AttackGalacticaEvent(basestarId));

        assertFollowup(rollDie(new RollFor(BASESTAR_ATTACK, List.of(4), null), new AttackGalacticaResultEvent(basestarId)));
    }

    @Test
    void shouldLabelARaidersAttack() {
        int raiderId = raiderAt(GALACTICA_SPACE_2).id();

        execute(new AttackGalacticaEvent(raiderId));

        assertFollowup(rollDie(new RollFor(RAIDER_ATTACK, List.of(8), null), new AttackGalacticaResultEvent(raiderId)));
    }

    @Test
    void shouldAttackWithARaiderOrABasestar() {
        assertInvalid(new AttackGalacticaEvent(heavyRaiderAt(GALACTICA_SPACE_2).id()));
    }

    @Test
    void shouldAttackWithAShipInSpace() {
        assertInvalid(new AttackGalacticaEvent(raider().id()));
    }
}
