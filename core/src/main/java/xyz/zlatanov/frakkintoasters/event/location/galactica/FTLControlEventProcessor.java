package xyz.zlatanov.frakkintoasters.event.location.galactica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Set;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.track.JumpPreparation.MINUS_1;
import static xyz.zlatanov.frakkintoasters.state.track.JumpPreparation.MINUS_3;

public class FTLControlEventProcessor extends LocationActionProcessor<FTLControlEvent> {

    private static final Set<JumpPreparation> OUT_OF_THE_RED_ZONE = Set.of(MINUS_3, MINUS_1);

    // In orbit around New Caprica the track isn't used (rule 8.7.2): the Admiral's order to leave is the only jump.
    public static boolean canAct(GameView game) {
        return OUT_OF_THE_RED_ZONE.contains(game.boards().galactica().jumpPreparation()) && !game.galacticaInOrbit();
    }

    // "The current player rolls the die" (rule 12.2), also for the target of his "Executive Order" (Corey Konieczka in the
    // BoardGameGeek FAQ), unlike at any other location.
    @Override
    protected Followup act() {
        val roller = game.turn().currentPlayerNumber();
        return rollDie(new BeforeDieRoll(FTLControlResultEventProcessor.ROLL_FOR, roller), new AfterFtlControlRoll(),
                new FTLControlResultEvent()); // "FTL Operator" may reroll it
    }
}
