package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.Event;

// One Crossroads Card to each player, from the current player on, and the token picks (rule 15.3.3).
public record DealCrossroadsCardsEvent() implements Event {
}
