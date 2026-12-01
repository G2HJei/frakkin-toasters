package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Political Prowess - color: POLITICS, values: 6
// Play before making a skill check triggered by a location. Do not make the skill check; instead, it automatically
// passes or fails (your choice).
// The choice of the player whose card stood in its interrupt window, which discarded the card.
public record PoliticalProwessEvent(int playerNumber, boolean pass) implements PlayerEvent {
}
