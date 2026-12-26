package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.ActivateViperEventProcessor.activate;
import static xyz.zlatanov.frakkintoasters.event.ActivateViperEventProcessor.isValidActivation;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.PILOTING;

public class ProtectTheFleetEventProcessor extends EventProcessor<ProtectTheFleetEvent> {

    private static final int PILOTING_STRENGTH_NEEDED = 3;

    @Override
    protected boolean isValid() {
        if (event.activation() == null) {
            return true; // the player may decline
        }
        return mayActivate(game)
                && isValidActivation(game, event.activation(), fighter -> fighter.pilot() == null, true);
    }

    @Override
    public Followup process() {
        return event.activation() == null ? NONE : activate(ops, event.playerNumber(), event.activation());
    }

    /**
     * Whether the check holds the piloting strength the card asks for, and Galactica is there (rule 14.4).
     */
    public static boolean mayActivate(GameView game) {
        val skillCheck = game.activeSkillCheck();
        val pilotingStrength = skillCheck.dividedCards().stream()
                .filter(card -> card.type().color() == PILOTING)
                .mapToInt(skillCheck::cardValue)
                .sum();
        return !game.galacticaAway() && pilotingStrength >= PILOTING_STRENGTH_NEEDED;
    }
}
