package xyz.zlatanov.frakkintoasters.event.action.title;

import xyz.zlatanov.frakkintoasters.event.ActionEvent;

// The Admiral's action once Galactica is in orbit around New Caprica: it leaves, and the game ends (rule 14.6).
public record OrderGalacticaToLeaveEvent(int playerNumber) implements ActionEvent {
}
