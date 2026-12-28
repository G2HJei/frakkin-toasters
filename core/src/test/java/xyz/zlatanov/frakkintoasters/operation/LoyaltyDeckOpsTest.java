package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.engine.TestEngines.ALL_LOYALTY_CARDS;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;

class LoyaltyDeckOpsTest extends TestHarness {

    // "There are 39 Loyalty Cards (including 18 "You Are Not A Cylon", 8 "You Are Not A Cylon Personal Goal", 5 "You Are
    // Not A Cylon - The Final Five", 1 "You Are the Mutineer" and 7 "You Are A Cylon" cards)." (rule A2.3.2)
    @Test
    void thereAre39LoyaltyCards() {
        setUpGame(Game.builder().options(ALL_LOYALTY_CARDS).build());
        ops.loyaltyDeck().createNotACylon();

        val notCylon = notCylon();
        assertEquals(18, notCylon.stream().filter(NOT_CYLON::equals).count());
        assertEquals(8, notCylon.stream().filter(card -> card.name().startsWith("NOT_CYLON_")).distinct().count());
        assertEquals(5, notCylon.stream().filter(card -> card.name().startsWith("FINAL_FIVE_")).distinct().count());
        assertEquals(31, notCylon.size());
        assertEquals(7, Arrays.stream(LoyaltyCard.values()).filter(LoyaltyCard::isCylon).count());
    }

    @Test
    void withoutTheirOptionsThereAreOnlyPlainCards() {
        ops.loyaltyDeck().createNotACylon();

        assertEquals(Collections.nCopies(18, NOT_CYLON), notCylon());
    }

    @Test
    void thePersonalGoalsAndTheFinalFiveAreEachAnOption() {
        setUpGame(Game.builder().options(GameOptions.builder().personalGoals(true).build()).build());
        ops.loyaltyDeck().createNotACylon();
        assertEquals(26, notCylon().size());
        assertTrue(notCylon().stream().noneMatch(LoyaltyCard::isFinalFive));

        setUpGame(Game.builder().options(GameOptions.builder().finalFive(true).build()).build());
        ops.loyaltyDeck().createNotACylon();
        assertEquals(23, notCylon().size());
        assertTrue(notCylon().stream().allMatch(card -> card.personalGoalResource() == null));
    }

    // The other "You Are a Cylon" card lies anywhere in the rest of the deck, as after a shuffle: with the top one placed
    // the others would lie deeper, and too few players would be dealt one.
    @Test
    void aPlacedCylonCardLeavesTheOthersWhereAShuffleWould() {
        val otherAt = new int[11];
        for (int i = 0; i < 3000; i++) {
            setUpGame();
            ops.loyaltyDeck().createNotACylon().create(9, 2, false).placeCylonCardAt(3);

            val cards = game.decks().<LoyaltyCard>deck(DeckId.LOYALTY).cards();
            assertEquals(11, cards.size());
            val cylonCards = IntStream.range(0, 11).filter(at -> cards.get(at).isCylon()).boxed().toList();
            assertEquals(2, cylonCards.size());
            assertTrue(cylonCards.contains(3));
            otherAt[cylonCards.getFirst() == 3 ? cylonCards.getLast() : cylonCards.getFirst()]++;
        }
        IntStream.range(0, 11).filter(at -> at != 3)
                .forEach(at -> assertEquals(300, otherAt[at], 100, Arrays.toString(otherAt)));
    }

    private List<LoyaltyCard> notCylon() {
        return game.decks().<LoyaltyCard>deck(DeckId.LOYALTY_NOT_CYLON).cards();
    }
}
