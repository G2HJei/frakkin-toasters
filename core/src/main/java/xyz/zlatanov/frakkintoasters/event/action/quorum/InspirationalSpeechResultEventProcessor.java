package xyz.zlatanov.frakkintoasters.event.action.quorum;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.action.quorum.FoodRationingResultEventProcessor.gainOnSix;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.INSPIRATIONAL_SPEECH;

public class InspirationalSpeechResultEventProcessor extends EventProcessor<InspirationalSpeechResultEvent> {

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.INSPIRATIONAL_SPEECH,
            FoodRationingResultEventProcessor::gains);

    @Override
    public Followup process() {
        return gainOnSix(game, ops, INSPIRATIONAL_SPEECH, MORALE);
    }
}
