package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEvent;
import xyz.zlatanov.frakkintoasters.event.character.MysteriousIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.character.QuickFixEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.CALLANDRA_CALLY_TYROL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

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

    // "Scientific Research" made Engineering count, so Repair lies on the matching pile: 15 against Maximum Firepower's 3
    // leaves the check at 12 of 13. Cally's "Quick Fix" discards the card that holds it back, not the one that helps.
    @Test
    void quickFixDiscardsTheCardAgainstTheCheck() {
        ops.player(1).removeCharacter();
        player(1).character(CALLANDRA_CALLY_TYROL);
        food(2);
        val check = game.startSkillCheck(SkillCheckType.WATER_SABOTAGED);
        check.playedBefore(2, List.of(new SkillCard(2, SCIENTIFIC_RESEARCH))).revealPlayedBefore();
        val repair = new SkillCard(5, REPAIR);
        val firepower = new SkillCard(3, MAXIMUM_FIREPOWER);
        check.matchingPile().addOnTop(repair, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, EXECUTIVE_ORDER));
        check.nonMatchingPile().addOnTop(firepower);
        check.divideCards();

        assertEquals(new BotMove.Choose(1, null), move(choose(1, new QuickFixEvent(1, repair),
                new QuickFixEvent(1, firepower), new NoOpEvent(1))));
    }
}
