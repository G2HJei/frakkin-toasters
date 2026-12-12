package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import java.util.HashSet;
import java.util.List;

public class UnmannedVipersStrikeEventProcessor extends EventProcessor<UnmannedVipersStrikeEvent> {

    static List<HumanFighterView> unmannedVipersInSpace(GameView game) {
        return game.boards().galactica().shipsInSpace(HumanFighterView.class).stream()
                .filter(fighter -> (fighter instanceof Viper || fighter instanceof ViperMarkVII) && fighter.pilot() == null)
                .toList();
    }

    static boolean canStrike(GameView game) {
        val galactica = game.boards().galactica();
        return unmannedVipersInSpace(game).stream()
                .anyMatch(viper -> !galactica.shipsIn(galactica.locate((Ship) viper), Raider.class).isEmpty());
    }

    @Override
    protected boolean isValid() {
        return canStrike(game);
    }

    // One raider per viper, in the order of the vipers' ids: two vipers in an area destroy two raiders.
    @Override
    public Followup process() {
        val galactica = game.boards().galactica();
        val destroyed = new HashSet<Integer>();
        for (val viper : unmannedVipersInSpace(game)) {
            galactica.shipsIn(galactica.locate((Ship) viper), Raider.class).stream()
                    .filter(raider -> !destroyed.contains(raider.id()))
                    .findFirst()
                    .ifPresent(raider -> destroyed.add(raider.id()));
        }
        destroyed.forEach(id -> ops.ship(id).destroy());
        return Followup.NONE;
    }
}
