package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;

public class PresidentDetentionResultEventProcessor extends EventProcessor<PresidentDetentionResultEvent> {

    static final int HIGHEST_ROLL_TO_DETAIN = 3;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.PRESIDENT_DETENTION, result -> result <= HIGHEST_ROLL_TO_DETAIN);

    @Override
    protected boolean isValid() {
        return game.turn().dieRoll() != null;
    }

    @Override
    public Followup process() {
        return game.turn().dieRoll().result() <= HIGHEST_ROLL_TO_DETAIN
                ? single(new SendToBrigEvent(player.number(), DETENTION))
                : NONE;
    }
}
