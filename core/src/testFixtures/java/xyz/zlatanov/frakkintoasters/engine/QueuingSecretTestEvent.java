package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;

// A secret answer that queues an event, which no answer to a set of decisions may do. Test-only, like ScriptEvent.
public record QueuingSecretTestEvent(int playerNumber) implements PlayerEvent, SecretEvent {
}
