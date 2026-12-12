package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;

// The player of an ally's result picks another player for it: Helena Cain's execution, Saul Tigh's "Brig", Gaius
// Baltar's look at a Loyalty Card.
public record AllyTargetEvent(int playerNumber, AllyCard card, int targetPlayerNumber) implements PlayerEvent {
}
