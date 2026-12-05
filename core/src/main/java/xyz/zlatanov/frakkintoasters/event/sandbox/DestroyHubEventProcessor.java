package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.cylon.FlipCylonOverlayEventProcessor;

public class DestroyHubEventProcessor extends EventProcessor<DestroyHubEvent> {

    @Override
    protected boolean isValid() {
        return FlipCylonOverlayEventProcessor.canFlip(game);
    }

    @Override
    public Followup process() {
        ops.galactica().flipCylonOverlay();
        return Followup.NONE;
    }
}
