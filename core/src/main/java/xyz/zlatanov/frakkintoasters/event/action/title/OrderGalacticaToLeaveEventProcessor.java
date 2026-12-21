package xyz.zlatanov.frakkintoasters.event.action.title;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.newcaprica.LeaveNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class OrderGalacticaToLeaveEventProcessor extends EventProcessor<OrderGalacticaToLeaveEvent> {

    // From wherever the Admiral is, "Detention" and New Caprica too, where he is left behind with the others
    // (choices.md).
    public static boolean canAct(GameView game, PlayerView player) {
        return player.isHuman()
                && player.character() != null
                && player.character() == game.admiral()
                && game.galacticaInOrbit();
    }

    @Override
    protected boolean isValid() {
        return canAct(game, player);
    }

    @Override
    public Followup process() {
        return single(new LeaveNewCapricaEvent());
    }
}
