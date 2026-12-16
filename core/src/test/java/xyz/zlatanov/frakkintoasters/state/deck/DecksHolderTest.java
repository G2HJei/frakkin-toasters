package xyz.zlatanov.frakkintoasters.state.deck;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import java.util.Map;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

// The decks hold as many cards as the Appendix counts.
class DecksHolderTest {

    @Test
    void theCrisisDeckHas141Cards() {
        val decks = DecksHolder.builder().build();

        assertEquals(141, decks.crisisCardsLeft()); // A2.3.9
        assertEquals(4, count(decks, CrisisCard.FOOD_SHORTAGE));
        assertEquals(3, count(decks, CrisisCard.WATER_SHORTAGE_BASESTAR_AND_JUMP));
    }

    @Test
    void theQuorumDeckHas29Cards() {
        assertEquals(29, DecksHolder.builder().build().quorumCardsLeft()); // A2.3.13
    }

    // "About 31% have 1 distance, 47% 2 distance and 22% 3 distance", and the Misjump has none.
    @Test
    void theDestinationDeckHas33Cards() {
        val distances = DecksHolder.builder().build().<DestinationCard>deck(DeckId.DESTINATION).cards().stream()
                .collect(groupingBy(DestinationCard::distance, counting()));

        assertEquals(Map.of(0, 1L, 1, 10L, 2, 15L, 3, 7L), distances); // A2.3.14
    }

    private static long count(DecksHolder decks, CrisisCard card) {
        return decks.<CrisisCard>deck(DeckId.CRISIS).cards().stream().filter(card::equals).count();
    }
}
