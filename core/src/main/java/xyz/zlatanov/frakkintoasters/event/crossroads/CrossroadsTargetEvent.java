package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

// The player a Crossroads Card's result lets him pick: "Testimony", "Strange Music"'s lower result, "The Opera House"'s
// upper one.
public record CrossroadsTargetEvent(int playerNumber, CrossroadsCard card, TraumaToken result, int targetPlayerNumber)
        implements PlayerEvent {
}
