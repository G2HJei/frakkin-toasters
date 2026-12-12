package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

// A player who played no token picks his card's result as it is revealed (rule 15.3.3): BENEVOLENT for the upper one.
public record ChooseCrossroadsResultEvent(int playerNumber, TraumaToken result) implements PlayerEvent {
}
