package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEvent;
import xyz.zlatanov.frakkintoasters.event.character.MysteriousIntuitionEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import static org.junit.jupiter.api.Assertions.*;

class AbilityPolicyTest extends PolicyHarness {

    private final AbilityPolicy policy = new AbilityPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // "Water Sabotaged" fails for 2 food: the last 2 here.
    @Test
    void aOncePerGamePassSavesTheLastFood() {
        food(2);
        game.startSkillCheck(SkillCheckType.WATER_SABOTAGED);

        assertEquals(new BotMove.Choose(0, null), move(choose(1, new MysteriousIntuitionEvent(1, true),
                new MysteriousIntuitionEvent(1, false), new NoOpEvent(1))));
    }

    // Before the Sleeper Agent phase a human may still become a Cylon: three cards aren't worth the use.
    @Test
    void aOncePerGameAbilityIsKeptEarlyForMoreThanCards() {
        assertEquals(new BotMove.Choose(1, null),
                move(choose(1, new FastLearnerEvent(1, SkillCardColor.TACTICS), new NoOpEvent(1))));
    }
}
