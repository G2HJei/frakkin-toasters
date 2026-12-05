package xyz.zlatanov.frakkintoasters.event.location.cylon;

import xyz.zlatanov.frakkintoasters.event.Event;

// The Cylon Locations overlay turns to its "Hub Destroyed" side (rule 9.5.1). Only "Destroy the Hub" turns it.
public record FlipCylonOverlayEvent() implements Event {
}
