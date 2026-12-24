package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.SimultaneousDraws;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class ChangeOfPlansDrawEventProcessor extends EventProcessor<ChangeOfPlansDrawEvent> {

    static Followup draws(GameView game) {
        return SimultaneousDraws.of(playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(PlayerView::isHuman)
                .toList(), human -> 2);
    }

    @Override
    public Followup process() {
        return draws(game);
    }
}
