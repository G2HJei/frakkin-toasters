package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

public class RevealCrossroadsCardEventProcessor extends EventProcessor<RevealCrossroadsCardEvent> {

    @Override
    protected boolean isValid() {
        return game.crossroads() != null && !game.crossroads().revealed().contains(player.number());
    }

    @Override
    public Followup process() {
        val crossroads = game.crossroads();
        val card = crossroads.cards().get(player.number());
        if (card == null) {
            return NONE; // the deck ran out before his deal
        }
        val token = crossroads.tokens().get(player.number());
        ops.crossroads().reveal(player.number());
        // he resolves it, and makes the current player's choices on the way, as the phase interrupts the turn (choices.md)
        if (game.turn().actingPlayerNumber() != player.number()) {
            ops.actingPlayer(player.number());
        }
        return token == null
                ? one(new ChooseCrossroadsResultEvent(player.number(), BENEVOLENT), new ChooseCrossroadsResultEvent(player.number(), ANTAGONISTIC))
                : new CrossroadsCardFollowups(game, player.number()).result(card, token);
    }
}
