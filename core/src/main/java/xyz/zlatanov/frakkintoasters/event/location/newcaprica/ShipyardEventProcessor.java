package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveToGalacticaEventProcessor;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PrepareCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.takesHumanAction;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEventProcessor.canEvacuate;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEventProcessor.canEvacuateTo;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.PrepareCivilianShipEventProcessor.canPrepare;

public class ShipyardEventProcessor extends LocationActionProcessor<ShipyardEvent> {

    public static boolean canAct(GameView game) {
        return canPrepare(game) || canEvacuate(game);
    }

    @Override
    protected boolean isValidAction() {
        return takesHumanAction(game, player)
                && (event.launchArea() == null ? canPrepare(game) : canEvacuateTo(game, event.launchArea()));
    }

    @Override
    protected Followup act() {
        if (event.launchArea() == null) {
            return single(new PrepareCivilianShipEvent(player.number()));
        }
        return allOf(single(new EvacuateCivilianShipEvent(player.number(), event.launchArea())),
                MoveToGalacticaEventProcessor.offer(game, player.number()));
    }
}
