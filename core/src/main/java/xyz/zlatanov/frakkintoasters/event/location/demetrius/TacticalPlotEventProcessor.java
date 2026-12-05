package xyz.zlatanov.frakkintoasters.event.location.demetrius;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.deck.LookAtTopCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class TacticalPlotEventProcessor extends LocationActionProcessor<TacticalPlotEvent> {

    public static boolean canAct(GameView game, PlayerView player) {
        return BridgeEventProcessor.missionsLeft(game) > 0;
    }

    @Override
    protected Followup act() {
        return single(new LookAtTopCardEvent(player.number(), DeckId.MISSION));
    }
}
