package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// A card destroys 1 occupation force: its player picks the location where tokens stand in several, as they stand when
// it runs ("Resistance Bombings" destroys 2, one after the other).
public record OfferOccupationForceDestructionEvent(int playerNumber) implements PlayerEvent {
}
