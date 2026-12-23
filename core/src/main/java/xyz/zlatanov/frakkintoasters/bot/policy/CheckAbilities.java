package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckEffect;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckProjection;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.List;
import java.util.Set;

/**
 * What the skill check abilities of a human's cards of strength 0 do for the humans in the active check (agents/bots.md,
 * "Policies"): they add no strength, so a human puts one in for its ability where that helps. Each resolves once,
 * after the cards are revealed (rule 10.4.2), and none after "Restore Order". "Red Tape", "Dogfight" and "Force Their
 * Hand" are left out: they cost the humans as often as they help.
 */
final class CheckAbilities {

    // the abilities a human puts a card in for
    static final Set<SkillCardType> USED = Set.of(SkillCardType.IRON_WILL, SkillCardType.ALL_HANDS_ON_DECK,
            SkillCardType.TRUST_INSTINCTS, SkillCardType.ESTABLISH_NETWORK, SkillCardType.INSTALL_UPGRADES,
            SkillCardType.PROTECT_THE_FLEET, SkillCardType.QUICK_THINKING);

    // "Iron Will": no fail effect within 4 of the difficulty, 1 morale lost at a strength of 0 or less
    private static final int    IRON_WILL_MARGIN   = 4;
    // "Trust Instincts" adds the top 2 Destiny cards
    private static final int    TRUST_INSTINCTS    = 2;
    // "Install Upgrades": the current player draws 2 Engineering cards on a pass, 1 on a fail, each a draw's worth
    private static final double DRAW               = 0.3;
    // "Protect the Fleet": with 3 strength of Piloting cards in the check the current player activates an unmanned
    // viper, worth more where a viper has work (Board.vipersNeeded)
    private static final int    PROTECT_PILOTING   = 3;
    private static final double VIPER_NEEDED       = 0.4;
    private static final double VIPER_IDLE         = 0.1;
    // "Quick Thinking": the current player takes a card of 3 or less back, his own or one against the check
    private static final double QUICK_THINKING     = 0.15;

    private CheckAbilities() {
    }

    /**
     * Whether a human would put the card in for its ability alone.
     */
    static boolean usable(SkillCheckProjection active, SkillCard card) {
        return card.value() == 0 && USED.contains(card.type()) && resolve(active);
    }

    /**
     * What the abilities of the set's cards of strength 0 do for the humans, each once.
     *
     * @param odds    the check as the seat expects it, without the set
     * @param results the humans' value after a pass, a partial pass and a fail
     */
    static double worth(Situation situation, Outcomes outcomes, CheckOdds odds, double[] results,
                        SkillCheckProjection active, List<SkillCard> cards) {
        if (!resolve(active)) {
            return 0;
        }
        val types = cards.stream().filter(card -> card.value() == 0).map(SkillCard::type).distinct().toList();
        double worth = 0;
        for (val type : types) {
            worth += switch (type) {
                case IRON_WILL -> ironWill(outcomes, odds, results, active, cards);
                case ALL_HANDS_ON_DECK -> gain(odds, results, cards, cards.stream().filter(card -> card.value() == 0)
                        .count());
                case TRUST_INSTINCTS -> gain(odds, results, cards,
                        TRUST_INSTINCTS * CheckOdds.destinyCardMean(odds.colors()));
                case ESTABLISH_NETWORK -> gain(odds, results, cards, cards.stream()
                        .filter(card -> card.type().color() == SkillCardColor.ENGINEERING)
                        .mapToDouble(odds::strength).sum());
                case INSTALL_UPGRADES -> {
                    val result = odds.odds(cards);
                    yield (2 * result.pass() + result.fail()) * DRAW * trust(situation, outcomes);
                }
                case PROTECT_THE_FLEET -> protectTheFleet(situation, outcomes, odds, cards);
                case QUICK_THINKING -> QUICK_THINKING * trust(situation, outcomes);
                default -> 0;
            };
        }
        return worth;
    }

    // the abilities resolve: not after "Restore Order"
    private static boolean resolve(SkillCheckProjection active) {
        return active.effects() == null || !active.effects().contains(SkillCheckEffect.NO_SKILL_CHECK_ABILITIES);
    }

    // what the strength adds to the check with the set in
    private static double gain(CheckOdds odds, double[] results, List<SkillCard> cards, double strength) {
        return Outcomes.expected(odds.odds(cards, strength), results) - Outcomes.expected(odds.odds(cards), results);
    }

    // The fail effect prevented from 4 under the difficulty, against the morale lost at a strength of 0 or less.
    private static double ironWill(Outcomes outcomes, CheckOdds odds, double[] results, SkillCheckProjection active,
                                   List<SkillCard> cards) {
        val difficulty = active.difficulty();
        val lowest = active.partialPass() != null && active.partialPass() < difficulty ? active.partialPass()
                : difficulty;
        val prevented = Math.max(0, odds.chance(difficulty - IRON_WILL_MARGIN, cards) - odds.chance(lowest, cards));
        val moraleLost = 1 - odds.chance(1, cards);
        return prevented * (outcomes.value() - results[2]) + moraleLost * outcomes.gain(Measure.MORALE, -1);
    }

    // An unmanned viper's activation for the current player, with 3 strength of Piloting cards in the check: the set's
    // own, or half as likely from the others' where the check counts Piloting. None while Galactica is away (rule 14.4).
    private static double protectTheFleet(Situation situation, Outcomes outcomes, CheckOdds odds,
                                          List<SkillCard> cards) {
        val occupation = outcomes.position().occupation();
        if (occupation != null && occupation.away()) {
            return 0;
        }
        val piloting = cards.stream().filter(card -> card.type().color() == SkillCardColor.PILOTING)
                .mapToInt(SkillCard::value).sum();
        val chance = piloting >= PROTECT_PILOTING ? 1 : odds.colors().contains(SkillCardColor.PILOTING) ? 0.5 : 0;
        val board = Board.of(situation.projection(), situation.tuning().value());
        return chance * (board.vipersNeeded() ? VIPER_NEEDED : VIPER_IDLE) * trust(situation, outcomes);
    }

    // how far the seat trusts the current player, who resolves the abilities: 1 for a human, -1 for a Cylon
    private static double trust(Situation situation, Outcomes outcomes) {
        return 1 - 2 * outcomes.cylon(situation.projection().turn().currentPlayer());
    }
}
