package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class PlaceMissionCardOnTopEventProcessor extends EventProcessor<PlaceMissionCardOnTopEvent> {

    @Override
    public Followup process() {
        ops.player(event.playerNumber()).placeMissionCardOnTop(event.card());
        return Followup.NONE;
    }
}
