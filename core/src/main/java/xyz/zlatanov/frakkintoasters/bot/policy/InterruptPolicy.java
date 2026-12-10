package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckProjection;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The interrupt windows (bots plan, "Cards before a check"): "Declare Emergency" when the result it brings is worth
 * the card to the seat's side, a human's for a pass that helps the humans, a hidden Cylon's for one that hurts them.
 * Every other window is the default's to pass.
 */
public final class InterruptPolicy implements Policy {

    public static final String NAME = "interrupt";

    // "Declare Emergency": the difficulty drops by 2, never the partial pass number
    private static final int    DECLARE_EMERGENCY_REDUCTION = 2;
    // what a card played for its ability is worth against its strength alone
    private static final double ABILITY                     = 2;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        val active = situation.projection().skillCheck();
        if (decide == null || decide.action() != PlayInterruptCardEvent.class || situation.side() == Side.CYLON_LEADER
                || active == null || active.totalStrength() == null || active.result() != null) {
            return Optional.empty();
        }
        val hand = situation.me().skillCards().cards() == null ? List.<SkillCard>of()
                : situation.me().skillCards().cards();
        for (val card : hand) {
            if (card.type() != SkillCardType.DECLARE_EMERGENCY) {
                continue;
            }
            val play = PlayInterruptCardEvent.play(situation.seat(), card);
            if (!decide.answers().covers(play)) {
                continue;
            }
            val outcomes = new Outcomes(situation);
            val gain = outcomes.forSide(declared(outcomes, active, situation) - undeclared(outcomes, active, situation));
            val cost = ABILITY * outcomes.cost(List.of(card));
            if (gain > cost) {
                return Optional.of(new Proposal(new BotMove.Submit(play),
                        String.format(Locale.ROOT, "Declare Emergency, worth %.1f", gain)));
            }
        }
        return Optional.empty();
    }

    private static double undeclared(Outcomes outcomes, SkillCheckProjection active, Situation situation) {
        return value(outcomes, active, situation, active.difficulty(), active.failPreventedFrom());
    }

    private static double declared(Outcomes outcomes, SkillCheckProjection active, Situation situation) {
        val preventedFrom = active.failPreventedFrom() == null ? null
                : active.failPreventedFrom() - DECLARE_EMERGENCY_REDUCTION;
        return value(outcomes, active, situation, active.difficulty() - DECLARE_EMERGENCY_REDUCTION, preventedFrom);
    }

    // What the strength gets against this difficulty, for the humans: no effect at all where "Iron Will" prevents a fail.
    private static double value(Outcomes outcomes, SkillCheckProjection active, Situation situation, int difficulty,
                                Integer failPreventedFrom) {
        val strength = active.totalStrength();
        val result = strength >= difficulty ? SkillCheckResult.PASS
                : active.partialPass() != null && strength >= active.partialPass() ? SkillCheckResult.PARTIAL_PASS
                : SkillCheckResult.FAIL;
        if (result == SkillCheckResult.FAIL && failPreventedFrom != null && strength >= failPreventedFrom) {
            return outcomes.value();
        }
        val hit = active.targetPlayer() != null ? active.targetPlayer() : situation.projection().turn().currentPlayer();
        return outcomes.check(active.type(), result, hit);
    }
}
