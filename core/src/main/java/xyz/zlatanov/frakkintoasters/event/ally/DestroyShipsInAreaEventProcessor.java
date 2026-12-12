package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;

public class DestroyShipsInAreaEventProcessor extends EventProcessor<DestroyShipsInAreaEvent> {

    static List<Ship> targets(GameView game, AllyCard card, Location area) {
        if (area == null || !LocationsArea.GALACTICA_SPACE.locations().contains(area)) {
            return List.of();
        }
        return game.boards().galactica().shipsIn(area).stream()
                .filter(ship -> card == AllyCard.BRENDAN_HOT_DOG_COSTANZA
                        ? ship instanceof Raider
                        : ship instanceof Raider || ship instanceof HeavyRaider || ship instanceof Basestar)
                .limit(card == AllyCard.BRENDAN_HOT_DOG_COSTANZA ? 2 : Long.MAX_VALUE)
                .toList();
    }

    @Override
    protected boolean isValid() {
        return (event.card() == AllyCard.BRENDAN_HOT_DOG_COSTANZA || event.card() == AllyCard.LEOBEN_CONOY)
                && !targets(game, event.card(), event.area()).isEmpty();
    }

    @Override
    public Followup process() {
        targets(game, event.card(), event.area()).forEach(ship -> ops.ship(ship.id()).destroy());
        return Followup.NONE;
    }
}
