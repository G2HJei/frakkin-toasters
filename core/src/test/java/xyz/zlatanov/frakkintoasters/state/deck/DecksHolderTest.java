package xyz.zlatanov.frakkintoasters.state.deck;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;

import java.util.List;
import java.util.Map;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.Team.HUMANS;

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

    @Test
    void theOtherDecksHaveTheirCards() {
        val decks = DecksHolder.builder().build();

        assertEquals(22, decks.deck(DeckId.MUTINY).size());       // A2.3.3
        assertEquals(11, decks.deck(DeckId.SUPER_CRISIS).size()); // A2.3.10
        assertEquals(Map.of(HUMANS, 7L, CYLONS, 7L), decks.<MotiveCard>deck(DeckId.MOTIVE).cards().stream()
                .collect(groupingBy(MotiveCard::allegiance, counting()))); // 14 cards (A2.3.4)
    }

    // Their decks are filled by the setup of their objective, each card once.
    @Test
    void theObjectivesDecksHaveTheirCards() {
        assertEquals(8, MissionCard.values().length);    // A2.3.12
        assertEquals(35, AllyCard.values().length);      // A2.3.15
        assertEquals(7, CrossroadsCard.values().length); // A2.3.16
    }

    // "6 have one population, 2 have two population, 1 has a population and a fuel, 1 has a population and a morale and 2
    // have no losses" (rule A2.5.8)
    @Test
    void thereAre12CivilianShips() {
        val losses = DecksHolder.builder().build().civilianShips().cards().stream()
                .collect(groupingBy(ship -> List.of(ship.populationCost(), ship.fuelCost(), ship.moraleCost()), counting()));

        assertEquals(Map.of(List.of(1, 0, 0), 6L, List.of(2, 0, 0), 2L, List.of(1, 1, 0), 1L, List.of(1, 0, 1), 1L,
                List.of(0, 0, 0), 2L), losses);
    }

    // "These 16 tokens represent the vital systems that can be damaged" (rule A2.5.9): the six locations of Galactica with
    // the food and the fuel, Pegasus' four locations and the basestar's four.
    @Test
    void thereAre16DamageTokens() {
        val decks = DecksHolder.builder().build();

        assertEquals(8, decks.deck(DeckId.GALACTICA_DAMAGE).size());
        assertEquals(4, decks.deck(DeckId.PEGASUS_DAMAGE).size());
        assertEquals(4, decks.deck(DeckId.BASESTAR_DAMAGE).size());
    }

    private static long count(DecksHolder decks, CrisisCard card) {
        return decks.<CrisisCard>deck(DeckId.CRISIS).cards().stream().filter(card::equals).count();
    }
}
