package xyz.zlatanov.frakkintoasters.event.deck;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.DETENTE;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RAIDERS_INBOUND;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RETURN_TO_DUTY;

class PutBackTest {

    private static Followup options(CrisisCard... cards) {
        return PutBack.options(List.of(cards), (top, bottom) -> place(top, bottom));
    }

    private static PlaceCrisisCardsEvent place(List<CrisisCard> top, List<CrisisCard> bottom) {
        return new PlaceCrisisCardsEvent(1, top, bottom);
    }

    // "...then place them on the top or bottom of the deck in any order": each card on either end, in every order.
    @Test
    void everyCardOnEitherEndInEveryOrder() {
        assertEquals(one(
                place(List.of(RAIDERS_INBOUND, DETENTE), List.of()),
                place(List.of(DETENTE, RAIDERS_INBOUND), List.of()),
                place(List.of(DETENTE), List.of(RAIDERS_INBOUND)),
                place(List.of(RAIDERS_INBOUND), List.of(DETENTE)),
                place(List.of(), List.of(RAIDERS_INBOUND, DETENTE)),
                place(List.of(), List.of(DETENTE, RAIDERS_INBOUND))), options(RAIDERS_INBOUND, DETENTE));
    }

    @Test
    void threeCardsGoBackInTwentyFourWays() {
        assertEquals(24, ((Followup.OneOf) options(RAIDERS_INBOUND, RETURN_TO_DUTY, DETENTE)).options().size());
    }

    @Test
    void equalCardsAreOneWay() {
        assertEquals(one(
                place(List.of(DETENTE, DETENTE), List.of()),
                place(List.of(DETENTE), List.of(DETENTE)),
                place(List.of(), List.of(DETENTE, DETENTE))), options(DETENTE, DETENTE));
    }

    @Test
    void oneCardOnTopOrAtTheBottom() {
        assertEquals(one(place(List.of(DETENTE), List.of()), place(List.of(), List.of(DETENTE))), options(DETENTE));
    }

    @Test
    void noCardsNoChoice() {
        assertEquals(NONE, options());
    }
}
