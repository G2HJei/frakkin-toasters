package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Comparator;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;

public class ScanRaidersEventProcessor extends EventProcessor<ScanRaidersEvent> {

    // His pick of the area of the next raider to go, while raiders are left on the main board.
    static Followup offer(GameView game, int playerNumber, int count) {
        if (count <= 0) {
            return NONE;
        }
        val options = LocationsArea.GALACTICA_SPACE.locations().stream()
                .filter(area -> !game.boards().galactica().shipsIn(area, Raider.class).isEmpty())
                .map(area -> new ScanRaidersEvent(playerNumber, area, count))
                .toArray(Event[]::new);
        return options.length == 0 ? NONE : one(options);
    }

    @Override
    protected boolean isValid() {
        return event.count() > 0 && event.area() != null && LocationsArea.GALACTICA_SPACE.locations().contains(event.area())
                && !galacticaBoard.shipsIn(event.area(), Raider.class).isEmpty();
    }

    @Override
    public Followup process() {
        val raider = galacticaBoard.shipsIn(event.area(), Raider.class).stream().min(Comparator.comparingInt(Ship::id)).orElseThrow();
        ops.ship(raider.id()).destroy();
        return offer(game, player.number(), event.count() - 1);
    }
}
