package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ViolentOutburstsEventProcessor extends EventProcessor<ViolentOutburstsEvent> {

    @Override
    public Followup process() {
        val currPlayer = game.currentPlayer();
        // A character in the "Brig" or "Detention" stays there (rule 9.3.2, FAQ).
        if (currPlayer.isHuman() && game.locate(currPlayer.character()).isPresent() && !game.imprisoned(currPlayer)) {
            ops.player(currPlayer.number()).sendTo(game.sickbayFor(currPlayer));
        }
        return Followup.NONE;
    }
}
