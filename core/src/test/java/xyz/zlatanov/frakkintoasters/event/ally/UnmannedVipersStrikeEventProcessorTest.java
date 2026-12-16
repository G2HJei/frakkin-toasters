package xyz.zlatanov.frakkintoasters.event.ally;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;

import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;

class UnmannedVipersStrikeEventProcessorTest extends EventTestHarness<UnmannedVipersStrikeEvent> {

    // One raider per unmanned viper of its area: a piloted viper doesn't strike.
    @Test
    void eachUnmannedViperDestroysARaiderInItsArea() {
        viperAt(GALACTICA_SPACE_1);
        viperAt(GALACTICA_SPACE_1);
        place(GALACTICA_SPACE_1, raider(), raider(), raider());
        viperAt(GALACTICA_SPACE_2).pilot(LEE_APOLLO_ADAMA);
        place(GALACTICA_SPACE_2, raider());

        execute(new UnmannedVipersStrikeEvent(1));

        assertShipCount(GALACTICA_SPACE_1, Raider.class, 1);
        assertShipCount(GALACTICA_SPACE_2, Raider.class, 1);
    }

    // "Assault raptors are treated as vipers, not raptors, for all game effects." (rule 11.3.2.2)
    @Test
    void anUnmannedAssaultRaptorStrikesToo() {
        assaultRaptorAt(GALACTICA_SPACE_3);
        place(GALACTICA_SPACE_3, raider());

        execute(new UnmannedVipersStrikeEvent(1));

        assertShipCount(GALACTICA_SPACE_3, Raider.class, 0);
    }

    @Test
    void noRaiderWithAnUnmannedViperIsNoAnswer() {
        viperAt(GALACTICA_SPACE_1);
        place(GALACTICA_SPACE_2, raider());

        assertInvalid(new UnmannedVipersStrikeEvent(1));
    }
}
