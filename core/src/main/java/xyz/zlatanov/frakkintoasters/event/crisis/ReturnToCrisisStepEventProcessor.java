package xyz.zlatanov.frakkintoasters.event.crisis;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.GameStep;

public class ReturnToCrisisStepEventProcessor extends EventProcessor<ReturnToCrisisStepEvent> {

    // The Activate Cylon Ships step does it, once the icons of this card have activated. A card resolved at "Caprica" is in
    // no Crisis step and has no such step: "Since this step doesn't exist, no additional crisis cards are drawn" (Zach
    // Tewalthomas in the BoardGameGeek FAQ), not even in the turn of a human whose "State of Emergency" it is.
    @Override
    public Followup process() {
        if (game.turn().step() == GameStep.CRISIS) {
            ops.returnToCrisisStep(true);
        }
        return Followup.NONE;
    }
}
