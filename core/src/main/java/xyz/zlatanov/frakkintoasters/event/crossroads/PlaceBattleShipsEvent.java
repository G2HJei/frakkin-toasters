package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

/**
 * The current player's choice of where a battle's basestars, raiders or vipers go when too few are left for both areas
 * (rules 13.4, 14.5 and 15.2).
 *
 * @param otherLocation {@code null} when they all go to the first location
 */
public record PlaceBattleShipsEvent(ShipType shipType, Location location, int count, Location otherLocation, int otherCount)
        implements Event {
}
