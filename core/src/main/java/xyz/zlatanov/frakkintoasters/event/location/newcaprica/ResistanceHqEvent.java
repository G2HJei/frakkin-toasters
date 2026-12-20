package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.RESISTANCE_HQ;

// Resistance HQ (New Caprica location) - skill check difficulty: 7, colors: LEADERSHIP, TACTICS, TREACHERY
// Human Action: Choose a character on New Caprica, human or Cylon, and pass this skill check to execute him.
public record ResistanceHqEvent(int playerNumber, int targetPlayer) implements LocationEvent {

    @Override
    public Location location() {
        return RESISTANCE_HQ;
    }
}
