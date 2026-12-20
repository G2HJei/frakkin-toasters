package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardReveals;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;

import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.takesCylonAction;

public class BreedersCanyonCylonEventProcessor extends LocationActionProcessor<BreedersCanyonCylonEvent> {

    @Override
    protected boolean isValidAction() {
        return takesCylonAction(game, player);
    }

    // It resolves as a card drawn at "Caprica" does, and is the turn's Crisis Card: its icon activates, also in the turn
    // of a Cylon player, which has no Activate Cylon Ships step of its own (choices.md).
    @Override
    protected Followup act() {
        val card = ops.player(player.number()).drawCrisisCard();
        ops.playCrisisCard(card);
        ops.skipPrepareForJump();
        if (!game.currentPlayer().isHuman()) {
            ops.addCardActivation();
        }
        return CrisisCardReveals.drawn(game, card, player.number());
    }
}
