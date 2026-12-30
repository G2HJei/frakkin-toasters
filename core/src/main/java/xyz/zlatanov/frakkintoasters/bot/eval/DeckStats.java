package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.talk.Bracket;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.util.AllCardsProvider;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The strength of a Skill Card of each color, from the decks the game is built with: its mean and its variance.
 */
public final class DeckStats {

    // the strongest Skill Card
    public static final int STRONGEST = 6;

    private static final Map<SkillCardColor, double[]> STATS  = new EnumMap<>(SkillCardColor.class);
    private static final Map<SkillCardColor, double[]> STRENGTHS = new EnumMap<>(SkillCardColor.class);
    private static final Map<SkillCardType, Double>    SHARES = new EnumMap<>(SkillCardType.class);
    // the mean strength of a card of a bracket, without those of 0, which nobody promises: they only go in for their
    // abilities
    private static final Map<Bracket, Double>          PROMISED = new EnumMap<>(Bracket.class);
    // the same with them, as the cards are named that go in
    private static final Map<Bracket, Double>          PLAYED   = new EnumMap<>(Bracket.class);
    // the strengths of a bracket are one apart
    static final double PROMISED_VARIANCE = 0.25;

    static {
        put(SkillCardColor.POLITICS, AllCardsProvider.politicsCards().cards());
        put(SkillCardColor.LEADERSHIP, AllCardsProvider.leadershipCards().cards());
        put(SkillCardColor.TACTICS, AllCardsProvider.tacticsCards().cards());
        put(SkillCardColor.PILOTING, AllCardsProvider.pilotingCards().cards());
        put(SkillCardColor.ENGINEERING, AllCardsProvider.engineeringCards().cards());
        put(SkillCardColor.TREACHERY, AllCardsProvider.treacheryCards().cards());
        for (val bracket : Bracket.values()) {
            PROMISED.put(bracket, mean(bracket, 1));
            PLAYED.put(bracket, mean(bracket, 0));
        }
    }

    private DeckStats() {
    }

    private static double mean(Bracket bracket, int weakest) {
        val strengths = STRENGTHS.get(SkillCardColor.POLITICS);
        double share = 0;
        double sum = 0;
        for (int strength = weakest; strength <= STRONGEST; strength++) {
            if (Bracket.of(strength) == bracket) {
                share += strengths[strength];
                sum += strength * strengths[strength];
            }
        }
        return sum / share;
    }

    private static void put(SkillCardColor color, List<SkillCard> cards) {
        val mean = cards.stream().mapToInt(SkillCard::value).average().orElse(0);
        val variance = cards.stream().mapToDouble(card -> (card.value() - mean) * (card.value() - mean)).average()
                .orElse(0);
        STATS.put(color, new double[]{mean, variance});
        val strengths = new double[STRONGEST + 1];
        cards.forEach(card -> strengths[card.value()] += 1.0 / cards.size());
        STRENGTHS.put(color, strengths);
        cards.forEach(card -> SHARES.merge(card.type(), 1.0 / cards.size(), Double::sum));
    }

    public static double mean(SkillCardColor color) {
        return STATS.get(color)[0];
    }

    /**
     * The card's share of its color's deck.
     */
    public static double share(SkillCardType type) {
        return SHARES.getOrDefault(type, 0.0);
    }

    public static double variance(SkillCardColor color) {
        return STATS.get(color)[1];
    }

    /**
     * What the cards a player says he adds come to on average.
     */
    public static double strength(Line.Pledge pledge) {
        return Arrays.stream(Bracket.values()).mapToDouble(bracket -> pledge.of(bracket) * PROMISED.get(bracket)).sum();
    }

    /**
     * The same of the cards he names as he puts them in.
     */
    static double played(Line.Pledge named) {
        return Arrays.stream(Bracket.values()).mapToDouble(bracket -> named.of(bracket) * PLAYED.get(bracket)).sum();
    }

    /**
     * What they come to at most.
     */
    public static int most(Line.Pledge pledge) {
        return Arrays.stream(Bracket.values()).mapToInt(bracket -> pledge.of(bracket) * bracket.most()).sum();
    }

    /**
     * The share of the color's deck of each strength, from 0 on.
     */
    static double[] strengths(SkillCardColor color) {
        return STRENGTHS.get(color);
    }
}
