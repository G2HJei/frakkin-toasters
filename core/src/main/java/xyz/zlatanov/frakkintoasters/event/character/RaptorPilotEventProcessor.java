package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceDestinationCardsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.PutBack;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.RAPTOR_PILOT;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CRISIS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;

public class RaptorPilotEventProcessor extends EventProcessor<RaptorPilotEvent> {

    @Override
    protected boolean isValid() {
        return player.hasAbility(RAPTOR_PILOT) && (event.deck() == CRISIS || event.deck() == DESTINATION);
    }

    // Only he learns the cards, so they are a CardsSeen until they go back, each on top or at the bottom.
    @Override
    public Followup process() {
        int n = player.number();
        val playerOps = ops.player(n);
        playerOps.useAbility(RAPTOR_PILOT);
        if (event.deck() == CRISIS) {
            val deck = game.crisisDeckToLookAt();
            val cards = List.of(playerOps.drawCrisisCard(deck), playerOps.drawCrisisCard(deck));
            playerOps.see(deck, cards);
            return PutBack.options(cards, (top, bottom) -> new PlaceCrisisCardsEvent(n, top, bottom));
        }
        val cards = List.of(playerOps.drawDestinationCard(), playerOps.drawDestinationCard());
        playerOps.see(DESTINATION, cards);
        return PutBack.options(cards, (top, bottom) -> new PlaceDestinationCardsEvent(n, top, bottom));
    }
}
