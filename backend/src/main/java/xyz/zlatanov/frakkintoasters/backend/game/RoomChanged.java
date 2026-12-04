package xyz.zlatanov.frakkintoasters.backend.game;

import java.util.UUID;

/**
 * The room of a game changed for everyone at its table: its seats, observers, votes, who is online, or its status. An
 * application event, published once the change is committed, so the table hears of it over its socket.
 */
public record RoomChanged(UUID gameBundleId) {
}
