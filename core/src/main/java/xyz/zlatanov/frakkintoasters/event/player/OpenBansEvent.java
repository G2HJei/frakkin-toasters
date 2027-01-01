package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.Event;

// A game option (GameOptions.bansPerPlayer): before the characters are chosen, every player bans so many, all at once
// and in secret, and RevealBansEvent turns the bans up.
public record OpenBansEvent(int bansEach) implements Event {
}
