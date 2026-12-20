package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.ActionEvent;

// Action, printed on the New Caprica board for every Cylon player there: detain a human in his location, where an
// occupation force has to stand too (rule 8.4.2). Roll a die: on 1 to 3 the human goes to "Detention", on 4 to 7 to the
// "Medical Center" (FAQ errata).
public record DetainHumanEvent(int playerNumber, int targetPlayerNumber) implements ActionEvent {
}
