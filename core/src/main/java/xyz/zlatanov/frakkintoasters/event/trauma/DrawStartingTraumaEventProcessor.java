package xyz.zlatanov.frakkintoasters.event.trauma;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor.hasTrauma;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER;

public class DrawStartingTraumaEventProcessor extends EventProcessor<DrawStartingTraumaEvent> {

    static final int STARTING_TRAUMA = 3;

    @Override
    protected boolean isValid() {
        return hasTrauma(game, player.number());
    }

    // A disaster is shown, set aside and drawn again, then goes back into the pool: it executes nobody here.
    @Override
    public Followup process() {
        val trauma = ops.trauma();
        var kept = 0;
        while (kept < STARTING_TRAUMA) {
            val token = trauma.draw(player.number());
            if (token.isEmpty()) {
                break;
            }
            if (token.get() == DISASTER) {
                trauma.reveal(player.number(), DISASTER);
            } else {
                kept++;
            }
        }
        trauma.returnDisasters(player.number());
        return NONE;
    }
}
