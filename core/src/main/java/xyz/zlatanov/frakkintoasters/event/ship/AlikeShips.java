package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Ships of one type in one place, with the same pilot and damage, are alike: whichever is picked, the game goes on the
 * same, so a choice between them offers only the first, and a single kind needs no choice. A civilian ship is never
 * alike, as what it carries is hidden and some players may have looked.
 */
public final class AlikeShips {

    /**
     * Mark VIIs, then assault raptors, which count as vipers (rule 11.3.2.2), then vipers: the order ships come back in
     * where nobody is asked which one.
     */
    public static final Comparator<Ship> BEST_VIPER_FIRST = Comparator
            .<Ship>comparingInt(ship -> ship instanceof ViperMarkVII ? 0 : ship instanceof AssaultRaptor ? 1 : 2)
            .thenComparingInt(Ship::id);

    private AlikeShips() {
    }

    public static <T extends Ship> List<T> firstOfEachKind(GameView game, Collection<T> ships) {
        val first = new LinkedHashMap<Object, T>();
        ships.forEach(ship -> first.putIfAbsent(kind(game, ship), ship));
        return List.copyOf(first.values());
    }

    private static Object kind(GameView game, Ship ship) {
        if (ship instanceof CivilianShip) {
            return ship.id();
        }
        val galactica = game.boards().galactica();
        val inReserves = galactica.reserves().stream().anyMatch(reserve -> reserve.id() == ship.id());
        val pilot = ship instanceof HumanFighterView fighter ? fighter.pilot() : null;
        val damage = ship instanceof Basestar basestar ? basestar.damage().stream().sorted().toList() : List.of();
        return new Kind(ship.getClass(), inReserves ? null : galactica.locate(ship), pilot, damage);
    }

    private record Kind(Class<?> type, Location place, Character pilot, List<?> damage) {
    }
}
