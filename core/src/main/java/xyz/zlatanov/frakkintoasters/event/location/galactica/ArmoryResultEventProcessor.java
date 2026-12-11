package xyz.zlatanov.frakkintoasters.event.location.galactica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyCenturionEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class ArmoryResultEventProcessor extends EventProcessor<ArmoryResultEvent> {

    public static final int LOWEST_ROLL_TO_DESTROY = 7;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.ARMORY, ArmoryResultEventProcessor::destroys);

    @Override
    protected boolean isValid() {
        return galacticaBoard.boardingPartyTrack().keySet().stream().anyMatch(c -> c.id() == event.centurionId());
    }

    @Override
    public Followup process() {
        return destroys(game.turn().dieRoll().result()) ? single(new DestroyCenturionEvent(event.centurionId())) : NONE;
    }

    private static boolean destroys(int result) {
        return result >= LOWEST_ROLL_TO_DESTROY;
    }
}
