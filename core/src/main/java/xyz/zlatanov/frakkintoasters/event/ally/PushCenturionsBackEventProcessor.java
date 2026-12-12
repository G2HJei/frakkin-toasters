package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

public class PushCenturionsBackEventProcessor extends EventProcessor<PushCenturionsBackEvent> {

    static boolean canPushBack(GameView game) {
        return game.boards().galactica().boardingPartyTrack().values().stream().anyMatch(pos -> pos != BoardingParty.START);
    }

    @Override
    protected boolean isValid() {
        return canPushBack(game);
    }

    @Override
    public Followup process() {
        ops.galactica().pushBackBoardingParty();
        return Followup.NONE;
    }
}
