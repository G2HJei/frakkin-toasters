package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.arena.ArenaTuning;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Claim;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * What the players say of the Loyalty Cards they looked at, and whom the others then suspect.
 */
class LoyaltyTalkTest {

    private static final String ACCUSED = "Saul Tigh: Kara \"Starbuck\" Thrace is a Cylon";
    private static final String CLEARED = "Saul Tigh: Kara \"Starbuck\" Thrace is human";
    private static final String DENIED  = "Kara \"Starbuck\" Thrace: I'm human";

    // The others hold human cards.
    private static TalkTable table(boolean tigh, boolean starbuck) {
        val table = new TalkTable(SAUL_TIGH, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA, CHIEF_GALEN_TYROL, HELENA_CAIN)
                .human(ANASTASIA_DEE_DUALLA, CHIEF_GALEN_TYROL, HELENA_CAIN);
        return table.deal(KARA_STARBUCK_THRACE, starbuck)
                .deal(SAUL_TIGH, tigh);
    }

    // Either of them may lie: nothing else is known of them. Then Dualla sees Tigh's card.
    @Test
    void whoSawACylonSaysSoAndTheOthersSuspectBoth() {
        val table = table(false, true).looks(SAUL_TIGH, KARA_STARBUCK_THRACE);

        assertEquals(List.of(ACCUSED, DENIED), table.chat);
        assertEquals(0.63, table.suspicion(CHIEF_GALEN_TYROL, KARA_STARBUCK_THRACE), 0.02);
        assertEquals(0.34, table.suspicion(CHIEF_GALEN_TYROL, SAUL_TIGH), 0.02);

        table.looks(ANASTASIA_DEE_DUALLA, SAUL_TIGH);

        assertEquals("Anastasia \"Dee\" Dualla: Saul Tigh is human", table.chat.getLast());
        assertEquals(3, table.chat.size());
        assertEquals(0.87, table.suspicion(CHIEF_GALEN_TYROL, KARA_STARBUCK_THRACE), 0.02);
        assertTrue(table.suspicion(CHIEF_GALEN_TYROL, SAUL_TIGH) < 0.1);
    }

    @Test
    void aHiddenCylonClearsAnotherAndIsFoundOutOnceSheReveals() {
        val table = table(true, true).looks(SAUL_TIGH, KARA_STARBUCK_THRACE);

        assertEquals(List.of(CLEARED), table.chat);
        assertTrue(table.suspicion(CHIEF_GALEN_TYROL, KARA_STARBUCK_THRACE) < 0.1);
        assertTrue(table.suspicion(CHIEF_GALEN_TYROL, SAUL_TIGH) < 0.2);

        table.setUp(ops -> ops.player(table.seat(KARA_STARBUCK_THRACE)).revealLoyaltyCard(LoyaltyCard.CYLON_REDUCE_MORALE));

        assertTrue(table.suspicion(CHIEF_GALEN_TYROL, SAUL_TIGH) > 0.9);
    }

    // She knows her card, and that he saw it.
    @Test
    void whoAHiddenCylonAccusesIsSureOfHim() {
        val table = table(true, false).tuned(ArenaTuning.apply(PolicyHarness.CALM, "talk.lying=1"))
                .looks(SAUL_TIGH, KARA_STARBUCK_THRACE);

        assertEquals(List.of(ACCUSED, DENIED), table.chat);
        assertTrue(table.suspicion(KARA_STARBUCK_THRACE, SAUL_TIGH) > 0.95);
        assertTrue(table.suspicion(CHIEF_GALEN_TYROL, SAUL_TIGH) < 0.5);
    }

    @Test
    void aHiddenCylonAccusesNobodyTheTableTrustsMore() {
        val table = table(true, false).tuned(ArenaTuning.apply(PolicyHarness.CALM, "talk.lying=1"));
        table.says(ANASTASIA_DEE_DUALLA, new Claim(KARA_STARBUCK_THRACE, false)).looks(ANASTASIA_DEE_DUALLA, KARA_STARBUCK_THRACE)
                .looks(SAUL_TIGH, KARA_STARBUCK_THRACE);

        assertEquals(List.of("Anastasia \"Dee\" Dualla: Kara \"Starbuck\" Thrace is human", CLEARED), table.chat);
    }

    // A person's word on somebody he saw nothing of counts for little. She answers each accuser once.
    @Test
    void anAccusationWithoutALookIsWeakAndDeniedOnce() {
        val table = table(false, false);
        table.says(SAUL_TIGH, new Claim(KARA_STARBUCK_THRACE, true)).chats();
        table.says(SAUL_TIGH, new Claim(KARA_STARBUCK_THRACE, true)).chats();

        assertEquals(List.of(ACCUSED, DENIED, ACCUSED), table.chat);
        val starbuck = table.suspicion(CHIEF_GALEN_TYROL, KARA_STARBUCK_THRACE);
        assertTrue(starbuck > 0.2 && starbuck < 0.35, "" + starbuck);
    }
}
