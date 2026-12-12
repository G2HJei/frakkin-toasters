package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Event;

// Adds tokens of each kind to the trauma pool, so a test knows what a draw gives.
public record FillTraumaPoolEvent(int benevolent, int antagonistic, int disaster) implements Event {
}
