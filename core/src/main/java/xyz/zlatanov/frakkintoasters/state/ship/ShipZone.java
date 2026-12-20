package xyz.zlatanov.frakkintoasters.state.ship;

public enum ShipZone {
    CYLON_SUPPLY,
    CENTURION_SUPPLY,
    CIVILIAN_DECK,
    RESERVES,
    HUMAN_SUPPLY, // the assault raptors the humans haven't built yet
    DAMAGED,
    GALACTICA_SPACE,
    CYLON_FLEET_SPACE,
    BOARDING_PARTY,
    REMOVED,
    // the New Caprica board's boxes, stacks of civilian ships: an added one goes on top (rules 14.2, 14.3)
    LOCKED_CIVILIAN_SHIPS,
    PREPARED_CIVILIAN_SHIPS
}
