package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckEffect;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.SkillCheckProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.List;
import java.util.Set;

/**
 * What the skill check abilities of the cards of strength 0 do in the active check (agents/bots.md, "Policies"): they add
 * no strength, so a player puts one in for its ability where that serves his side. Each resolves once, after the cards
 * are revealed (rule 10.4.2), and none after "Restore Order".
 */
final class CheckAbilities {

    // the abilities a human puts a card in for whatever the board (conditional() has the others)
    private static final Set<SkillCardType> USED = Set.of(SkillCardType.IRON_WILL, SkillCardType.ALL_HANDS_ON_DECK,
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

    // "Dogfight" takes a card of about this strength out of the check for a damaged viper
    private static final int    DOGFIGHT           = 2;
    private static final double VIPER_DAMAGED      = 0.25;
    // "Force Their Hand": a human current player lays one more card into the check, or draws a Mutiny Card, which with
    // one in hand sends him to the "Brig" (rule 6.7)
    private static final double FORCED_CARD        = 0.25;
    private static final double FORCED_TO_BRIG     = 0.8;
    // a player the seat takes for a Cylon pays the card half the time
    private static final double FORCED_SUSPECT     = 0.5;
    // "Red Tape" takes the cards of strength 5 and 6 out: about this much of the strength of each card others put in
    private static final double RED_TAPE           = 0.3;
    private static final int    RED_TAPE_COLORS    = 3;
    // "Dradis Contact" brings raiders, which hold the pursuit track back while there are none
    private static final int    RAIDERS_PLACED     = 2;
    private static final double PURSUIT_DELAYED    = 0.3;
    // the share of it left with both boards nearly empty or the jump one icon away
    private static final double UNPRESSED          = 0.5;
    // "Bait" draws many raiders with no civilian ship to go for off Galactica
    private static final int    MANY_RAIDERS       = 3;
    private static final double DRAWN_OFF          = 0.2;
    // a card of strength 0 under "At Any Cost", and a Treachery card that hurts more than "Dradis Contact"
    private static final double ANY_COST           = 0.2;
    private static final int    HURTS_MORE         = 3;
    // the areas "Dradis Contact" and "Bait" place their ships in
    private static final Location IN_FRONT         = Location.GALACTICA_SPACE_7_8;
    private static final Location BEHIND           = Location.GALACTICA_SPACE_1;

    private CheckAbilities() {
    }

    /**
     * Whether the seat would put the card in for its ability alone.
     */
    static boolean usable(Situation situation, Outcomes outcomes, SkillCheckProjection active, SkillCard card) {
        if (card.value() != 0 || !resolve(active)) {
            return false;
        }
        if (situation.playing().cylon()) {
            return sabotage(situation, outcomes, null, active, card.type()) > 0;
        }
        return USED.contains(card.type()) || conditional(situation, outcomes, null, null, active, List.of(), card.type()) > 0;
    }

    /**
     * What the abilities of the set's cards of strength 0 do for a Cylon's side, each once.
     */
    static double sabotage(Situation situation, Outcomes outcomes, CheckOdds odds, SkillCheckProjection active,
                           List<SkillCard> cards) {
        if (!resolve(active)) {
            return 0;
        }
        return cards.stream().filter(card -> card.value() == 0).map(SkillCard::type).distinct()
                .mapToDouble(type -> sabotage(situation, outcomes, odds, active, type)).sum();
    }

    /**
     * "Red Tape" takes the strength of the cards that help a check: with 3 of its colors or more those are most of them.
     */
    static boolean redTapeHurts(List<SkillCardColor> counted) {
        return counted.size() >= RED_TAPE_COLORS;
    }

    // odds null: whether it is worth weighing at all
    private static double sabotage(Situation situation, Outcomes outcomes, CheckOdds odds, SkillCheckProjection active,
                                   SkillCardType type) {
        if (type == SkillCardType.RED_TAPE && !redTapeHurts(CheckOdds.counted(active))) {
            return 0;
        }
        val board = Board.of(situation.projection(), situation.tuning().value());
        return switch (type) {
            case RED_TAPE -> {
                if (odds == null) {
                    yield 1;
                }
                val hit = active.targetPlayer() != null ? active.targetPlayer()
                        : situation.projection().turn().currentPlayer();
                yield -gain(odds, outcomes.results(active.type(), hit), List.of(), -RED_TAPE * odds.otherCards());
            }
            case FORCE_THEIR_HAND -> {
                val current = situation.player(situation.projection().turn().currentPlayer());
                yield current.number() == situation.seat() || current.revealedCylon() || current.mutinyCards().count() == 0
                        ? 0 : FORCED_TO_BRIG * trust(situation, outcomes);
            }
            case DRADIS_CONTACT -> board.jumpNear() || hurtsMore(situation, active)
                    || board.count(IN_FRONT, ShipType.RAIDER) + board.count(BEHIND, ShipType.RAIDER)
                    + nextTo(board, IN_FRONT) + nextTo(board, BEHIND) == 0 ? 0
                    : RAIDERS_PLACED * situation.tuning().value().raider()
                    + Math.min(RAIDERS_PLACED, board.count(IN_FRONT, ShipType.CIVILIAN)) * board.civilianLoss();
            case BAIT -> board.count(BEHIND, ShipType.RAIDER) + nextTo(board, BEHIND) == 0 ? 0
                    : Math.min(1, board.raiderReach(BEHIND)) * board.civilianLoss();
            default -> 0;
        };
    }

    // The abilities a human puts a card in for only where the board or the current player asks for it, 0 where not; odds
    // null: whether it is worth weighing at all.
    private static double conditional(Situation situation, Outcomes outcomes, CheckOdds odds, double[] results,
                                      SkillCheckProjection active, List<SkillCard> cards, SkillCardType type) {
        val board = Board.of(situation.projection(), situation.tuning().value());
        return switch (type) {
            case DOGFIGHT -> {
                if (!CheckOdds.counted(active).contains(SkillCardColor.PILOTING)) {
                    yield 0;
                }
                yield odds == null ? 1 : Math.max(0, gain(odds, results, cards, DOGFIGHT) - VIPER_DAMAGED)
                        * Math.max(0, trust(situation, outcomes));
            }
            case FORCE_THEIR_HAND -> {
                val current = situation.player(situation.projection().turn().currentPlayer());
                if (outcomes.distrusts(current.number())) {
                    yield Math.max(FORCED_CARD, FORCED_SUSPECT * outcomes.mutinyCardOn(current.number()));
                }
                yield current.revealedCylon() || current.mutinyCards().count() > 0 ? 0 : FORCED_CARD;
            }
            case DRADIS_CONTACT -> board.count(IN_FRONT, ShipType.CIVILIAN) > 0
                    || board.raiders() > 0 && !atAnyCost(active) ? 0
                    : PURSUIT_DELAYED * (board.quiet() || board.jumpNear() ? UNPRESSED : 1);
            case BAIT -> board.raiders() < MANY_RAIDERS || !board.civilians().isEmpty()
                    || board.count(BEHIND, ShipType.RAIDER) > 0 ? 0 : DRAWN_OFF * board.raiders();
            default -> 0;
        };
    }

    private static int nextTo(Board board, Location area) {
        return Board.nextTo(area).stream().mapToInt(next -> board.count(next, ShipType.RAIDER)).sum();
    }

    private static boolean atAnyCost(SkillCheckProjection active) {
        return active.effects() != null && active.effects().contains(SkillCheckEffect.TREACHERY_COUNTS_POSITIVE);
    }

    // a strong Treachery card in hand against the check
    private static boolean hurtsMore(Situation situation, SkillCheckProjection active) {
        val hand = situation.me().skillCards().cards();
        return hand != null && !CheckOdds.counted(active).contains(SkillCardColor.TREACHERY) && hand.stream()
                .anyMatch(card -> card.type().color() == SkillCardColor.TREACHERY && card.value() >= HURTS_MORE);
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
                default -> conditional(situation, outcomes, odds, results, active, cards, type);
            };
            worth += atAnyCost(active) ? ANY_COST : 0;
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
