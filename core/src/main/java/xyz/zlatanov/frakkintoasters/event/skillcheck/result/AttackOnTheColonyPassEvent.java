package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import xyz.zlatanov.frakkintoasters.event.Event;

// "Attack on the Colony" passed: the basestars leave the main board, and one of them leaves the game.
public record AttackOnTheColonyPassEvent() implements Event {
}
