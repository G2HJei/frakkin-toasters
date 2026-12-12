package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.event.Event;

// A basestar's third damage, after an alternate token's effect resolved (rule A2.5.10).
public record DestroyBasestarEvent(int basestarId) implements Event {
}
