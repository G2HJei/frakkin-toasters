package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ASSIGN_CHIEF_OF_STAFF;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;

public class UseChiefOfStaffEventProcessor extends EventProcessor<UseChiefOfStaffEvent> {

    @Override
    protected boolean isValid() {
        return game.quorumCardHolder(ASSIGN_CHIEF_OF_STAFF).equals(Optional.of(event.playerNumber()))
                && game.activeSkillCheck() != null
                && !game.onMission();
    }

    // When Politics doesn't count positive already, and not on a mission, which no card ability touches (rule 9.9.3.1).
    static boolean canUse(GameView game) {
        val type = game.activeSkillCheck().type();
        return !type.skillCheckColors().contains(POLITICS) && !type.isMission();
    }

    @Override
    public Followup process() {
        ops.skillCheck().makePoliticsCountPositive();
        ops.titles().discardFromPlay(ASSIGN_CHIEF_OF_STAFF);
        return Followup.NONE;
    }
}
