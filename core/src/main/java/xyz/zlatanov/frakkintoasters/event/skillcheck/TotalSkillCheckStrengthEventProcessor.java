package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterStrengthTotaled;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;


import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.INSPIRATIONAL_LEADER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile.MATCHING;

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

    /**
     * What the cards put in face up ("Investigative Committee") add up to before the shuffle, each counted for the pile
     * it will go on. The table shows it while the Destiny cards still lie face down.
     */
    public static int shownStrength(GameView game) {
        val skillCheck = game.activeSkillCheck();
        return skillCheck.shownCards().stream()
                .mapToInt(card -> skillCheck.pileOf(card, game.oneStrengthCountsPositive()) == MATCHING
                        ? skillCheck.strength(card)
                        : -skillCheck.strength(card))
                .sum();
    }

    @Override
    protected boolean isValid() {
        val skillCheck = game.activeSkillCheck();
        return skillCheck.totalStrength() == null
                && skillCheck.result() == null;
    }

    @Override
    public Followup process() {
        if (inspires()) {
            ops.player(game.actingPlayer().number()).useAbility(INSPIRATIONAL_LEADER);
        }
        ops.skillCheck().totalStrength(strength(game));
        // no window when nobody could play "Declare Emergency" (PlayInterruptCardEventProcessor.canPlay)
        if (!DetermineSkillCheckResultEventProcessor.declareEmergencyChangesOutcome(game)) {
            return single(new DetermineSkillCheckResultEvent());
        }
        return all(new OpenInterruptWindowEvent(new AfterStrengthTotaled()), new DetermineSkillCheckResultEvent());
    }

    // "Inspirational Leader", where it turns a card of strength 1
    private boolean inspires() {
        val skillCheck = game.activeSkillCheck();
        return game.oneStrengthCountsPositive() && skillCheck.dividedCards().stream()
                .anyMatch(card -> skillCheck.pileOf(card, true) != skillCheck.pileOf(card, false));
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
