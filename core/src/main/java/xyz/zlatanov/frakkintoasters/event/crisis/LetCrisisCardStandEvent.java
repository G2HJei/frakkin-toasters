package xyz.zlatanov.frakkintoasters.event.crisis;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

// Starbuck doesn't discard the Crisis Card the current player drew: his "Delusional Intuition" draws, then it resolves.
public record LetCrisisCardStandEvent(CrisisCard card) implements Event {
}
