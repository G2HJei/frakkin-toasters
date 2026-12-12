package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;

// What the die roll of an ally's result does, once the roll and its interrupts are over.
public record ResolveAllyRollEvent(AllyCard card) implements Event {
}
