package xyz.zlatanov.frakkintoasters.event.location.demetrius;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import static xyz.zlatanov.frakkintoasters.state.board.Location.CAPTAINS_CABIN;

// "Captain's Cabin": the player names a skill type, his own or not, and every player draws 1 card of it, the Cylons too.
public record CaptainsCabinEvent(int playerNumber, SkillCardColor color) implements LocationEvent {

    @Override
    public Location location() {
        return CAPTAINS_CABIN;
    }
}
