package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.character.ActionCosts.RELUCTANT_CARDS;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;

public class ReluctantDiscardEventProcessor extends EventProcessor<ReluctantDiscardEvent> {

    @Override
    protected boolean isValid() {
        return isPlayer(event.discarderPlayerNumber()) && event.played() != null
                && game.player(event.discarderPlayerNumber()).skillCards().size() > RELUCTANT_CARDS;
    }

    @Override
    public Followup process() {
        val discarder = event.discarderPlayerNumber();
        if (!event.forLoveAsked()) {
            val athena = ForLoveEventProcessor.athenaFor(game, discarder, CHOSEN, RELUCTANT_CARDS);
            if (athena.isPresent()) {
                return one(new ForLoveEvent(athena.get().number(), discarder, CHOSEN, RELUCTANT_CARDS),
                        new ReluctantDiscardEvent(discarder, event.played(), true));
            }
        }
        return ActionCosts.otherCards(game.player(discarder), event.played());
    }
}
