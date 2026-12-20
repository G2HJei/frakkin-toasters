package xyz.zlatanov.frakkintoasters.event.deck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CRISIS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.MISSION;

public class LookAtTopCardEventProcessor extends EventProcessor<LookAtTopCardEvent> {

    @Override
    protected boolean isValid() {
        return isPlayer(event.playerNumber())
                && (event.deck() == CRISIS || event.deck() == DESTINATION || event.deck() == MISSION);
    }

    // Only the player learns the card, so it is a CardsSeen until it goes back.
    @Override
    public Followup process() {
        val playerOps = ops.player(event.playerNumber());
        int n = event.playerNumber();
        if (event.deck() == CRISIS) {
            val deck = game.crisisDeckToLookAt();
            val card = List.of(playerOps.drawCrisisCard(deck));
            playerOps.see(deck, card);
            return PutBack.options(card, (top, bottom) -> new PlaceCrisisCardsEvent(n, top, bottom));
        }
        if (event.deck() == MISSION) {
            val card = List.of(playerOps.drawMissionCard());
            playerOps.see(MISSION, card);
            return PutBack.options(card, (top, bottom) -> new PlaceMissionCardsEvent(n, top, bottom));
        }
        val card = List.of(playerOps.drawDestinationCard());
        playerOps.see(DESTINATION, card);
        return PutBack.options(card, (top, bottom) -> new PlaceDestinationCardsEvent(n, top, bottom));
    }
}
