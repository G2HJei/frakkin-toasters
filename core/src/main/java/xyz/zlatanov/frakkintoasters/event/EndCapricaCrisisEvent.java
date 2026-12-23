package xyz.zlatanov.frakkintoasters.event;

// The Crisis Card chosen at "Caprica" is resolved, with what replaced it ("Secret Destiny"): the turn's cards from the index
// on.
public record EndCapricaCrisisEvent(int firstCard) implements Event {
}
