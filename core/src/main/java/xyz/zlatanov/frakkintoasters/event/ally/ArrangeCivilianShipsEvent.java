package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

import java.util.List;

/**
 * Anastasia "Dee" Dualla's upper result: the player looks at every civilian ship on the board, then moves any of them,
 * one at a time, each to an adjacent area. It offers the moves left as it runs, each followed by the next offer.
 *
 * @param movedShipIds the ships moved so far; empty at first, when he looks at them
 */
public record ArrangeCivilianShipsEvent(int playerNumber, List<Integer> movedShipIds) implements PlayerEvent {

    public ArrangeCivilianShipsEvent {
        movedShipIds = movedShipIds == null ? null : List.copyOf(movedShipIds);
    }
}
