package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

// One of his trauma tokens face down beside his Crossroads Card (rule 15.3.3), all players at once.
public record PlayCrossroadsTokenEvent(int playerNumber, TraumaToken token) implements PlayerEvent, SecretEvent {
}
