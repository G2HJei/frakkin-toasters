package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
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
 * The space around Galactica as a seat sees it (agents/bots.md, "Policies"): the ships of each area, and what
 * killing a Cylon ship there is worth to the humans. A raider attacks a fighter of its area first and destroys a
 * civilian ship there only when none is left, so a fighter shields the civilian ships beside it; a raider that reaches
 * one costs what a civilian ship is worth in the position, more as the population falls. A heavy raider is a boarding
 * party to come.
 */
final class Board {

    static final Set<ShipType> FIGHTERS = Set.of(ShipType.VIPER, ShipType.VIPER_MARK_VII, ShipType.ASSAULT_RAPTOR);

    // an unseen civilian ship: the deck's 12 ships hold 12 population, 1 fuel and 1 morale
    static final Effect CIVILIAN_LOST = Effect.of(Map.of(Measure.POPULATION, -1.0, Measure.FUEL, -1 / 12.0,
            Measure.MORALE, -1 / 12.0, Measure.CIVILIAN_SHIPS, -1.0));
    // the chance an area's raiders activate before the humans deal with them: a Crisis Card in three or so activates
    // them, and an area waits a turn or two
    private static final double ACTIVATES       = 0.6;
    // the raiders a fighter holds off: each attack on it hits at 5+, so about the second one takes it out
    private static final int    HELD_OFF        = 2;
    // what a raider's attack on a fighter threatens: the fighter half the time
    private static final double FIGHTER_THREAT  = 0.15;
    // a heavy raider's centurions to come
    private static final double BOARDING        = 0.4;
    // a basestar's attack on Galactica and its launches
    private static final double BASESTAR_THREAT = 0.6;
    // a fighter's later attack on the best target of its area, against one now
    private static final double LATER           = 0.3;
    private static final double VIPER_HITS_RAIDER       = 6 / 8.0;
    private static final double VIPER_HITS_HEAVY_RAIDER = 2 / 8.0;

    private final List<ShipProjection>  ships;
    // the counts of each area, by the order of ShipType
    private final Map<Location, int[]>  areas = new EnumMap<>(Location.class);
    private final PositionValue.Weights weights;
    private final double                civilianLoss;
    private final double                civilianThreat;

    private Board(List<ShipProjection> ships, PositionValue.Weights weights, double civilianLoss) {
        this.ships = ships;
        this.weights = weights;
        this.civilianLoss = civilianLoss;
        this.civilianThreat = ACTIVATES * civilianLoss;
        for (val ship : ships) {
            if (ship.location() != null && ship.location().isSpaceLocation()) {
                areas.computeIfAbsent(ship.location(), ignored -> new int[ShipType.values().length])[ship.type().ordinal()]++;
            }
        }
    }

    static Board of(GameProjection game, PositionValue.Weights weights) {
        val lost = PositionValue.stakes(Position.of(game), Effect.NONE, CIVILIAN_LOST, weights);
        return new Board(game.galactica().ships(), weights, Math.max(0, lost));
    }

    /**
     * What losing a civilian ship of unseen cargo costs the humans in the position.
     */
    double civilianLoss() {
        return civilianLoss;
    }

    /**
     * What a raider that reaches a civilian ship costs the humans, by the chance it activates first.
     */
    double civilianThreat() {
        return civilianThreat;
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
            case RAIDER -> danger(area) - danger(area, 0, -1);
            case HEAVY_RAIDER -> weights.heavyRaider() + BOARDING;
            case BASESTAR -> weights.basestar() + BASESTAR_THREAT;
            default -> 0;
        };
    }

    /**
     * What the Cylon ships of the area threaten to do when they next activate.
     */
    double danger(Location area) {
        return danger(area, 0, 0);
    }

    // with that many more fighters and raiders there
    private double danger(Location area, int moreFighters, int moreRaiders) {
        val raiders = Math.max(0, count(area, ShipType.RAIDER) + moreRaiders);
        val held = Math.min(raiders, HELD_OFF * Math.max(0, fighters(area) + moreFighters));
        val civilians = count(area, ShipType.CIVILIAN);
        val loose = Math.min(civilians, raiders - held);
        return raiders * weights.raider() + held * FIGHTER_THREAT + loose * civilianThreat
                + count(area, ShipType.HEAVY_RAIDER) * BOARDING + count(area, ShipType.BASESTAR) * BASESTAR_THREAT;
    }

    /**
     * What one more fighter in the area is worth to the humans: the civilian ships it shields from the raiders there,
     * less the attacks it draws, and its later attack on the best target there.
     */
    double arrival(Location area) {
        return area == null ? 0 : danger(area) - danger(area, 1, 0) + LATER * bestTarget(area);
    }

    /**
     * What the area loses when one of its fighters leaves.
     */
    double departure(Location area) {
        return area == null ? 0 : danger(area, -1, 0) - danger(area) + LATER * bestTarget(area);
    }

    private double bestTarget(Location area) {
        double best = 0;
        for (val ship : ships) {
            if (ship.location() == area) {
                val hit = switch (ship.type()) {
                    case RAIDER -> VIPER_HITS_RAIDER;
                    case HEAVY_RAIDER -> VIPER_HITS_HEAVY_RAIDER;
                    default -> 0;
                };
                best = Math.max(best, hit * kill(ship));
            }
        }
        return best;
    }

    /**
     * The raiders of the area that no fighter holds off: each destroys a civilian ship there when it activates.
     */
    int looseRaiders(Location area) {
        val raiders = count(area, ShipType.RAIDER);
        return Math.max(0, raiders - HELD_OFF * fighters(area));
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

    /**
     * The civilian ships the raiders of their area will reach: no fighter there holds them off.
     */
    int endangeredCivilians() {
        int endangered = 0;
        for (val area : areas.keySet()) {
            endangered += Math.min(count(area, ShipType.CIVILIAN), looseRaiders(area));
        }
        return endangered;
    }
}
