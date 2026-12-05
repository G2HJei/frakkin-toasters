package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class RescueHeraPassEventProcessor extends EventProcessor<RescueHeraPassEvent> {

    @Override
    public Followup process() {
        for (val human : playersFrom(game, game.turn().currentPlayerNumber())) {
            if (human.isHuman() && !human.hasMiracleToken()) {
                ops.player(human.number()).gainMiracleToken();
            }
        }
        return Followup.NONE;
    }
}
