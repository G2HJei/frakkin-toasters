package xyz.zlatanov.frakkintoasters.event.location.cylon;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The rest of "Hub Destroyed"'s action, once its 3 Skill Cards are discarded: a Super Crisis Card, then the "Cylon Fleet".
public record HubDestroyedDrawEvent(int playerNumber) implements PlayerEvent {
}
