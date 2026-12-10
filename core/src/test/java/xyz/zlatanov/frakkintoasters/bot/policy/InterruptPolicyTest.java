package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterStrengthTotaled;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;

class InterruptPolicyTest extends PolicyHarness {

    private static final SkillCard DECLARE = new SkillCard(1, DECLARE_EMERGENCY);

    private final InterruptPolicy policy = new InterruptPolicy();

    // "Water Sabotaged" (13) totaled at 12: "Declare Emergency" makes it pass, which saves the last 2 food.
    private void oneShortOfAPass(int food) {
        food(food);
        game.startSkillCheck(SkillCheckType.WATER_SABOTAGED).totalStrength(12);
        ops.interrupts().openWindow(new AfterStrengthTotaled());
    }

    @Test
    void aHumanDeclaresAnEmergencyThatSavesTheFleet() {
        oneShortOfAPass(2);
        hand(1, DECLARE);
        val situation = decide(1, PlayInterruptCardEvent.class);

        val proposal = policy.propose(situation).orElseThrow();

        assertEquals(new BotMove.Submit(PlayInterruptCardEvent.play(1, DECLARE)), proposal.move());
        assertTrue(Bot.listed(situation, proposal.move()));
    }

    @Test
    void aHiddenCylonLeavesTheEmergencyToTheDefaultsPass() {
        hiddenCylon(1);
        oneShortOfAPass(2);
        hand(1, DECLARE);

        assertTrue(policy.propose(decide(1, PlayInterruptCardEvent.class)).isEmpty());
    }
}
