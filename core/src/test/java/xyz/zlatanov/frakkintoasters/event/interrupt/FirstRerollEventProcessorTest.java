package xyz.zlatanov.frakkintoasters.event.interrupt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARL_HELO_AGATHON;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ECO_OFFICER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FTL_OPERATOR;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.LONGSHOT;

class FirstRerollEventProcessorTest extends EventTestHarness<FirstRerollEvent> {

    private final UsedRollAbility eco = new UsedRollAbility(1, ECO_OFFICER, null, null);
    private final UsedRollAbility ftl = new UsedRollAbility(2, FTL_OPERATOR, null, null);

    @BeforeEach
    void setUp() {
        player(1).character(KARL_HELO_AGATHON);
        player(2).character(FELIX_GAETA);
        rolled(3);
        ops.interrupts().openWindow(new AfterFtlControlRoll());
    }

    // The other reroll leaves the window, which opens again on the new roll, where it can still be used (FAQ).
    @Test
    void theOtherRerollWaits() {
        ops.interrupts().useAbility(eco);
        ops.interrupts().useAbility(ftl);

        execute(new FirstRerollEvent(FTL_OPERATOR));

        assertEquals(List.of(ftl), game.turn().windowAbilities());
    }

    @Test
    void onlyWhenBothReroll() {
        ops.interrupts().useAbility(ftl);

        assertInvalid(new FirstRerollEvent(FTL_OPERATOR));
    }

    @Test
    void onlyARerollInTheWindow() {
        ops.interrupts().useAbility(eco);
        ops.interrupts().useAbility(ftl);

        assertInvalid(new FirstRerollEvent(LONGSHOT));
    }
}
