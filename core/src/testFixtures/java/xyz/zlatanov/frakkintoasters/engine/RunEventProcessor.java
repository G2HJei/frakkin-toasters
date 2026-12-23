package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;

public class RunEventProcessor extends EventProcessor<RunEvent> {

    @Override
    public Followup process() {
        return allOf(event.followup(), single(new PlayerDecisionEvent<>(event.playerNumber(), RunEvent.class)));
    }
}
