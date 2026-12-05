package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;

public record PlaceMissionCardOnTopEvent(int playerNumber, MissionCard card) implements PlayerEvent {
}
