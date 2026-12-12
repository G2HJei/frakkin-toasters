package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Damaged vipers back to the "Reserves", the lowest ids first: up to 4 for Chief Galen Tyrol, 3 for Diana "Hardball"
// Seelix.
public record RepairDamagedVipersEvent(int playerNumber, int count) implements PlayerEvent {
}
