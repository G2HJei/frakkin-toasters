package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.board.Location.HYBRID_TANK;

// The new order of the top Crisis Cards, the first on top. It has to hold the cards that are there.
@Source(location = HYBRID_TANK)
public record ReorderTopCrisisCardsEvent(int playerNumber, List<CrisisCard> order) implements PlayerEvent {
}
