package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.MoveCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;

public class ArrangeCivilianShipsEventProcessor extends EventProcessor<ArrangeCivilianShipsEvent> {

    static List<CivilianShip> civilianShips(GameView game) {
        return game.boards().galactica().shipsInSpace(CivilianShip.class);
    }

    @Override
    protected boolean isValid() {
        return event.movedShipIds() != null;
    }

    @Override
    public Followup process() {
        val galactica = game.boards().galactica();
        if (event.movedShipIds().isEmpty()) {
            civilianShips(game).stream()
                    .filter(ship -> !player.revealedCivilianShipIds().contains(ship.id()))
                    .forEach(ship -> ops.player(player.number()).lookAtShip(ship.id()));
        }
        // each ship moves once, as "Communications" moves one, and the moves left follow
        val options = new ArrayList<Followup>();
        for (val ship : civilianShips(game)) {
            if (!event.movedShipIds().contains(ship.id())) {
                val moved = new ArrayList<>(event.movedShipIds());
                moved.add(ship.id());
                galactica.locate(ship).adjacentLocations().forEach(to -> options.add(all(
                        new MoveCivilianShipEvent(ship.id(), to), new ArrangeCivilianShipsEvent(player.number(), moved))));
            }
        }
        if (options.isEmpty()) {
            return NONE;
        }
        options.add(single(new NoOpEvent(player.number()))); // he may move none, or stop
        return one(options.toArray(Followup[]::new));
    }
}
