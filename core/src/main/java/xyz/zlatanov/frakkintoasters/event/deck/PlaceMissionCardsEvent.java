package xyz.zlatanov.frakkintoasters.event.deck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;

import java.util.List;

// The cards a player looked at go back on the Mission deck: top on top, the first of them highest, and bottom at the
// bottom, the first of them above the others (PutBack).
public record PlaceMissionCardsEvent(int playerNumber, List<MissionCard> top, List<MissionCard> bottom) implements PlayerEvent {
    public PlaceMissionCardsEvent {
        top = List.copyOf(top);
        bottom = List.copyOf(bottom);
    }
}
