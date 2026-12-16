package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.stream.Stream;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.CYLON_FLEET_SPACE;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.DISABLED_HANGAR_BAY;

/**
 * The raiders and heavy raiders the basestars on the main game board launch.
 */
@NoArgsConstructor(access = PRIVATE)
public final class Launches {

    /**
     * Launches the ships from each basestar that can.
     *
     * @return the current player's choice of how many each of the two basestars launches when there are too few ships for
     * both (rules 11.4.2.3 and 13.4). It makes no difference, and isn't asked, when they share a space area
     */
    public static Followup fromEachBasestar(GameView game, GameOps ops, ShipType type, int perBasestar) {
        val galactica = game.boards().galactica();
        val basestars = galactica.shipsInSpace(BasestarView.class).stream().filter(Launches::canLaunch).toList();
        int left = left(game, type);
        boolean enough = left >= basestars.size() * perBasestar;
        if (left == 0 || enough || basestars.stream().map(galactica::locate).distinct().count() == 1) {
            basestars.forEach(basestar -> launch(ops, basestar.id(), type, perBasestar));
            return NONE;
        }
        return split(basestars.getFirst().id(), basestars.getLast().id(), type, perBasestar, left);
    }

    /**
     * @return whether the basestar can launch raiders or heavy raiders: not with a "Disabled Hangar" token on it (rule
     * 11.7.3), wherever the launch comes from
     */
    static boolean canLaunch(BasestarView basestar) {
        return !basestar.damage().contains(DISABLED_HANGAR_BAY);
    }

    /**
     * @return how many ships of the type can still be placed on the main game board: the ones in the supply, then those on
     * the Cylon Fleet board (rule 11.4.2)
     */
    public static int left(GameView game, ShipType type) {
        val fleet = game.boards().cylonFleet();
        return game.cylonShips().available(type)
                + CYLON_FLEET_SPACE.locations().stream()
                .mapToInt(area -> fleet.shipsIn(area, type.shipClass()).size())
                .sum();
    }

    static void launch(GameOps ops, int basestarId, ShipType type, int count) {
        switch (type) {
            case RAIDER -> ops.ship(basestarId).launchRaiders(count);
            case HEAVY_RAIDER -> {
                for (int i = 0; i < count; i++) {
                    ops.ship(basestarId).launchHeavyRaider();
                }
            }
            default -> throw new FrakCallTheAdmiralException();
        }
    }

    private static Followup split(int firstId, int secondId, ShipType type, int perBasestar, int left) {
        val options = new ArrayList<Followup>();
        for (int first = Math.min(perBasestar, left); first >= Math.max(0, left - perBasestar); first--) {
            options.add(all(Stream.of(new LaunchShipsEvent(firstId, type, first), new LaunchShipsEvent(secondId, type, left - first))
                    .filter(launch -> launch.count() > 0)
                    .toArray(Event[]::new)));
        }
        return one(options.toArray(Followup[]::new));
    }
}
