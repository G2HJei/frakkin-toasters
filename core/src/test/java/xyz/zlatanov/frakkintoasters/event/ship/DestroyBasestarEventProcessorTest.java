package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterBasestarOrCenturionDestroyed;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.COLLATERAL_DAMAGE;

class DestroyBasestarEventProcessorTest extends EventTestHarness<DestroyBasestarEvent> {

    @Test
    void destroysTheBasestarAndOpensTheWindowAfterIt() {
        val basestar = basestarAt(GALACTICA_SPACE_1).damage(COLLATERAL_DAMAGE);

        execute(new DestroyBasestarEvent(basestar.id()));

        assertFollowup(new OpenInterruptWindowEvent(new AfterBasestarOrCenturionDestroyed()));
        assertTrue(galacticaBoard.shipsIn(GALACTICA_SPACE_1).isEmpty());
        assertTrue(basestarDamageDeck.cards().contains(COLLATERAL_DAMAGE)); // back in the pile
    }
}
