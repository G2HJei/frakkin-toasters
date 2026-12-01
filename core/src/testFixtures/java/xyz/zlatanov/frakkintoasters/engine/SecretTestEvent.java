package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;

// A secret decision, as a player who may hold an interrupt card has: he plays it or not. His miracle token stands for
// the card, so without it his only answer is the pass. Test-only, like ScriptEvent.
public record SecretTestEvent(int playerNumber, boolean playsACard) implements PlayerEvent, SecretEvent {
}
