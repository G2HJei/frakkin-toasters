package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.INSPIRATIONAL_LEADER;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playOrPassDecisions;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

public class TotalSkillCheckStrengthEventProcessor extends EventProcessor<TotalSkillCheckStrengthEvent> {

    /**
     * The strength the cards in the matching and non-matching piles add up to now, as the total counts it. The table
     * shows it from the shuffle on, while the abilities may still change it.
     */
    public static int strength(GameView game) {
        val skillCheck = game.activeSkillCheck();
        val matchingStrength = skillCheck.matchingPile().cards().stream()
                .mapToInt(skillCheck::cardValue)
                .sum();
        val nonMatchingStrength = skillCheck.nonMatchingPile().cards().stream()
                .mapToInt(card -> nonMatchingCardStrength(game, card))
                .sum();
        return matchingStrength + nonMatchingStrength + allHandsOnDeckBonus(game);
    }

    @Override
    protected boolean isValid() {
        val skillCheck = game.activeSkillCheck();
        return skillCheck.totalStrength() == null
                && skillCheck.result() == null;
    }

    @Override
    public Followup process() {
        ops.skillCheck().totalStrength(strength(game));
        val followups = new ArrayList<Followup>();
        // no offers when nobody could play it (DeclareEmergencyEventProcessor.canPlay)
        if (DetermineSkillCheckResultEventProcessor.declareEmergencyChangesOutcome(game)) {
            followups.addAll(playOrPassDecisions(game, DECLARE_EMERGENCY));
        }
        followups.add(single(new DetermineSkillCheckResultEvent()));
        return all(followups.toArray(Followup[]::new));
    }

    // a non-matching card subtracts its strength, unless a card played before the check makes it count as positive
    private static int nonMatchingCardStrength(GameView game, SkillCard card) {
        val strength = game.activeSkillCheck().cardValue(card);
        return countsAsPositive(game, card) ? strength : -strength;
    }

    private static boolean countsAsPositive(GameView game, SkillCard card) {
        if (game.activeSkillCheck().cardValue(card) == 1 && inspirationalLeader(game)) {
            return true;
        }
        return countsPositive(game, card.type().color());
    }

    /**
     * Whether the non-matching cards of a color count positive: Engineering after "Scientific Research", Treachery after
     * "At Any Cost", Politics for the Chief of Staff. The table shows it too.
     */
    public static boolean countsPositive(GameView game, SkillCardColor color) {
        return switch (color) {
            case ENGINEERING -> playedBefore(game, SCIENTIFIC_RESEARCH);
            case TREACHERY -> playedBefore(game, AT_ANY_COST);
            case POLITICS -> game.activeSkillCheck().politicsCountPositive();
            default -> false;
        };
    }

    /**
     * All Hands on Deck, once resolved: "for each skill card in this check with a strength of 0, add 1 to the check's
     * total strength".
     */
    public static boolean zeroStrengthAddsOne(GameView game) {
        return game.activeSkillCheck().resolvedAbilities().contains(ALL_HANDS_ON_DECK);
    }

    private static int allHandsOnDeckBonus(GameView game) {
        val skillCheck = game.activeSkillCheck();
        if (!zeroStrengthAddsOne(game)) {
            return 0;
        }
        val zeroStrengthCards = skillCheck.dividedCards().stream()
                .filter(card -> skillCheck.cardValue(card) == 0)
                .count();
        return (int) zeroStrengthCards;
    }

    // "Inspirational Leader": on the check of a Crisis Card William Adama drew, 1 strength cards count positive. He drew
    // it when he is the current player and acts, which a Cylon at "Caprica" on his turn wouldn't be. Nothing in a check
    // changes who acts, so the strength before the total counts it as the total will.
    private static boolean inspirationalLeader(GameView game) {
        val acting = game.actingPlayer();
        return game.activeSkillCheck().type().onCrisisCard()
                && acting.number() == game.turn().currentPlayerNumber()
                && acting.hasAbility(INSPIRATIONAL_LEADER);
    }

    private static boolean playedBefore(GameView game, SkillCardType type) {
        return game.activeSkillCheck().playedBeforeSkillCheck().stream()
                .map(SkillCard::type)
                .anyMatch(type::equals);
    }
}
