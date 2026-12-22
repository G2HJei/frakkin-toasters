package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.player.SendToBrigEventProcessor.canBeSentToBrig;

public class PresidentDetentionRollEventProcessor extends EventProcessor<PresidentDetentionRollEvent> {

    // Whom "Detention" can't take any more doesn't roll (choices.md): he is there already, or his own card sent him.
    @Override
    public Followup process() {
        return player.character() == event.president() && canBeSentToBrig(game, player.number())
                ? rollDie(player.number(), PresidentDetentionResultEventProcessor.ROLL_FOR, new PresidentDetentionResultEvent(player.number()))
                : NONE;
    }
}
