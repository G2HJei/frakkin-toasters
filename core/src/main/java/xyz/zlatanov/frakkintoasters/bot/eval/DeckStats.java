package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.util.AllCardsProvider;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The strength of a Skill Card of each colour, from the decks the game is built with: its mean and its variance.
 */
public final class DeckStats {

    private static final Map<SkillCardColor, double[]> STATS = new EnumMap<>(SkillCardColor.class);

    static {
        put(SkillCardColor.POLITICS, AllCardsProvider.politicsCards().cards());
        put(SkillCardColor.LEADERSHIP, AllCardsProvider.leadershipCards().cards());
        put(SkillCardColor.TACTICS, AllCardsProvider.tacticsCards().cards());
        put(SkillCardColor.PILOTING, AllCardsProvider.pilotingCards().cards());
        put(SkillCardColor.ENGINEERING, AllCardsProvider.engineeringCards().cards());
        put(SkillCardColor.TREACHERY, AllCardsProvider.treacheryCards().cards());
    }

    private DeckStats() {
    }

    private static void put(SkillCardColor color, List<SkillCard> cards) {
        val mean = cards.stream().mapToInt(SkillCard::value).average().orElse(0);
        val variance = cards.stream().mapToDouble(card -> (card.value() - mean) * (card.value() - mean)).average()
                .orElse(0);
        STATS.put(color, new double[]{mean, variance});
    }

    public static double mean(SkillCardColor color) {
        return STATS.get(color)[0];
    }

    public static double variance(SkillCardColor color) {
        return STATS.get(color)[1];
    }
}
