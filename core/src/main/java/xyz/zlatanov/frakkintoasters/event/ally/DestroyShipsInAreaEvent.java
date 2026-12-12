package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// The space area an ally's result clears: 2 raiders for Brendan "Hot Dog" Costanza, every Cylon ship for Leoben Conoy.
public record DestroyShipsInAreaEvent(int playerNumber, AllyCard card, Location area) implements PlayerEvent {
}
