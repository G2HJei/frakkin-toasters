package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class RescueHeraPassEventProcessorTest extends EventTestHarness<RescueHeraPassEvent> {

    // A human without a token gets one, a human with one keeps it, and a revealed Cylon gets none.
    @Test
    void everyHumanWithoutATokenGetsOne() {
        player(1).character(LEE_ADAMA);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(CAPRICA_SIX);
        ops.player(1).loseMiracleTokens();
        ops.player(2).loseMiracleTokens();
        ops.player(2).gainMiracleToken();
        ops.player(3).loseMiracleTokens();
        player(3).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);

        execute(new RescueHeraPassEvent());

        assertTrue(player(1).hasMiracleToken());
        assertTrue(player(2).hasMiracleToken());
        assertFalse(player(3).hasMiracleToken());
    }
}
