package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The space around Galactica as a seat sees it (bots plan, "The turn": threats first): the ships of each area, and what
 * killing a Cylon ship there is worth to the humans. A raider next to civilian ships destroys one when it activates, so
 * it is worth more there; a heavy raider is a boarding party to come.
 */
final class Board {

    static final Set<ShipType> FIGHTERS = Set.of(ShipType.VIPER, ShipType.VIPER_MARK_VII, ShipType.ASSAULT_RAPTOR);

    // what a raider's next activation threatens: a civilian ship (its resources), a fighter
    static final double         CIVILIAN_THREAT = 0.6;
    private static final double FIGHTER_THREAT  = 0.15;
    // a heavy raider's centurions to come
    private static final double BOARDING        = 0.4;
    // a basestar's attack on Galactica and its launches
    private static final double BASESTAR_THREAT = 0.6;

    private final List<ShipProjection>          ships;
    // the counts of each area, by the order of ShipType
    private final Map<Location, int[]>          areas = new EnumMap<>(Location.class);
    private final PositionValue.Weights         weights;

    private Board(List<ShipProjection> ships, PositionValue.Weights weights) {
        this.ships = ships;
        this.weights = weights;
        for (val ship : ships) {
            if (ship.location() != null && ship.location().isSpaceLocation()) {
                areas.computeIfAbsent(ship.location(), ignored -> new int[ShipType.values().length])[ship.type().ordinal()]++;
            }
        }
    }

    static Board of(GameProjection game, PositionValue.Weights weights) {
        return new Board(game.galactica().ships(), weights);
    }

    int count(Location area, ShipType type) {
        val counts = areas.get(area);
        return counts == null ? 0 : counts[type.ordinal()];
    }

    int fighters(Location area) {
        return FIGHTERS.stream().mapToInt(type -> count(area, type)).sum();
    }

    int cylonShips(Location area) {
        return count(area, ShipType.RAIDER) + count(area, ShipType.HEAVY_RAIDER) + count(area, ShipType.BASESTAR);
    }

    Set<Location> areas() {
        return areas.keySet();
    }

    Optional<ShipProjection> ship(int id) {
        return ships.stream().filter(ship -> ship.id() == id).findFirst();
    }

    /**
     * The fighter the character pilots, if he is in space.
     */
    Optional<ShipProjection> piloted(Character pilot) {
        return pilot == null ? Optional.empty()
                : ships.stream().filter(ship -> Objects.equals(ship.pilot(), pilot)).findFirst();
    }

    /**
     * What destroying the ship is worth to the humans: the ship, and what it would do next where it is.
     */
    double kill(ShipProjection ship) {
        val area = ship.location();
        return switch (ship.type()) {
            case RAIDER -> weights.raider() + (count(area, ShipType.CIVILIAN) > 0 ? CIVILIAN_THREAT
                    : fighters(area) > 0 ? FIGHTER_THREAT : 0);
            case HEAVY_RAIDER -> weights.heavyRaider() + BOARDING;
            case BASESTAR -> weights.basestar() + BASESTAR_THREAT;
            default -> 0;
        };
    }

    /**
     * What the Cylon ships of the area threaten to do when they next activate.
     */
    double danger(Location area) {
        val raiders = count(area, ShipType.RAIDER);
        val threatened = count(area, ShipType.CIVILIAN) > 0 ? CIVILIAN_THREAT : fighters(area) > 0 ? FIGHTER_THREAT : 0;
        return raiders * (weights.raider() + threatened) + count(area, ShipType.HEAVY_RAIDER) * BOARDING
                + count(area, ShipType.BASESTAR) * BASESTAR_THREAT;
    }

    /**
     * What every Cylon ship in space is worth to the humans gone, as a jump clears them.
     */
    double cleared() {
        double total = 0;
        for (val ship : ships) {
            if (ship.location() != null && ship.location().isSpaceLocation()) {
                total += kill(ship);
            }
        }
        return total;
    }

    int endangeredCivilians() {
        int endangered = 0;
        for (val area : areas.keySet()) {
            if (count(area, ShipType.RAIDER) > 0) {
                endangered += count(area, ShipType.CIVILIAN);
            }
        }
        return endangered;
    }
}
