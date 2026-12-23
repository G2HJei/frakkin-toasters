package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.event.newcaprica.ActivateOccupationForceEventProcessor;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PlaceOccupationForceEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.takesCylonAction;
import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;

public class OccupationAuthorityCylonEventProcessor extends LocationActionProcessor<OccupationAuthorityCylonEvent> {

    @Override
    protected boolean isValidAction() {
        return takesCylonAction(game, player);
    }

    @Override
    protected Followup act() {
        return allOf(ActivateOccupationForceEventProcessor.offer(game, player.number()),
                single(new PlaceOccupationForceEvent(OCCUPATION_AUTHORITY)));
    }
}
