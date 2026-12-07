package xyz.zlatanov.frakkintoasters.event.deck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;

import java.util.List;

// The cards a player looked at go back on the Destination deck: top on top, the first of them highest, and bottom at the
// bottom, the first of them above the others (PutBack).
public record PlaceDestinationCardsEvent(int playerNumber, List<DestinationCard> top, List<DestinationCard> bottom) implements PlayerEvent {
    public PlaceDestinationCardsEvent {
        top = List.copyOf(top);
        bottom = List.copyOf(bottom);
    }
}
