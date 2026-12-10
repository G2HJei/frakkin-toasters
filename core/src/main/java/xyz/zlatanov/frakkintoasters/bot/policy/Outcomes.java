package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectKey;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectTable;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisChooser;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What outcomes are worth to the seat, read once per answer: the humans' position value ({@link PositionValue}) after
 * an effect of the table, a player sent to the "Brig" or "Sickbay" or executed weighed by the chance he is a Cylon,
 * the cost of the cards spent, and what staying hidden is worth to a hidden Cylon.
 */
final class Outcomes {

    // what a Skill Card is worth, in resources at 8, before its strength
    private static final double CARD_WORTH    = 0.15;
    private static final double STRENGTH_UNIT = 6;
    // how much less a card counts at the end of the game than at its start
    private static final double LATE_THRIFT   = 0.7;
    // what a Cylon's cards are worth to him against a human's
    private static final double CYLON_CARDS   = 0.5;
    // what staying hidden is worth to a hidden Cylon, in resources at 8
    private static final double HIDDEN_WORTH  = 5;
    // stakes from which a check or a choice is worth being noticed for
    static final double         HIGH_STAKES   = 3;
    // a Cylon Leader plays either side
    private static final double EVEN          = 0.5;
    private static final double NOISE         = 0.3;

    private final Situation   situation;
    private final Position    position;
    private final EffectTable table = EffectTable.standard();
    private       Suspicion   suspicion;

    Outcomes(Situation situation) {
        this.situation = situation;
        this.position = Position.of(situation.projection());
    }

    Suspicion suspicion() {
        if (suspicion == null) {
            suspicion = Suspicion.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning());
        }
        return suspicion;
    }

    /**
     * The chance that the player plays for the Cylons, as the seat knows it: its own side for itself.
     */
    double cylon(int player) {
        if (player == situation.seat()) {
            return situation.side() == Side.CYLON_LEADER ? EVEN : situation.side().cylon() ? 1 : 0;
        }
        return suspicion().of(player);
    }

    /**
     * The humans' position value after the effect. A player sent to the "Brig" is as good for the humans when he is a
     * Cylon as it is bad when he is human; "Sickbay" and an execution only cost when he is human.
     *
     * @param hit the player the effect sends somewhere, {@code null} when it sends nobody
     */
    double value(Effect effect, Integer hit) {
        var weighed = effect;
        if (hit != null) {
            val cylon = cylon(hit);
            weighed = weighed.scaled(Measure.BRIG, 1 - 2 * cylon)
                    .scaled(Measure.SICKBAY, 1 - cylon)
                    .scaled(Measure.EXECUTED, 1 - cylon);
        }
        return PositionValue.value(position.plus(weighed), situation.tuning().value());
    }

    double value() {
        return PositionValue.value(position, situation.tuning().value());
    }

    double check(SkillCheckType type, SkillCheckResult result, Integer hit) {
        val key = EffectKey.check(type, result);
        if (result == SkillCheckResult.PARTIAL_PASS && !table.has(key)) {
            return check(type, SkillCheckResult.FAIL, hit);
        }
        return value(table.effect(key), hit);
    }

    /**
     * The humans' value of each result, in the order pass, partial pass, fail.
     */
    double[] results(SkillCheckType type, Integer hit) {
        return new double[]{check(type, SkillCheckResult.PASS, hit), check(type, SkillCheckResult.PARTIAL_PASS, hit),
                check(type, SkillCheckResult.FAIL, hit)};
    }

    static double expected(CheckOdds.Odds odds, double[] results) {
        return odds.pass() * results[0] + odds.partialPass() * results[1] + odds.fail() * results[2];
    }

    /**
     * A check not started yet, everyone putting in his share as the seat expects: what the humans expect of it.
     */
    double prospective(SkillCheckType type, Integer hit) {
        val odds = CheckOdds.prospective(type, situation.projection(), situation.tuning(), this::cylon).odds();
        return expected(odds, results(type, hit));
    }

    /**
     * What resolving the Crisis Card is worth to the humans: its check, or the section its chooser picks (the better
     * one from a human, the worse from a Cylon).
     */
    double crisis(CrisisCard card) {
        val hit = situation.projection().turn().currentPlayer();
        if (card.chooser() == null) {
            return prospective(card.skillCheck(), hit);
        }
        val top = section(card, Section.TOP);
        val bottom = section(card, Section.BOTTOM);
        val cylon = chooser(card.chooser()).map(this::cylon).orElse(0.0);
        return (1 - cylon) * Math.max(top, bottom) + cylon * Math.min(top, bottom);
    }

    double section(CrisisCard card, Section section) {
        val hit = situation.projection().turn().currentPlayer();
        if (section == Section.TOP && card.skillCheck() != null) {
            return prospective(card.skillCheck(), hit);
        }
        return value(table.effect(EffectKey.crisis(card, section)), hit);
    }

    double section(SuperCrisisCard card, Section section) {
        return value(table.effect(EffectKey.superCrisis(card, section)), situation.projection().turn().currentPlayer());
    }

    private Optional<Integer> chooser(CrisisChooser chooser) {
        val game = situation.projection();
        val title = switch (chooser) {
            case CURRENT_PLAYER -> null;
            case PRESIDENT -> game.titles().president();
            case ADMIRAL -> game.titles().admiral();
            case CAG -> game.titles().cag();
        };
        if (chooser == CrisisChooser.CURRENT_PLAYER) {
            return Optional.of(game.turn().currentPlayer());
        }
        return game.players().stream()
                .filter(player -> player.character() != null && Objects.equals(player.character(), title))
                .map(PlayerProjection::number)
                .findFirst();
    }

    /**
     * The side's score of a value for the humans: a Cylon plays for the humans' loss.
     */
    double forSide(double humans) {
        return situation.side().cylon() ? -humans : humans;
    }

    /**
     * What spending these cards costs: their strength and worth by the thrift, more early in the game than late, and
     * nothing for the cards the hand limit takes anyway.
     */
    double cost(List<SkillCard> cards) {
        val me = situation.me();
        val free = Math.max(0, me.skillCards().count() - me.handLimit());
        val sorted = cards.stream().sorted(Comparator.comparingInt(SkillCard::value)).toList();
        double cost = 0;
        for (int i = free; i < sorted.size(); i++) {
            cost += CARD_WORTH * (1 + sorted.get(i).value() / STRENGTH_UNIT);
        }
        val thrift = situation.tuning().thrift() * (1 - LATE_THRIFT * progress());
        return cost * thrift * (situation.side().cylon() ? CYLON_CARDS : 1);
    }

    // how far the fleet is towards its final jump, 0 to 1
    double progress() {
        return Math.clamp(position.level(Measure.DISTANCE) / position.objective().finalJumpDistance(), 0, 1);
    }

    /**
     * What evidence costs a hidden Cylon: the exposure it adds, valued by his stealth; less where the stakes are high
     * (a decisive check is worth being noticed), more as the end nears.
     *
     * @param evidence what the others read into it, in log-odds
     */
    double exposureCost(double evidence, double stakes) {
        val now = Math.clamp(suspicion().exposure(), 1e-3, 1 - 1e-3);
        val after = 1 / (1 + Math.exp(-(Math.log(now / (1 - now)) + evidence)));
        val weight = situation.tuning().stealth() * HIDDEN_WORTH * (1 + 0.5 * progress())
                / (1 + Math.max(0, Math.abs(stakes) - HIGH_STAKES) / HIGH_STAKES);
        return weight * (after - now);
    }

    /**
     * A little noise on a score, by the bot's temperature, so bots aren't predictable.
     */
    double noise() {
        return situation.tuning().temperature() * NOISE * situation.random().nextGaussian();
    }
}
