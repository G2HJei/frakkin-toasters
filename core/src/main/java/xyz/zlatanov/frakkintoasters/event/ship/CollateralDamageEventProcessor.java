package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;

public class CollateralDamageEventProcessor extends EventProcessor<CollateralDamageEvent> {

    private static final int MOST = 3;

    /**
     * The attacking player's pick of how many raiders of the area go, 0 to 3: nothing to pick without raiders there.
     */
    public static Followup offer(GameView game, int playerNumber, Location area) {
        val most = most(game, area);
        return most == 0 ? NONE : one(IntStream.rangeClosed(0, most)
                .mapToObj(count -> new CollateralDamageEvent(playerNumber, area, count))
                .toArray(Event[]::new));
    }

    private static int most(GameView game, Location area) {
        return Math.min(MOST, game.boards().galactica().shipsIn(area, Raider.class).size());
    }

    @Override
    protected boolean isValid() {
        return event.area() != null && event.count() >= 0 && event.count() <= most(game, event.area());
    }

    @Override
    public Followup process() {
        galacticaBoard.shipsIn(event.area(), Raider.class).stream()
                .map(Ship::id)
                .sorted()
                .limit(event.count())
                .forEach(id -> ops.ship(id).destroy());
        return NONE;
    }
}
