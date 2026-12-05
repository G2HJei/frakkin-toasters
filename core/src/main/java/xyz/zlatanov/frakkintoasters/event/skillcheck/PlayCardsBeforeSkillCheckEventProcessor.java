package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.HashSet;

public class PlayCardsBeforeSkillCheckEventProcessor extends EventProcessor<PlayCardsBeforeSkillCheckEvent> {

    @Override
    protected boolean isValid() {
        if (!holdsSkillCards(event.skillCards())) {
            return false;
        }
        if (!event.skillCards().isEmpty() && !player.isHuman()) {
            return false; // revealed Cylons can't use the abilities of Skill Cards (rules 6.1.2.3, 6.2.1)
        }
        if (!event.skillCards().isEmpty() && game.onMission()) {
            return false; // no card ability touches a mission (rule 9.9.3.1)
        }
        val playableBeforeSkillCheck = event.skillCards().stream()
                .map(SkillCard::type)
                .allMatch(SkillCardType::playableBeforeSkillCheck);
        val noDuplicates = event.skillCards().size() == new HashSet<>(event.skillCards()).size();
        val recklessAndRestoreOrderCards = event.skillCards().stream()
                .filter(c -> c.type().recklessOrRestoreOrder())
                .count();
        return playableBeforeSkillCheck
                && noDuplicates
                && recklessAndRestoreOrderCards <= 1;
    }

    @Override
    public Followup process() {
        ops.skillCheck().playBeforeSkillCheck(event.playerNumber(), event.skillCards());
        return Followup.NONE;
    }
}
