package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

public class ViolentOutburstsEventProcessor extends EventProcessor<ViolentOutburstsEvent> {

    @Override
    public Followup process() {
        val currPlayer = game.currentPlayer();
        if (sendsCurrentPlayer(game)) {
            ops.player(currPlayer.number()).sendTo(game.sickbayFor(currPlayer));
        }
        return Followup.NONE;
    }

    // A character in the "Brig" or "Detention" stays there (rule 9.3.2, FAQ).
    public static boolean sendsCurrentPlayer(GameView game) {
        val currPlayer = game.currentPlayer();
        return currPlayer.isHuman() && game.locate(currPlayer.character()).isPresent() && !game.imprisoned(currPlayer);
    }
}
