package xyz.zlatanov.frakkintoasters.event.loyalty;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseGalacticaDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage.*;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.AIRLOCK;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.ENGINE_ROOM;

class CylonPowerDamageGalacticaEventProcessorTest extends EventTestHarness<CylonPowerDamageGalacticaEvent> {

    // Up to 5 tokens are drawn, the Cylon resolves 2 of them and the others go back.
    @Test
    void shouldOfferEveryPairOfFiveTokens() {
        pegasusDamage.clear();
        val drawn = List.of(FUEL, FOOD, ARMORY, COMMAND, HANGAR_DECK);
        galacticaDamage.nextCard(drawn.toArray(GalacticaDamage[]::new));

        execute(new CylonPowerDamageGalacticaEvent(1));

        val options = new ArrayList<Event>();
        for (int first = 0; first < drawn.size(); first++) {
            for (int second = first + 1; second < drawn.size(); second++) {
                val returned = new ArrayList<>(drawn);
                returned.remove(second);
                returned.remove(first);
                options.add(new ChooseGalacticaDamageTokensEvent(1, List.of(drawn.get(first), drawn.get(second)), returned));
            }
        }
        assertEquals(10, options.size());
        assertFollowup(one(options.toArray(Event[]::new)));
        assertEquals(3, galacticaDamage.size()); // the drawn tokens are in no pile until resolved or returned
    }

    // With 2 tokens or fewer left, both are resolved.
    @Test
    void shouldResolveTheLastTokens() {
        pegasusDamage.clear();
        galacticaDamage.clear();
        galacticaDamage.addOnTop(ARMORY, COMMAND);

        execute(new CylonPowerDamageGalacticaEvent(1));

        assertFollowup(new ChooseGalacticaDamageTokensEvent(1, List.of(ARMORY, COMMAND), List.of()));
    }

    // "For each of the five damage tokens drawn, the current player chooses whether to draw a Galactica or Pegasus
    // damage token" (FAQ): player 1 chooses how many of player 2's tokens are Pegasus', of the 2 on its pile.
    @Test
    void withPegasusTheCurrentPlayerChoosesThePiles() {
        pegasusDamage.clear();
        pegasusDamage.addOnTop(ENGINE_ROOM, AIRLOCK);

        execute(new CylonPowerDamageGalacticaEvent(2));

        assertFollowup(one(new CylonPowerDamagePilesEvent(1, 2, 0), new CylonPowerDamagePilesEvent(1, 2, 1),
                new CylonPowerDamagePilesEvent(1, 2, 2)));
        assertEquals(2, pegasusDamage.size()); // nothing is drawn before the choice
    }

    // With 3 Galactica tokens left, at least 2 of the 5 are Pegasus'.
    @Test
    void theOtherPileMakesUpForAShortOne() {
        galacticaDamage.clear();
        galacticaDamage.addOnTop(FUEL, FOOD, ARMORY);
        pegasusDamage.clear();
        pegasusDamage.addOnTop(ENGINE_ROOM, AIRLOCK);

        execute(new CylonPowerDamageGalacticaEvent(1));

        assertFollowup(new CylonPowerDamagePilesEvent(1, 1, 2));
    }

    @Test
    void pegasusAloneHasTokensToDraw() {
        galacticaDamage.clear();
        pegasusDamage.clear();
        pegasusDamage.addOnTop(AIRLOCK);

        execute(new CylonPowerDamageGalacticaEvent(1));

        assertFollowup(new CylonPowerDamagePilesEvent(1, 1, 1));
    }

    @Test
    void shouldRejectEmptyPiles() {
        galacticaDamage.clear();
        pegasusDamage.clear();

        assertInvalid(new CylonPowerDamageGalacticaEvent(1));
    }

    @Test
    void aDestroyedPegasusHasNoPile() {
        galacticaDamage.clear();
        ops.pegasus().destroy();

        assertInvalid(new CylonPowerDamageGalacticaEvent(1));
    }
}
