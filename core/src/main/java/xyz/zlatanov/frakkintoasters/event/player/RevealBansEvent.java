package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.Event;

// Every player's bans are turned up at once and count from now on, but for one that would leave somebody without a
// character to choose.
public record RevealBansEvent() implements Event {
}
