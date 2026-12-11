package xyz.zlatanov.frakkintoasters.event.action.quorum;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.lose;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.RELEASE_CYLON_MUGSHOTS;

public class ReleaseCylonMugshotsResultEventProcessor extends EventProcessor<ReleaseCylonMugshotsResultEvent> {

    private static final int HIGHEST_ROLL_TO_LOSE = 3;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.RELEASE_CYLON_MUGSHOTS,
            ReleaseCylonMugshotsResultEventProcessor::loses);

    @Override
    public Followup process() {
        ops.titles().discardPlayedQuorumCard(RELEASE_CYLON_MUGSHOTS);
        return loses(game.turn().dieRoll().result()) ? single(lose(MORALE, 1)) : NONE;
    }

    private static boolean loses(int result) {
        return result <= HIGHEST_ROLL_TO_LOSE;
    }
}
