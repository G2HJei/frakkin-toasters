package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.HumanDelusionEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.QuickFixEventProcessor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.RESTORE_ORDER;

public class ShuffleAndDivideCardsEventProcessor extends EventProcessor<ShuffleAndDivideCardsEvent> {

    @Override
    public Followup process() {
        ops.skillCheck().shuffleAndDivideCards();
        // "Human Delusion" adds its cards before "Quick Fix" discards one and before the abilities, which resolve on them
        // too (the BoardGameGeek FAQ's sequence).
        val delusion = HumanDelusionEventProcessor.offer(game);
        return delusion == NONE ? resolveCards(game) : allOf(delusion, single(new ResolveRevealedCardsEvent()));
    }

    static Followup resolveCards(GameView game) {
        val cardsWithAbilities = game.activeSkillCheck().dividedCards().stream()
                .filter(SkillCard::hasSkillCheckAbility)
                .toList();
        val followups = new ArrayList<Followup>();
        followups.add(QuickFixEventProcessor.offer(game));
        if (!cardsWithAbilities.isEmpty() && !abilitiesNotResolved(game)) {
            followups.add(single(new DetermineSkillCheckAbilitiesOrderEvent(game.turn().currentPlayerNumber(), cardsWithAbilities)));
        }
        // The skill check ability icon triggers the "consequence" result of a crisis, whatever happens to the
        // ability (rule 10.4.3).
        if (!cardsWithAbilities.isEmpty()) {
            followups.add(single(new ResolveConsequencesEvent()));
        }
        // After all skill abilities (rule 10.4.4).
        if (reckless(game)) {
            followups.add(single(new DrawAndResolveRecklessCardsEvent()));
        }
        followups.add(single(new TotalSkillCheckStrengthEvent()));
        return allOf(followups.toArray(Followup[]::new));
    }

    /**
     * Whether a "Reckless" card was played before the check, which reveals Treachery cards into it after the abilities.
     */
    public static boolean reckless(GameView game) {
        return game.activeSkillCheck().playedBeforeSkillCheck().stream().anyMatch(card -> card.type().reckless());
    }

    /**
     * "Restore Order": "Do not resolve skill check abilities while resolving this skill check."
     */
    public static boolean abilitiesNotResolved(GameView game) {
        return game.onMission() // rule 9.9.3.2
                || game.activeSkillCheck().playedBeforeSkillCheck().stream().anyMatch(card -> card.type() == RESTORE_ORDER);
    }
}
