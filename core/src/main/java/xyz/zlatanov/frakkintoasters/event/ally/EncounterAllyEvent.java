package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;

// The player encounters the ally in his location at the end of his Movement step (rule 8.3.6).
public record EncounterAllyEvent(int playerNumber, AllyCard card) implements PlayerEvent {
}
