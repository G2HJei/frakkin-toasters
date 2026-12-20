package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;

import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RESISTANCE_BOMBINGS;

// Resistance Bombings (New Caprica crisis), the pass: the Admiral may pay 1 morale for the execution of a revealed Cylon
// or for 2 occupation forces destroyed.
// targetPlayerNumber: the Cylon player executed, null for the 2 occupation forces
@Source(crisisCard = RESISTANCE_BOMBINGS)
public record ResistanceBombingsPassEvent(int playerNumber, Integer targetPlayerNumber) implements PlayerEvent {
}
