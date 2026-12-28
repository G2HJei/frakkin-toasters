package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FORCED_TO_EJECT;
import static xyz.zlatanov.frakkintoasters.state.character.Character.BRENDAN_HOTDOG_COSTANZA;

class AttackViperResultEventProcessorTest extends EventTestHarness<AttackViperResultEvent> {

    enum Outcome { NONE, DAMAGED, DESTROYED }

    @ParameterizedTest
    @CsvSource({
            "VIPER, 4, NONE", "VIPER, 5, DAMAGED", "VIPER, 7, DAMAGED", "VIPER, 8, DESTROYED",
            "MARK_VII, 5, NONE", "MARK_VII, 6, DAMAGED", "MARK_VII, 8, DESTROYED",
            "ASSAULT_RAPTOR, 6, NONE", "ASSAULT_RAPTOR, 7, DESTROYED"})
    void shouldResolveTheAttackTable(String fighterType, int roll, Outcome outcome) {
        val fighter = switch (fighterType) {
            case "VIPER" -> viperAt(GALACTICA_SPACE_2);
            case "MARK_VII" -> viperMarkVIIAt(GALACTICA_SPACE_2);
            default -> assaultRaptorAt(GALACTICA_SPACE_2);
        };
        rolled(roll);

        execute(new AttackViperResultEvent(fighter.id()));

        assertEquals(outcome == Outcome.NONE, inSpace(fighter));
        assertEquals(outcome == Outcome.DAMAGED, galacticaBoard.damagedShips().contains(fighter));
        assertEquals(outcome == Outcome.DESTROYED, game.removedComponents().contains(fighter));
    }

    // A pilot whose viper is damaged goes to "Sickbay" (rule 11.2.2).
    @Test
    void shouldSendThePilotToSickbay() {
        player(1).character(KARA_STARBUCK_THRACE);
        val viper = viperAt(GALACTICA_SPACE_2);
        ops.player(1).pilot(viper.id());
        rolled(5);

        execute(new AttackViperResultEvent(viper.id()));

        assertEquals(Optional.of(SICKBAY), game.locate(KARA_STARBUCK_THRACE));
        assertTrue(galacticaBoard.damagedShips().contains(viper));
    }

    // "Forced to Eject" destroys it where the roll only damages others, so it isn't used on an 8.
    @ParameterizedTest
    @CsvSource({"5, true", "7, true", "8, false"})
    void hotDogsViperIsDestroyed(int roll, boolean forcedToEject) {
        player(1).character(BRENDAN_HOTDOG_COSTANZA);
        val viper = viperAt(GALACTICA_SPACE_2);
        ops.player(1).pilot(viper.id());
        rolled(roll);

        execute(new AttackViperResultEvent(viper.id()));

        assertTrue(game.removedComponents().contains(viper));
        assertEquals(forcedToEject, game.turn().hasUsed(1, FORCED_TO_EJECT));
    }

    private boolean inSpace(Ship ship) {
        return galacticaBoard.shipsIn(GALACTICA_SPACE_2).contains(ship);
    }
}
