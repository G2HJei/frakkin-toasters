package xyz.zlatanov.frakkintoasters.event.deck;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.A_VERDICT_OF_GUILTY;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.DETENTE;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RAIDERS_INBOUND;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RETURN_TO_DUTY;

class PlaceCrisisCardsEventProcessorTest extends EventTestHarness<PlaceCrisisCardsEvent> {

    // The first of the top ones is drawn next; the first of the bottom ones lies above the others.
    @Test
    void theTopOnesOnTopTheOthersAtTheBottomEachInItsOrder() {
        crisisDeck.clear().addOnTop(A_VERDICT_OF_GUILTY);

        execute(new PlaceCrisisCardsEvent(1, List.of(DETENTE, RAIDERS_INBOUND), List.of(RETURN_TO_DUTY)));

        assertEquals(List.of(DETENTE, RAIDERS_INBOUND, A_VERDICT_OF_GUILTY, RETURN_TO_DUTY), crisisDeck.cards());
    }

    @Test
    void allAtTheBottom() {
        crisisDeck.clear().addOnTop(A_VERDICT_OF_GUILTY);

        execute(new PlaceCrisisCardsEvent(1, List.of(), List.of(DETENTE, RETURN_TO_DUTY)));

        assertEquals(List.of(A_VERDICT_OF_GUILTY, DETENTE, RETURN_TO_DUTY), crisisDeck.cards());
    }
}
