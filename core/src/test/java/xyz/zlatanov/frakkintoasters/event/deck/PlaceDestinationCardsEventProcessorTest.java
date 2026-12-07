package xyz.zlatanov.frakkintoasters.event.deck;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.BARREN_PLANET;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.DEEP_SPACE;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.ICY_MOON;

class PlaceDestinationCardsEventProcessorTest extends EventTestHarness<PlaceDestinationCardsEvent> {

    @Test
    void oneOnTopTheOtherAtTheBottom() {
        destinationDeck.clear().addOnTop(BARREN_PLANET);

        execute(new PlaceDestinationCardsEvent(1, List.of(ICY_MOON), List.of(DEEP_SPACE)));

        assertEquals(List.of(ICY_MOON, BARREN_PLANET, DEEP_SPACE), destinationDeck.cards());
    }
}
