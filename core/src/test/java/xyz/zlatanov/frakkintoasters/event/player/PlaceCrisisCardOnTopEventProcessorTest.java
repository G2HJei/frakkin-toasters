package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.A_VERDICT_OF_GUILTY;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.DETENTE;

class PlaceCrisisCardOnTopEventProcessorTest extends EventTestHarness<PlaceCrisisCardOnTopEvent> {

    @Test
    void shouldPlaceCardOnTop() {
        crisisDeck.clear().addOnTop(A_VERDICT_OF_GUILTY);
        execute(new PlaceCrisisCardOnTopEvent(1, DETENTE));
        assertEquals(DETENTE, crisisDeck.cards().getFirst());
    }
}