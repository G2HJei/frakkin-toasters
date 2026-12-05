package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;

import static xyz.zlatanov.frakkintoasters.state.board.Location.HYBRID_TANK;

// "Hybrid Tank": for its cost (RebelBasestarCost), the player looks at the top 5 Crisis Cards and puts them back in the
// order he likes (ReorderTopCrisisCardsEvent).
public record HybridTankEvent(int playerNumber, SuperCrisisCard superCrisisCard) implements LocationEvent {

    @Override
    public Location location() {
        return HYBRID_TANK;
    }
}
