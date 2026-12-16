package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.ship.AlikeShips.BEST_VIPER_FIRST;

public class RagnarAnchorageEventProcessor extends EventProcessor<RagnarAnchorageEvent> {

    private static final int VIPERS = 3;
    private static final int RAPTORS = 1;

    /**
     * @return the Admiral's choice of how many ships he repairs, the most first, or none: the card says "may", and a
     * hidden Cylon Admiral may repair nothing. {@link Followup#NONE} when nothing can be repaired
     */
    public static Followup offer(GameView game, int admiral) {
        int vipers = vipers(game).size();
        int raptors = raptors(game).size();
        if (vipers == 0 && raptors == 0) {
            return NONE;
        }
        val options = new ArrayList<Event>();
        for (int v = vipers; v >= 0; v--) {
            for (int r = raptors; r >= 0; r--) {
                if (v + r > 0) {
                    options.add(new RagnarAnchorageEvent(admiral, v, r));
                }
            }
        }
        options.add(new NoOpEvent(admiral));
        return one(options.toArray(Event[]::new));
    }

    @Override
    protected boolean isValid() {
        return game.playerNumber(game.admiral()) == event.playerNumber()
                && event.vipers() >= 0 && event.raptors() >= 0 && event.vipers() + event.raptors() > 0
                && event.vipers() <= vipers(game).size()
                && event.raptors() <= raptors(game).size();
    }

    @Override
    public Followup process() {
        vipers(game).stream().limit(event.vipers()).forEach(ship -> ops.ship(ship.id()).repair());
        raptors(game).stream().limit(event.raptors()).forEach(ship -> ops.ship(ship.id()).repair());
        return NONE;
    }

    // Simplified: the Admiral chooses how many, not which, because a repaired ship is as good as any other of its kind.
    private static List<Ship> vipers(GameView game) {
        return repairable(game, ship -> ship instanceof Viper || ship instanceof AssaultRaptor)
                .sorted(BEST_VIPER_FIRST)
                .limit(VIPERS)
                .toList();
    }

    private static List<Ship> raptors(GameView game) {
        return repairable(game, Raptor.class::isInstance)
                .sorted(Comparator.comparingInt(Ship::id))
                .limit(RAPTORS)
                .toList();
    }

    // "These ships may be damaged or even destroyed."
    private static Stream<Ship> repairable(GameView game, Predicate<Ship> kind) {
        val damaged = game.boards().galactica().damagedShips().stream().map(Ship.class::cast);
        val destroyed = game.removedComponents().items().stream()
                .filter(Ship.class::isInstance)
                .map(Ship.class::cast);
        return Stream.concat(damaged, destroyed).filter(kind);
    }
}
