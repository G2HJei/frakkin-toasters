package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crossroads.CrossroadsPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.NewCapricaPhaseEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class ObjectiveInstructionsEventProcessor extends EventProcessor<ObjectiveInstructionsEvent> {

    @Override
    protected boolean isValid() {
        return event.distanceBefore() >= 0 && event.distanceBefore() <= game.distanceTraveled();
    }

    /**
     * The Ionian Nebula's Crossroads phase begins as the distance first reaches 8 (rule 15), once: at a jump it replaces
     * the Reset step.
     */
    public static boolean crossroadsBegins(GameView game, int distanceBefore) {
        val distance = game.objective().crossroadsDistance();
        return distance != null && game.crossroads() == null
                && distanceBefore < distance && game.distanceTraveled() >= distance;
    }

    /**
     * The New Caprica phase begins as the distance first reaches 7 (rule 14), once: at a jump its setup resets the jump
     * track in place of the Reset step (rule 14.2 step 7).
     */
    public static boolean newCapricaBegins(GameView game, int distanceBefore) {
        val distance = game.objective().newCapricaDistance();
        return distance != null && !game.boards().newCaprica().inPlay()
                && distanceBefore < distance && game.distanceTraveled() >= distance;
    }

    /**
     * @return whether the distance reached begins a phase that resets the jump track itself
     */
    public static boolean phaseResetsJumpTrack(GameView game, int distanceBefore) {
        return crossroadsBegins(game, distanceBefore) || newCapricaBegins(game, distanceBefore);
    }

    @Override
    public Followup process() {
        val distance = game.objective().sleeperAgentDistance();
        val crossed = event.distanceBefore() < distance && game.distanceTraveled() >= distance;
        val sleeperAgents = crossed ? single(new SleeperAgentPhaseEvent()) : NONE;
        if (crossroadsBegins(game, event.distanceBefore())) {
            return sleeperAgents == NONE ? single(new CrossroadsPhaseEvent()) : all(sleeperAgents, single(new CrossroadsPhaseEvent()));
        }
        if (newCapricaBegins(game, event.distanceBefore())) {
            return sleeperAgents == NONE ? single(new NewCapricaPhaseEvent()) : all(sleeperAgents, single(new NewCapricaPhaseEvent()));
        }
        return sleeperAgents;
    }
}
