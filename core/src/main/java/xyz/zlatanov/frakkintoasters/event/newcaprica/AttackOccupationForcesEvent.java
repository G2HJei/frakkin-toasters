package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.ActionEvent;

// Action, printed on the New Caprica board for every human player there: attack the occupation forces in his location
// (rule 8.4.2). Roll a die: on 5 or more one of them is destroyed.
public record AttackOccupationForcesEvent(int playerNumber) implements ActionEvent {
}
