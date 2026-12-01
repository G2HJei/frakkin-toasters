package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;

// A secret decision with two answers, as a player who holds an interrupt card has: he plays it or not. Test-only, like
// ScriptEvent.
public record SecretTestEvent(int playerNumber, boolean playsACard) implements PlayerEvent, SecretEvent {
}
