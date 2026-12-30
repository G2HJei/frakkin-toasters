package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckLimit;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Destiny;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckProjection;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * How the seat passes the active check alone (agents/bots.md, "Talk"): with its strongest cards, whatever the Destiny
 * cards are in all but a few cases, and strength to spare for what the Cylons put in.
 *
 * @param before the card played before the check that it takes, {@code null} for none
 * @param own    whether the seat plays that card itself
 * @param cards  what the seat then puts in
 */
record SoloPlan(SkillCardType before, boolean own, List<SkillCard> cards) {

    // the cards before a check that make a strong hand enough, the most help first
    private static final List<SkillCardType> HELP = List.of(SkillCardType.GUTS_AND_INITIATIVE, SkillCardType.JURY_RIGGED,
            SkillCardType.SCIENTIFIC_RESEARCH);
    // "Jury Rigged": the difficulty drops by 4
    static final int JURY_RIGGED_REDUCTION = 4;

    /**
     * The check as one card played before it leaves it.
     */
    record Terms(int difficulty, List<SkillCardColor> colors, int destinyCards) {

        static Terms of(Situation situation) {
            val active = situation.projection().skillCheck();
            return new Terms(active.difficulty(), CheckOdds.counted(active),
                    CheckOdds.destinyCards(situation.memory()));
        }

        Terms with(SkillCardType before) {
            return switch (before) {
                case GUTS_AND_INITIATIVE -> new Terms(difficulty, colors, 0);
                case JURY_RIGGED -> new Terms(difficulty - JURY_RIGGED_REDUCTION, colors, destinyCards);
                case SCIENTIFIC_RESEARCH -> new Terms(difficulty,
                        Stream.concat(colors.stream(), Stream.of(SkillCardColor.ENGINEERING)).distinct().toList(),
                        destinyCards);
                default -> this;
            };
        }

        double chance(double strength) {
            return chance(strength, 0);
        }

        double chance(double strength, double sd) {
            return Destiny.chance(strength, sd, difficulty, colors, destinyCards);
        }

        /**
         * The least strength of who says that he passes it alone.
         */
        int needed(double sure) {
            return Destiny.needed(difficulty, colors, destinyCards, sure);
        }
    }

    /**
     * @param open whether cards may still be played before the check: the seat's own, or one it asks the others for
     */
    static Optional<SoloPlan> of(Situation situation, Outcomes outcomes, boolean open) {
        val active = situation.projection().skillCheck();
        if (active == null || situation.me().skillCards().cards() == null) {
            return Optional.empty();
        }
        val plain = with(situation, outcomes, active, null, false);
        if (plain.isPresent() || !open) {
            return plain;
        }
        return HELP.stream().flatMap(card -> with(situation, outcomes, active, card, true).stream()).findFirst()
                .or(() -> asking(situation, outcomes, active));
    }

    // of the cards that make the hand enough the one the others most likely hold
    private static Optional<SoloPlan> asking(Situation situation, Outcomes outcomes, SkillCheckProjection active) {
        val held = HELP.stream().collect(Collectors.toMap(card -> card, card -> outcomes.playedByTrusted(card, 1)));
        return HELP.stream()
                .filter(card -> held.get(card) >= situation.tuning().talk().held())
                .sorted(Comparator.comparing(held::get, Comparator.reverseOrder()))
                .flatMap(card -> with(situation, outcomes, active, card, false).stream())
                .findFirst();
    }

    private static Optional<SoloPlan> with(Situation situation, Outcomes outcomes, SkillCheckProjection active,
                                           SkillCardType before, boolean own) {
        val hand = new ArrayList<>(situation.me().skillCards().cards());
        val played = hand.stream().filter(card -> own && card.type() == before)
                .min(Comparator.comparingInt(SkillCard::value)).orElse(null);
        if (own && played == null) {
            return Optional.empty();
        }
        hand.remove(played);
        val terms = before == null ? Terms.of(situation) : Terms.of(situation).with(before);
        val helping = hand.stream()
                .filter(card -> card.value() > 0 && terms.colors().contains(card.type().color())
                        && card.type().color() != active.zeroStrengthColor())
                .sorted(Comparator.comparingInt((SkillCard card) -> -card.value()))
                .toList();
        val limit = CheckLimit.of(situation.projection(), active.type(), situation.me());
        double strength = -against(situation, outcomes);
        for (int count = 1; count <= Math.min(helping.size(), limit.most()); count++) {
            strength += helping.get(count - 1).value();
            val chance = terms.chance(strength);
            if (count >= limit.least() && chance >= situation.tuning().talk().sure()) {
                val cards = helping.subList(0, count);
                val spent = new ArrayList<>(cards);
                if (played != null) {
                    spent.add(played);
                }
                val results = outcomes.results(active.type(), hit(situation));
                return chance * (results[0] - results[2]) > outcomes.cost(spent)
                        ? Optional.of(new SoloPlan(before, own, cards)) : Optional.empty();
            }
        }
        return Optional.empty();
    }

    static int hit(Situation situation) {
        val active = situation.projection().skillCheck();
        return active.targetPlayer() != null ? active.targetPlayer() : situation.projection().turn().currentPlayer();
    }

    /**
     * The strength who passes the check alone reckons with from the Cylons who may still put cards in.
     */
    static double against(Situation situation, Outcomes outcomes) {
        val talk = situation.tuning().talk();
        int revealed = 0;
        double hidden = 0;
        for (val player : situation.projection().players()) {
            if (player.number() == situation.seat() || player.skillCards().count() == 0
                    || CheckOdds.played(situation.projection(), player.number())) {
                continue;
            }
            if (player.revealedCylon()) {
                revealed++;
            } else {
                hidden += outcomes.cylon(player.number());
            }
        }
        return talk.revealed() * revealed + talk.hidden() * Math.min(1, hidden);
    }
}
