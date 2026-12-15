package xyz.zlatanov.frakkintoasters.event.ship;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage.ARMORY;
import static xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage.COMMAND;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.AIRLOCK;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.ENGINE_ROOM;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.MAIN_BATTERIES;
import static xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage.PEGASUS_CIC;

class ChooseBattlestarDamageTokensEventProcessorTest extends EventTestHarness<ChooseBattlestarDamageTokensEvent> {

    @Test
    void shouldResolveTheChosenTokensAndReturnTheOthers() {
        galacticaDamage.clear();
        pegasusDamage.clear();

        execute(new ChooseBattlestarDamageTokensEvent(1, List.of(ARMORY), List.of(AIRLOCK), List.of(COMMAND),
                List.of(ENGINE_ROOM)));

        assertTrue(galacticaBoard.isDamaged(Location.ARMORY));
        assertTrue(pegasusBoard.isDamaged(Location.AIRLOCK));
        assertEquals(List.of(COMMAND), galacticaDamage.cards());
        assertEquals(List.of(ENGINE_ROOM), pegasusDamage.cards());
    }

    // Its last location damaged, Pegasus is destroyed (rule 11.7.2.4).
    @Test
    void shouldDestroyAWreckedPegasus() {
        pegasusDamage.clear();
        ops.pegasus().resolveDamage(PEGASUS_CIC);
        ops.pegasus().resolveDamage(MAIN_BATTERIES);
        ops.pegasus().resolveDamage(ENGINE_ROOM);

        execute(new ChooseBattlestarDamageTokensEvent(1, List.of(), List.of(AIRLOCK), List.of(), List.of()));

        assertFollowup(new DestroyPegasusEvent());
    }

    @Test
    void shouldRejectMissingTokens() {
        assertInvalid(new ChooseBattlestarDamageTokensEvent(1, List.of(), null, List.of(), List.of()));
    }

    @Test
    void shouldRejectPegasusTokensOnceItIsDestroyed() {
        ops.pegasus().destroy();

        assertInvalid(new ChooseBattlestarDamageTokensEvent(1, List.of(), List.of(AIRLOCK), List.of(), List.of()));
    }
}
