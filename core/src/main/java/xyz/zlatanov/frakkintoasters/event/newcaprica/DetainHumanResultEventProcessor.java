package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;
import static xyz.zlatanov.frakkintoasters.state.board.Location.MEDICAL_CENTER;

public class DetainHumanResultEventProcessor extends EventProcessor<DetainHumanResultEvent> {

    private static final int     HIGHEST_ROLL_TO_DETAIN = 3;
    private static final int     HIGHEST_ROLL_TO_INJURE = 7;
    public static final  RollFor ROLL_FOR               = RollFor.of(RollSource.DETAIN_HUMAN, DetainHumanResultEventProcessor::sendsTo);

    @Override
    protected boolean isValid() {
        return game.turn().dieRoll() != null && isPlayer(event.targetPlayerNumber());
    }

    @Override
    public Followup process() {
        return switch (sendsTo(game.turn().dieRoll().result())) {
            case DETENTION -> single(new SendToBrigEvent(event.targetPlayerNumber(), DETENTION));
            case MEDICAL_CENTER -> single(new SendToSickbayEvent(event.targetPlayerNumber()));
            case null, default -> NONE;
        };
    }

    // null: he stays
    private static Location sendsTo(int result) {
        if (result <= HIGHEST_ROLL_TO_DETAIN) {
            return DETENTION;
        }
        return result <= HIGHEST_ROLL_TO_INJURE ? MEDICAL_CENTER : null;
    }
}
