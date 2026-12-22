package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterViperAttacked;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;

import java.util.Arrays;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;
import static xyz.zlatanov.frakkintoasters.state.character.Character.BRENDAN_HOTDOG_COSTANZA;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;

class AttackViperEventProcessorTest extends EventTestHarness<AttackViperEvent> {

    // "Evasive Maneuvers": "Play after any viper is attacked to reroll the die."
    @Test
    void shouldRollWithEvasiveManoeuvresAfterIt() {
        val raider = raiderAt(GALACTICA_SPACE_2);
        val viper = viperAt(GALACTICA_SPACE_2);

        execute(new AttackViperEvent(raider.id(), viper.id()));

        assertFollowup(rollDie(new BeforeDieRoll(new RollFor(RAIDER_ATTACK, List.of(5, 8), null), 1), new AfterViperAttacked(viper.id()),
                new AttackViperResultEvent(viper.id())));
    }

    @Test
    void theCurrentPlayerRollsWhoeverActs() {
        val raider = raiderAt(GALACTICA_SPACE_2);
        val viper = viperAt(GALACTICA_SPACE_2);
        ops.actingPlayer(2);

        execute(new AttackViperEvent(raider.id(), viper.id()));

        assertFollowup(rollDie(new BeforeDieRoll(new RollFor(RAIDER_ATTACK, List.of(5, 8), null), 1), new AfterViperAttacked(viper.id()),
                new AttackViperResultEvent(viper.id())));
    }

    // the roll's label says where the outcome changes, as AttackViperResultEventProcessor decides it
    @ParameterizedTest
    @CsvSource({"MARK_VII, '6, 8'", "ASSAULT_RAPTOR, 7"})
    void shouldLabelTheRollWithTheResultsWhereItsOutcomeChanges(String fighterType, String steps) {
        val raider = raiderAt(GALACTICA_SPACE_2);
        val fighter = "MARK_VII".equals(fighterType) ? viperMarkVIIAt(GALACTICA_SPACE_2) : assaultRaptorAt(GALACTICA_SPACE_2);

        execute(new AttackViperEvent(raider.id(), fighter.id()));

        val expected = Arrays.stream(steps.split(",")).map(String::trim).map(Integer::valueOf).toList();
        assertFollowup(rollDie(new BeforeDieRoll(new RollFor(RAIDER_ATTACK, expected, null), 1), new AfterViperAttacked(fighter.id()),
                new AttackViperResultEvent(fighter.id())));
    }

    // "Forced to Eject": Hot Dog's viper is destroyed from a 5 on, so an 8 changes nothing more.
    @Test
    void shouldLabelTheRollOnHotDogsViperWithOneStep() {
        player(1).character(BRENDAN_HOTDOG_COSTANZA);
        val raider = raiderAt(GALACTICA_SPACE_2);
        val viper = viperAt(GALACTICA_SPACE_2);
        viper.pilot(BRENDAN_HOTDOG_COSTANZA);

        execute(new AttackViperEvent(raider.id(), viper.id()));

        assertFollowup(rollDie(new BeforeDieRoll(new RollFor(RAIDER_ATTACK, List.of(5), null), 1), new AfterViperAttacked(viper.id()),
                new AttackViperResultEvent(viper.id())));
    }

    @Test
    void shouldAttackAViperInTheRaidersSpaceArea() {
        val raider = raiderAt(GALACTICA_SPACE_2);
        val viper = viperAt(GALACTICA_SPACE_4);

        assertInvalid(new AttackViperEvent(raider.id(), viper.id()));
    }
}
