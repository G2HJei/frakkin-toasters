package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;
import java.util.Set;


public class DiscardSkillCardsEventProcessor extends EventProcessor<DiscardSkillCardsEvent> {

    @Override
    protected boolean isValid() {
        return holdsSkillCards(event.cards()) && meetsDiscardLimit(player, event.cards(), event.discardLimit());
    }

    @Override
    public Followup process() {
        ops.player(player.number()).discard(event.cards().toArray(SkillCard[]::new));
        // Discarding a given number of cards is always a choice, even when the player has no other cards (rule A2.3.8.1).
        return TreacheryDiscards.mutinyCardFor(game, ops, player.number(), event.cards());
    }

    static boolean meetsDiscardLimit(PlayerView player, List<SkillCard> cards, EventConstraint discardLimit) {
        int hand = player.skillCards().size();
        return switch (discardLimit) {
            case null -> true;
            case DISCARD_EXACTLY_1 -> discardsExactly(1, cards, hand);
            case DISCARD_EXACTLY_2 -> discardsExactly(2, cards, hand);
            case DISCARD_EXACTLY_3 -> discardsExactly(3, cards, hand);
            case DISCARD_EXACTLY_4 -> discardsExactly(4, cards, hand);
            case DISCARD_EXACTLY_5 -> discardsExactly(5, cards, hand);
            case DISCARD_EXACTLY_6 -> discardsExactly(6, cards, hand);
            case DISCARD_DOWN_TO_HAND_LIMIT -> hand - cards.size() == player.handLimit();
            case DISCARD_DOWN_TO_1 -> hand - cards.size() == 1;
            case DISCARD_DOWN_TO_3 -> hand - cards.size() == 3;
            case DISCARD_DOWN_TO_4 -> hand - cards.size() == 4;
            default -> throw new FrakCallTheAdmiralException();
        };
    }

    // A player with fewer Skill Cards than that discards all of them.
    private static boolean discardsExactly(int count, List<SkillCard> cards, int hand) {
        return cards.size() == Math.min(count, hand);
    }
}
