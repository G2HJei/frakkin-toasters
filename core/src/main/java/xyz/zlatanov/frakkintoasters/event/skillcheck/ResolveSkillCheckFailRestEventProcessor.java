package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;

public class ResolveSkillCheckFailRestEventProcessor extends EventProcessor<ResolveSkillCheckFailRestEvent> {

    @Override
    protected boolean isValid() {
        val skillCheck = game.activeSkillCheck();
        return skillCheck.result() == SkillCheckResult.FAIL && SkillCheckResultFollowups.failHasRest(skillCheck.type());
    }

    @Override
    public Followup process() {
        return new SkillCheckResultFollowups(game).failRest();
    }
}
