package xyz.zlatanov.frakkintoasters.event.loyalty;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseBattlestarDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseGalacticaDamageTokensEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage.FUEL;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.AIRLOCK;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.ENGINE_ROOM;

class CylonPowerDamagePilesEventProcessorTest extends EventTestHarness<CylonPowerDamagePilesEvent> {

    @BeforeEach
    void setUp() {
        galacticaDamage.clear();
        galacticaDamage.addOnTop(FUEL);
        pegasusDamage.clear();
        pegasusDamage.addOnTop(ENGINE_ROOM, AIRLOCK);
        galacticaDamage.nextCard(FUEL);
        pegasusDamage.nextCard(ENGINE_ROOM, AIRLOCK);
    }

    // The 3 tokens left are drawn, 1 from Galactica's pile and 2 from Pegasus'. Player 2 resolves 2, Galactica's
    // first, and the other goes back.
    @Test
    void theRevealerChoosesTwoOfTheTokensDrawn() {
        execute(new CylonPowerDamagePilesEvent(1, 2, 2));

        assertFollowup(one(
                new ChooseBattlestarDamageTokensEvent(2, List.of(FUEL), List.of(ENGINE_ROOM), List.of(), List.of(AIRLOCK)),
                new ChooseBattlestarDamageTokensEvent(2, List.of(FUEL), List.of(AIRLOCK), List.of(), List.of(ENGINE_ROOM)),
                new ChooseBattlestarDamageTokensEvent(2, List.of(), List.of(ENGINE_ROOM, AIRLOCK), List.of(FUEL), List.of())));
        assertEquals(0, galacticaDamage.size());
        assertEquals(0, pegasusDamage.size());
    }

    // Galactica's pile alone, when there are no more tokens than it holds.
    @Test
    void noPegasusTokenLeavesGalacticasChoice() {
        galacticaDamage.clear();
        galacticaDamage.addOnTop(FUEL);
        pegasusDamage.clear();

        execute(new CylonPowerDamagePilesEvent(1, 2, 0));

        assertFollowup(new ChooseGalacticaDamageTokensEvent(2, List.of(FUEL), List.of()));
    }

    @Test
    void onlyTheCurrentPlayerChooses() {
        assertInvalid(new CylonPowerDamagePilesEvent(2, 2, 2));
    }

    @Test
    void noMoreThanThePileHolds() {
        assertInvalid(new CylonPowerDamagePilesEvent(1, 2, 3));
    }

    // 3 tokens are drawn: with 1 from Pegasus, Galactica's pile would give 2, and it holds 1.
    @Test
    void noFewerThanTheOtherPileLeaves() {
        assertInvalid(new CylonPowerDamagePilesEvent(1, 2, 1));
    }
}
