package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER;

public class TraumaDisasterEventProcessor extends EventProcessor<TraumaDisasterEvent> {

    @Override
    protected boolean isValid() {
        return event.left() >= 0 && player.trauma().contains(DISASTER);
    }

    // A human is executed: an unrevealed Cylon too, which reveals him, and an Infiltrating Cylon Leader (choices.md). His
    // draw stops there: a new character draws his own 3 (rule 7.6). A Cylon draws 2 more, the disaster set aside until
    // his draw is over, so the other one may come up and make him draw again.
    @Override
    public Followup process() {
        if (player.isHuman()) {
            ops.trauma().returnDisasters(player.number());
            return single(new ExecuteEvent(player.number()));
        }
        return single(new DrawTraumaEvent(player.number(), event.left() + 2));
    }
}
