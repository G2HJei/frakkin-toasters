package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;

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

    // a non-matching card subtracts its strength, unless it counts positive in a check divided before such cards went to
    // the matching pile
    private static int nonMatchingCardStrength(GameView game, SkillCard card) {
        val strength = game.activeSkillCheck().cardValue(card);
        return countsAsPositive(game, card) ? strength : -strength;
    }

    private static boolean countsAsPositive(GameView game, SkillCard card) {
        if (game.activeSkillCheck().cardValue(card) == 1 && game.oneStrengthCountsPositive()) {
            return true;
        }
        return game.activeSkillCheck().countsPositive(card.type().color());
    }

    private static int allHandsOnDeckBonus(GameView game) {
        val skillCheck = game.activeSkillCheck();
        if (!skillCheck.zeroStrengthAddsOne()) {
            return 0;
        }
        val zeroStrengthCards = skillCheck.dividedCards().stream()
                .filter(card -> skillCheck.cardValue(card) == 0)
                .count();
        return (int) zeroStrengthCards;
    }
}
