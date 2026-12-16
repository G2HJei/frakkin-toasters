package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;

class LoyaltyDeckOpsTest extends TestHarness {

    // "There are 39 Loyalty Cards (including 18 "You Are Not A Cylon", 8 "You Are Not A Cylon Personal Goal", 5 "You Are
    // Not A Cylon - The Final Five", 1 "You Are the Mutineer" and 7 "You Are A Cylon" cards)." (rule A2.3.2)
    @Test
    void thereAre39LoyaltyCards() {
        ops.loyaltyDeck().createNotACylon();

        val notCylon = game.decks().<LoyaltyCard>deck(DeckId.LOYALTY_NOT_CYLON).cards();
        assertEquals(18, notCylon.stream().filter(NOT_CYLON::equals).count());
        assertEquals(8, notCylon.stream().filter(card -> card.name().startsWith("NOT_CYLON_")).distinct().count());
        assertEquals(5, notCylon.stream().filter(card -> card.name().startsWith("FINAL_FIVE_")).distinct().count());
        assertEquals(31, notCylon.size());
        assertEquals(7, Arrays.stream(LoyaltyCard.values()).filter(LoyaltyCard::isCylon).count());
    }
}
