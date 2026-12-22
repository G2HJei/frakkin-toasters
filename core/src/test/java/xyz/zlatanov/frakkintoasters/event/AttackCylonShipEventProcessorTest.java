package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforePilotedViperAttack;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.RollKind.ATTACK_ON_BASESTAR;
import static xyz.zlatanov.frakkintoasters.state.RollKind.ATTACK_ON_HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.RollKind.ATTACK_ON_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.STRUCTURAL_DAMAGE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;

class AttackCylonShipEventProcessorTest extends EventTestHarness<AttackCylonShipEvent> {

    @Test
    void shouldRollForGalacticasAttack() {
        val raider = raiderAt(GALACTICA_SPACE_5_6);

        execute(AttackCylonShipEvent.byGalactica(1, raider.id()));

        assertFollowup(rollDie(1, new RollFor(ATTACK_ON_RAIDER, List.of(3), null), new AttackCylonShipResultEvent(null, raider.id())));
    }

    @Test
    void shouldRollForAnUnmannedVipersAttack() {
        val viper = viperAt(GALACTICA_SPACE_2);
        val basestar = basestarAt(GALACTICA_SPACE_2);

        execute(AttackCylonShipEvent.byFighter(1, viper.id(), basestar.id()));

        assertFollowup(rollDie(1, new RollFor(ATTACK_ON_BASESTAR, List.of(8), null), new AttackCylonShipResultEvent(viper.id(), basestar.id())));
    }

    // e.g. the current player's "Protect the Fleet" in a skill check of the player who acts
    @Test
    void whoeverActivatesTheViperRolls() {
        val viper = viperAt(GALACTICA_SPACE_2);
        val basestar = basestarAt(GALACTICA_SPACE_2);

        execute(AttackCylonShipEvent.byFighter(3, viper.id(), basestar.id()));

        assertFollowup(rollDie(3, new RollFor(ATTACK_ON_BASESTAR, List.of(8), null), new AttackCylonShipResultEvent(viper.id(), basestar.id())));
    }

    // "Best of the Best": "Play before a piloted viper makes an attack."
    @Test
    void shouldRollWithBestOfTheBestBeforeAPilotedVipersAttack() {
        player(1).character(KARA_STARBUCK_THRACE);
        val viper = viperAt(GALACTICA_SPACE_2);
        ops.player(1).pilot(viper.id());
        val heavyRaider = heavyRaiderAt(GALACTICA_SPACE_2);

        execute(AttackCylonShipEvent.byFighter(1, viper.id(), heavyRaider.id()));

        assertFollowup(rollDie(new BeforePilotedViperAttack(new RollFor(ATTACK_ON_HEAVY_RAIDER, List.of(7), null), 1), new AfterDieRoll(),
                new AttackCylonShipResultEvent(viper.id(), heavyRaider.id())));
    }

    // the roll's label says where it hits, as AttackCylonShipResultEventProcessor decides it
    @Test
    void shouldLabelAnAttackOnABasestarByTheAttacker() {
        val assaultRaptor = assaultRaptorAt(GALACTICA_SPACE_2);
        val basestar = basestarAt(GALACTICA_SPACE_2);

        execute(AttackCylonShipEvent.byFighter(1, assaultRaptor.id(), basestar.id()));

        assertFollowup(rollDie(1, new RollFor(ATTACK_ON_BASESTAR, List.of(7), null), new AttackCylonShipResultEvent(assaultRaptor.id(), basestar.id())));
    }

    @Test
    void shouldLabelGalacticasAttackOnABasestar() {
        val basestar = basestarAt(GALACTICA_SPACE_2);

        execute(AttackCylonShipEvent.byGalactica(1, basestar.id()));

        assertFollowup(rollDie(1, new RollFor(ATTACK_ON_BASESTAR, List.of(5), null), new AttackCylonShipResultEvent(null, basestar.id())));
    }

    // "Structural Damage": "all attacks against the basestar gain +2 to their die rolls"
    @Test
    void shouldLabelAnAttackOnABasestarWithStructuralDamage2Lower() {
        val viper = viperAt(GALACTICA_SPACE_2);
        val basestar = basestarAt(GALACTICA_SPACE_2);
        basestar.damage(STRUCTURAL_DAMAGE);

        execute(AttackCylonShipEvent.byFighter(1, viper.id(), basestar.id()));

        assertFollowup(rollDie(1, new RollFor(ATTACK_ON_BASESTAR, List.of(6), null), new AttackCylonShipResultEvent(viper.id(), basestar.id())));
    }

    @Test
    void shouldAttackACylonShipInTheFightersSpaceArea() {
        val viper = viperAt(GALACTICA_SPACE_2);
        val raider = raiderAt(GALACTICA_SPACE_4);

        assertInvalid(AttackCylonShipEvent.byFighter(1, viper.id(), raider.id()));
    }

    @Test
    void shouldAttackOnlyCylonShips() {
        assertInvalid(AttackCylonShipEvent.byGalactica(1, civilianShipAt(GALACTICA_SPACE_2).id()));
    }

    @Test
    void shouldAttackWithAFighterInSpace() {
        val raider = raiderAt(GALACTICA_SPACE_2);

        assertInvalid(AttackCylonShipEvent.byFighter(1, viper().id(), raider.id()));
    }
}
