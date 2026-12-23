package xyz.zlatanov.frakkintoasters.event.location.pegasus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamagePegasusEvent;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.STRUCTURAL_DAMAGE;

class PegasusCicResultEventProcessorTest extends EventTestHarness<PegasusCicResultEvent> {

    Basestar basestar;

    @BeforeEach
    void setUp() {
        basestar = basestarAt(GALACTICA_SPACE_1);
    }

    @Test
    void shouldDamagePegasusOn3OrLower() {
        rolled(3);
        execute(new PegasusCicResultEvent(basestar.id()));
        assertFollowup(new DamagePegasusEvent());
    }

    @Test
    void shouldDamageTheBasestarOn4To6() {
        rolled(4);
        execute(new PegasusCicResultEvent(basestar.id()));
        assertFollowup(new DamageBasestarEvent(basestar.id()));
    }

    @Test
    void shouldDamageTheBasestarTwiceOn7Or8() {
        rolled(7);
        execute(new PegasusCicResultEvent(basestar.id()));
        assertFollowup(all(new DamageBasestarEvent(basestar.id()), new DamageBasestarEvent(basestar.id())));
    }

    // The tokens "affect die rolls and therefore affect CIC rolls against it." (BoardGameGeek FAQ)
    @Test
    void shouldAddTheStructuralDamageToTheRoll() {
        basestar.damage(STRUCTURAL_DAMAGE);

        rolled(2);
        execute(new PegasusCicResultEvent(basestar.id()));
        assertFollowup(new DamageBasestarEvent(basestar.id()));
    }

    @Test
    void shouldDamageTheBasestarTwiceOn5WithStructuralDamage() {
        basestar.damage(STRUCTURAL_DAMAGE);
        rolled(5);

        execute(new PegasusCicResultEvent(basestar.id()));

        assertFollowup(all(new DamageBasestarEvent(basestar.id()), new DamageBasestarEvent(basestar.id())));
    }
}
