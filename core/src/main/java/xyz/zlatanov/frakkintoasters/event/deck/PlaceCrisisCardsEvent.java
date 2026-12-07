package xyz.zlatanov.frakkintoasters.event.deck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import java.util.List;

// The cards a player looked at go back on the Crisis deck: top on top, the first of them highest, and bottom at the
// bottom, the first of them above the others (PutBack).
public record PlaceCrisisCardsEvent(int playerNumber, List<CrisisCard> top, List<CrisisCard> bottom) implements PlayerEvent {
    public PlaceCrisisCardsEvent {
        top = List.copyOf(top);
        bottom = List.copyOf(bottom);
    }
}
