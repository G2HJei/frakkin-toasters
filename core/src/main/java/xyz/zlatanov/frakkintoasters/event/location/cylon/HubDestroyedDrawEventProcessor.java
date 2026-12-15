package xyz.zlatanov.frakkintoasters.event.location.cylon;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.board.Location.CYLON_FLEET;

public class HubDestroyedDrawEventProcessor extends EventProcessor<HubDestroyedDrawEvent> {

    @Override
    protected boolean isValid() {
        return player.character() != null && game.boards().galactica().hubDestroyed();
    }

    @Override
    public Followup process() {
        if (ResurrectionShipEventProcessor.canAct(game)) {
            ops.player(player.number()).drawSuperCrisisCard();
        }
        if (player.isInfiltrating()) {
            // Athena activated it with "Resolute": she moves to the "Cylon Fleet" and no longer Infiltrates (A2.1.1.1). It
            // isn't the return action: from the "Brig" she keeps her Skill Cards (rule 6.2.3.5).
            ops.player(player.number()).endInfiltration(CYLON_FLEET);
            return NONE;
        }
        ops.player(player.number()).moveTo(CYLON_FLEET);
        return NONE;
    }
}
