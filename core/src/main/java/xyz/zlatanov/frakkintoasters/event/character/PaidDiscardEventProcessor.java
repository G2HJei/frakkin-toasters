package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;

public class PaidDiscardEventProcessor extends EventProcessor<PaidDiscardEvent> {

    /**
     * @return whether the player holds every card of a cost he names, at least one
     */
    public static boolean holds(GameView game, int playerNumber, List<SkillCard> cards) {
        if (cards == null || cards.isEmpty()) {
            return false;
        }
        val hand = new ArrayList<>(game.player(playerNumber).skillCards().cards());
        return cards.stream().allMatch(hand::remove);
    }

    @Override
    protected boolean isValid() {
        return isPlayer(event.discarderPlayerNumber()) && holds(game, event.discarderPlayerNumber(), event.cards());
    }

    @Override
    public Followup process() {
        int discarder = event.discarderPlayerNumber();
        if (!event.forLoveAsked()) {
            val athena = ForLoveEventProcessor.athenaFor(game, discarder, CHOSEN, event.cards().size());
            if (athena.isPresent()) {
                return one(new ForLoveOnPaidDiscardEvent(athena.get().number(), discarder, event.cards()),
                        new PaidDiscardEvent(discarder, event.cards(), true));
            }
        }
        return single(new DiscardSkillCardsEvent(discarder, event.cards()));
    }
}
