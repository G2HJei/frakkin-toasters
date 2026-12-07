package xyz.zlatanov.frakkintoasters.event.deck;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.CardsSeen;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.DEEP_SPACE;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.DETENTE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;

class LookAtTopCardEventProcessorTest extends EventTestHarness<LookAtTopCardEvent> {

    // Only the player learns the card.
    @Test
    void theTopCrisisCardGoesBackOnTopOrBottom() {
        crisisDeck.nextCard(DETENTE);

        execute(new LookAtTopCardEvent(1, CRISIS));

        assertFollowup(one(new PlaceCrisisCardsEvent(1, List.of(DETENTE), List.of()),
                new PlaceCrisisCardsEvent(1, List.of(), List.of(DETENTE))));
        assertTrue(journal.facts().contains(new CardsSeen(1, CRISIS, List.of(DETENTE))));
    }

    @Test
    void theTopDestinationCardGoesBackOnTopOrBottom() {
        destinationDeck.nextCard(DEEP_SPACE);

        execute(new LookAtTopCardEvent(1, DESTINATION));

        assertFollowup(one(new PlaceDestinationCardsEvent(1, List.of(DEEP_SPACE), List.of()),
                new PlaceDestinationCardsEvent(1, List.of(), List.of(DEEP_SPACE))));
    }

    @Test
    void onlyTheCrisisOrTheDestinationDeck() {
        assertInvalid(new LookAtTopCardEvent(1, POLITICS));
    }
}
