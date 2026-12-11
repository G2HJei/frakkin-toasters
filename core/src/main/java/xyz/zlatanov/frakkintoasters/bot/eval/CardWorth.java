package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * What a Skill Card is worth to keep (agents/bots.md, "Policies"), in resources at 8: to the humans its strength in
 * the checks that count its colour, by how many of the Crisis deck's checks do, and its ability; to a Cylon its
 * strength against the checks, Treachery's against nearly all of them.
 */
public final class CardWorth {

    // the share of the Crisis Cards' checks that count each colour
    private static final Map<SkillCardColor, Double> NEED = new EnumMap<>(SkillCardColor.class);
    // a card's strength in a check that counts it, against what an average card adds
    private static final double                      STRENGTH = 0.06;
    // what an ability without a value of its own is worth
    private static final double                      ABILITY  = 0.1;

    static {
        int checks = 0;
        val counts = new EnumMap<SkillCardColor, Integer>(SkillCardColor.class);
        for (val card : CrisisCard.values()) {
            if (card.skillCheck() == null) {
                continue;
            }
            checks++;
            card.skillCheck().skillCheckColors().forEach(color -> counts.merge(color, 1, Integer::sum));
        }
        for (val color : SkillCardColor.values()) {
            NEED.put(color, color == SkillCardColor.TREACHERY ? 0 : counts.getOrDefault(color, 0) / (double) checks);
        }
    }

    private CardWorth() {
    }

    /**
     * The share of the Crisis deck's checks that count the colour: 0 for Treachery, which counts against them.
     */
    public static double need(SkillCardColor color) {
        return NEED.get(color);
    }

    /**
     * What the card is worth to the humans in hand: its strength where its colour counts, and its ability.
     */
    public static double human(SkillCard card) {
        val color = card.type().color();
        if (color == SkillCardColor.TREACHERY) {
            return 0;
        }
        return need(color) * STRENGTH * (1 + card.value()) * 4 + ability(card.type());
    }

    /**
     * What the card is worth to a human who can pilot: a Piloting card's ability works on his own fighter too.
     */
    public static double pilot(SkillCard card) {
        return human(card) + (card.type().color() == SkillCardColor.PILOTING ? ability(card.type()) : 0);
    }

    /**
     * What the card is worth to a Cylon: its strength against the checks that don't count its colour.
     */
    public static double cylon(SkillCard card) {
        val color = card.type().color();
        val against = color == SkillCardColor.TREACHERY ? 1 : 1 - need(color);
        return against * STRENGTH * (1 + card.value()) * 4;
    }

    /**
     * What the card is worth to a hidden Cylon, who plays as a human and keeps strong cards against the checks.
     */
    public static double hidden(SkillCard card) {
        return (human(card) + cylon(card)) / 2;
    }

    /**
     * The card the hand would miss least, by the worth given.
     */
    public static SkillCard cheapest(List<SkillCard> cards, ToDoubleFunction<SkillCard> worth) {
        SkillCard cheapest = null;
        for (val card : cards) {
            if (cheapest == null || worth.applyAsDouble(card) < worth.applyAsDouble(cheapest)) {
                cheapest = card;
            }
        }
        return cheapest;
    }

    // What playing the card for its ability is worth to the humans, besides its strength: the cards that change a
    // check, a roll or a turn the most count most.
    static double ability(SkillCardType type) {
        return switch (type) {
            case EXECUTIVE_ORDER, DECLARE_EMERGENCY, CRITICAL_SITUATION, BUILD_NUKE -> 0.5;
            case INVESTIGATIVE_COMMITTEE, JURY_RIGGED, STRATEGIC_PLANNING, REPAIR, MAXIMUM_FIREPOWER, A_SECOND_CHANCE,
                 SCIENTIFIC_RESEARCH, CONSOLIDATE_POWER -> 0.3;
            case EVASIVE_MANOEUVRES, CALCULATIONS, RUN_INTERFERENCE, BEST_OF_THE_BEST, MAJOR_VICTORY, IRON_WILL,
                 LAUNCH_SCOUT, LAUNCH_RESERVES, COMBAT_VETERAN, PROTECT_THE_FLEET, RAPTOR_SPECIALIST,
                 POPULAR_INFLUENCE, STATE_OF_EMERGENCY, UNORTHODOX_PLAN -> 0.2;
            default -> ABILITY;
        };
    }
}
