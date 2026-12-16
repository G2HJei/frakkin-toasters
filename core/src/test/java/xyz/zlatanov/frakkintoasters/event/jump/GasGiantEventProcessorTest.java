package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

// "The Admiral may destroy 1 viper to gain 1 fuel."
class GasGiantEventProcessorTest extends EventTestHarness<GasGiantEvent> {

    @BeforeEach
    void anAdmiral() {
        player(2).character(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
    }

    @Test
    void theChosenViperIsDestroyedForFuel() {
        destroysForFuel(inReserves(Viper.class));
    }

    // It counts as a viper (rule 11.3.2.2).
    @Test
    void theChosenAssaultRaptorIsDestroyedForFuel() {
        destroysForFuel(inReserves(AssaultRaptor.class));
    }

    private void destroysForFuel(Ship ship) {
        val fuel = galacticaBoard.fuel();

        execute(new GasGiantEvent(2, ship.id()));

        assertTrue(game.removedComponents().items().contains(ship));
        assertEquals(fuel + 1, galacticaBoard.fuel());
    }

    @Test
    void onlyTheAdmiralCanDoIt() {
        assertInvalid(new GasGiantEvent(1, inReserves(Viper.class).id()));
    }

    @Test
    void aRaptorIsNoViper() {
        assertInvalid(new GasGiantEvent(2, inReserves(Raptor.class).id()));
    }

    @Test
    void aDamagedViperCantBeUsed() {
        assertInvalid(new GasGiantEvent(2, galacticaBoard.damagedShips().iterator().next().id()));
    }

    private Ship inReserves(Class<? extends Ship> type) {
        return galacticaBoard.reserves().stream().filter(ship -> ship.getClass() == type).findFirst().orElseThrow();
    }
}
