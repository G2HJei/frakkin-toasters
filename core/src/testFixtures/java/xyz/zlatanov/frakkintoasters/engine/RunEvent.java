package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The answer of a test to the pause its game idles at: what the engine plays next, before it idles again.
public record RunEvent(int playerNumber, Followup followup) implements PlayerEvent {
}
