package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;

public class ActivateOccupationForceEventProcessor extends EventProcessor<ActivateOccupationForceEvent> {

    /**
     * @return the player's pick of the token to activate. On a board without one the activation places one (rule 8.6.1.2)
     */
    public static Followup offer(GameView game, int playerNumber) {
        if (game.boards().newCaprica().occupationForcesInPlay() == 0) {
            return single(new PlaceOccupationForceEvent(OCCUPATION_AUTHORITY));
        }
        return one(NewCapricaBoardView.OCCUPATION_TRACK.stream()
                .filter(location -> game.boards().newCaprica().occupationForces(location) > 0)
                .map(location -> new ActivateOccupationForceEvent(playerNumber, location))
                .toArray(Event[]::new));
    }

    @Override
    protected boolean isValid() {
        return event.location() != null && game.boards().newCaprica().occupationForces(event.location()) > 0;
    }

    @Override
    public Followup process() {
        return ops.newCaprica().advanceOccupationForce(event.location()) ? single(new DestroyStackedShipEvent()) : NONE;
    }
}
