package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.talk.Bracket;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a check's Destiny cards add to it, card by card as the decks hold them: all that is uncertain to a player who
 * passes the check alone. {@link CheckOdds} takes them for a normal distribution among everyone's cards, which is off by
 * several points of a hundred where nothing else is uncertain.
 */
public final class Destiny {

    // the Destiny deck holds two cards of each color
    private static final int OF_EACH = 2;
    // the most the cards of a check add or take away
    private static final int MOST    = CheckOdds.DESTINY_CARDS * DeckStats.STRONGEST;

    // by the colors that count, the chance of each total from -MOST on
    private static final Map<Set<SkillCardColor>, double[]> TOTALS = new ConcurrentHashMap<>();

    private Destiny() {
    }

    /**
     * The chance that the strength and the Destiny cards reach the threshold.
     *
     * @param colors that count for the check
     * @param cards  the check's Destiny cards: none after "Guts and Initiative"
     */
    public static double chance(double strength, int threshold, Collection<SkillCardColor> colors, int cards) {
        return chance(strength, 0, threshold, colors, cards);
    }

    /**
     * @param sd how far the strength may be off, by the others' cards in it
     */
    public static double chance(double strength, double sd, int threshold, Collection<SkillCardColor> colors, int cards) {
        if (cards == 0) {
            return reached(threshold, strength, sd);
        }
        val totals = TOTALS.computeIfAbsent(Set.copyOf(colors), Destiny::totals);
        double chance = 0;
        for (int at = 0; at < totals.length; at++) {
            chance += totals[at] * reached(threshold, strength + at - MOST, sd);
        }
        return chance;
    }

    private static double reached(int threshold, double strength, double sd) {
        return sd == 0 ? strength >= threshold ? 1 : 0 : CheckOdds.atLeast(threshold, strength, sd);
    }

    /**
     * The least strength that reaches the threshold with at least this chance.
     */
    public static int needed(int threshold, Collection<SkillCardColor> colors, int cards, double chance) {
        int strength = Math.max(0, threshold - MOST);
        while (chance(strength, threshold, colors, cards) < chance && strength < threshold + MOST) {
            strength++;
        }
        return strength;
    }

    /**
     * How many of the cards named are missed among a check's open ones on average: its Destiny cards stand for some.
     *
     * @param there those that are there all the same
     */
    public static double missed(Line.Pledge named, Collection<SkillCard> there, Collection<SkillCardColor> colors,
                                int cards) {
        val counts = new int[Bracket.values().length];
        there.forEach(card -> counts[Bracket.of(card.value()).ordinal()]++);
        return missed(named, brackets(Set.copyOf(colors)), cards, counts);
    }

    private static double missed(Line.Pledge named, double[] brackets, int cards, int[] there) {
        if (cards == 0) {
            return named.missing(bracket -> there[bracket.ordinal()]);
        }
        double missed = (1 - Arrays.stream(brackets).sum()) * missed(named, brackets, cards - 1, there);
        for (int at = 0; at < brackets.length; at++) {
            there[at]++;
            missed += brackets[at] * missed(named, brackets, cards - 1, there);
            there[at]--;
        }
        return missed;
    }

    // the chance that a Destiny card could be one named so: it helps the check, or its strength is 0
    private static double[] brackets(Set<SkillCardColor> colors) {
        val chances = new double[Bracket.values().length];
        for (val color : SkillCardColor.values()) {
            val strengths = DeckStats.strengths(color);
            for (int strength = 0; strength < strengths.length; strength++) {
                if (strength == 0 || colors.contains(color)) {
                    chances[Bracket.of(strength).ordinal()] += strengths[strength] / SkillCardColor.values().length;
                }
            }
        }
        return chances;
    }

    private static double[] totals(Set<SkillCardColor> colors) {
        val all = EnumSet.allOf(SkillCardColor.class);
        val deck = all.size() * OF_EACH;
        val totals = new double[2 * MOST + 1];
        for (val first : all) {
            for (val second : all) {
                val pairs = OF_EACH * (first == second ? OF_EACH - 1 : OF_EACH);
                val drawn = (double) pairs / (deck * (deck - 1));
                val one = DeckStats.strengths(first);
                val other = DeckStats.strengths(second);
                for (int a = 0; a < one.length; a++) {
                    for (int b = 0; b < other.length; b++) {
                        totals[MOST + (colors.contains(first) ? a : -a) + (colors.contains(second) ? b : -b)] +=
                                drawn * one[a] * other[b];
                    }
                }
            }
        }
        return totals;
    }
}
