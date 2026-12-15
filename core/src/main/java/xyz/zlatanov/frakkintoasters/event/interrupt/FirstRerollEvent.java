package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;

// When "FTL Operator" and "ECO Officer" would both reroll the die, the current player decides who rerolls first; the
// other may still reroll the new roll (FAQ).
public record FirstRerollEvent(CharacterAbility ability) implements Event {
}
