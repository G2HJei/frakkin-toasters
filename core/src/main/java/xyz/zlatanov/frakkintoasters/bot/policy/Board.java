package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.eval.Effect;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.CylonFleetProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.CylonFleetBoard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.track.Pursuit;

import java.util.Comparator;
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
    // the nuke's rolls (rule 11.6.1), and a damaged basestar against a destroyed one
    private static final int    NUKE_DAMAGES          = 2;
    private static final int    NUKE_DESTROYS_RAIDERS = 7;
    private static final int    NUKE_DESTROYS_ALL     = 8;
    private static final int    RAIDERS_NUKED         = 3;
    private static final double NUKE_DAMAGE           = 0.4;
    // a fighter's later attack on the best target of its area, against one now
    private static final double LATER           = 0.3;
    private static final double VIPER_HITS_RAIDER       = 6 / 8.0;
    private static final double VIPER_HITS_HEAVY_RAIDER = 2 / 8.0;
    // vipers launch into the areas of Galactica's launch tubes
    static final List<Location> LAUNCH_AREAS = List.of(Location.GALACTICA_SPACE_2, Location.GALACTICA_SPACE_4);
    // a civilian ship's chance of being lost to the raiders before the humans act again: raiders of its area that a
    // fighter holds off reach it once the fighter falls, raiders next to it move in on one activation (toward the
    // nearest civilian ship) and destroy it on the next, and with a Cylon ship anywhere in space, a later launch may
    // come for it
    private static final double HELD_DANGER     = 0.2;
    private static final double ADJACENT_DANGER = 0.3;
    private static final double DISTANT_DANGER  = 0.08;
    private static final double CALM_DANGER     = 0.05;
    private static final double MOST_DANGER     = 0.8;
    // the battle goes badly with this many raiders in space and a civilian ship in their reach, or with Galactica this
    // damaged: the weapons that clear many raiders at once count more, and more again with the population low
    private static final int    MANY_RAIDERS    = 4;
    // the Cylon ships around Galactica, a basestar counting two, that make a battle
    private static final int    BATTLE          = 5;
    // a board with fewer raiders than this and no more basestars than that is nearly empty
    private static final int    FEW_RAIDERS     = 3;
    private static final int    FEW_BASESTARS   = 1;
    private static final int    BADLY_DAMAGED   = 3;
    private static final double PRESSED         = 0.5;
    private static final int    LOW_POPULATION  = 5;
    private static final double LOW_PRESSED     = 1.5;
    // a raider moves an area an activation, toward the nearest civilian ship: each area between them halves its
    // reach; one that a fighter of its area holds off attacks the fighter first
    private static final double FALLOFF         = 0.5;
    private static final double HELD_REACH      = 1 / 3.0;
    // the Cylon Fleet board's raiders, by how soon the pursuit track's auto attack brings them to the main board: at
    // its next advance, or at the one after
    private static final double NEXT_AUTO_ATTACK  = 0.6;
    private static final double LATER_AUTO_ATTACK = 0.25;
    // civilian ships enough for the vipers to escort while no raider threatens them yet
    private static final int    MANY_CIVILIANS    = 3;
    // the most civilian ships in Galactica's space it is clear with, for a pilot to land his assault raptor
    private static final int    CLEAR_CIVILIANS   = 2;
    // a pilot launches closer to the civilian ships, which the raiders come for: each counts this much in his area,
    // halved for each area between (FALLOFF)
    private static final double NEAR_CIVILIAN     = 0.05;

    private final List<ShipProjection>  ships;
    // the counts of each area, by the order of ShipType
    private final Map<Location, int[]>  areas = new EnumMap<>(Location.class);
    // the Cylon Fleet board's raiders, by the area of the main board the auto attack moves them to (rule 11.4)
    private final Map<Location, Integer> coming = new EnumMap<>(Location.class);
    private final double                comingSoon;
    private final PositionValue.Weights weights;
    private final double                civilianLoss;
    private final double                civilianThreat;
    private final double                pressure;
    private final boolean               jumpNear;
    private final boolean               quiet;

    private Board(List<ShipProjection> ships, CylonFleetProjection fleet, PositionValue.Weights weights,
                  double civilianLoss, Position position) {
        this.ships = ships;
        this.weights = weights;
        this.civilianLoss = civilianLoss;
        this.civilianThreat = ACTIVATES * civilianLoss;
        for (val ship : ships) {
            if (ship.location() != null && ship.location().isSpaceLocation()) {
                areas.computeIfAbsent(ship.location(), ignored -> new int[ShipType.values().length])[ship.type().ordinal()]++;
            }
        }
        this.comingSoon = fleet == null ? 0 : switch (Pursuit.AUTO_ATTACK.ordinal() - fleet.pursuit().ordinal()) {
            case 1 -> NEXT_AUTO_ATTACK;
            case 2 -> LATER_AUTO_ATTACK;
            default -> 0;
        };
        if (fleet != null) {
            for (val ship : fleet.ships()) {
                val area = CylonFleetBoard.MOVE_TO_GALACTICA_MAP.get(ship.location());
                if (ship.type() == ShipType.RAIDER && area != null) {
                    coming.merge(area, 1, Integer::sum);
                }
            }
        }
        this.pressure = pressure(position);
        this.jumpNear = position.level(Measure.JUMP) >= JumpPreparation.MINUS_1.ordinal();
        this.quiet = nearlyEmpty(ships.stream().filter(ship -> areas.containsKey(ship.location())).toList())
                && (fleet == null || nearlyEmpty(fleet.ships()));
    }

    static Board of(GameProjection game, PositionValue.Weights weights) {
        val position = Position.of(game);
        val lost = PositionValue.stakes(position, Effect.NONE, CIVILIAN_LOST, weights);
        return new Board(game.galactica().ships(), game.cylonFleet(), weights, Math.max(0, lost), position);
    }

    private double pressure(Position position) {
        val raiders = raiders();
        double pressed = 0;
        if (raiders >= MANY_RAIDERS && civiliansInReach() > 0) {
            pressed += PRESSED;
        }
        if (position.level(Measure.GALACTICA_DAMAGE) >= BADLY_DAMAGED) {
            pressed += PRESSED;
        }
        if (position.level(Measure.POPULATION) <= LOW_POPULATION) {
            pressed *= LOW_PRESSED;
        }
        return 1 + pressed;
    }

    /**
     * How badly the battle goes, 1 when it doesn't: many raiders with civilian ships in their reach, or Galactica
     * damaged three times or more, each counting more with the population low. What clears many raiders at once (the
     * nuke, "Main Batteries", "Best of the Best") is worth this many times what it destroys.
     */
    double pressure() {
        return pressure;
    }

    private static boolean nearlyEmpty(List<ShipProjection> ships) {
        val basestars = ships.stream().filter(ship -> ship.type() == ShipType.BASESTAR).count();
        val raiders = ships.stream()
                .filter(ship -> ship.type() == ShipType.RAIDER || ship.type() == ShipType.HEAVY_RAIDER).count();
        return raiders < FEW_RAIDERS && basestars <= FEW_BASESTARS;
    }

    /**
     * Whether both Galactica's space and the Cylon Fleet board are nearly empty of Cylon ships.
     */
    boolean quiet() {
        return quiet;
    }

    /**
     * How much the fight in space needs the humans who fly: nothing in a calm game, 1 with many Cylon ships or many
     * civilian ships around Galactica, 2 once raiders reach a civilian ship.
     */
    int battle() {
        if (raidersReachCivilians()) {
            return 2;
        }
        return cylonShipCount() >= BATTLE || civilians().size() >= MANY_CIVILIANS ? 1 : 0;
    }

    /**
     * The Cylon ships around Galactica, a basestar counting two: it launches raiders whenever it activates.
     */
    int cylonShipCount() {
        return areas.keySet().stream().mapToInt(area -> count(area, ShipType.RAIDER) + count(area, ShipType.HEAVY_RAIDER)
                + 2 * count(area, ShipType.BASESTAR)).sum();
    }

    int raiders() {
        return areas.keySet().stream().mapToInt(area -> count(area, ShipType.RAIDER)).sum();
    }

    /**
     * Whether the next jump icon or two bring the jump.
     */
    boolean jumpNear() {
        return jumpNear;
    }

    /**
     * Whether a raider is in or next to an area with a civilian ship: it destroys one when it activates.
     */
    boolean raidersReachCivilians() {
        return civiliansInReach() > 0;
    }

    /**
     * Whether a heavy raider is in a launch area: it boards Galactica when it next activates.
     */
    boolean heavyRaiderBoarding() {
        return LAUNCH_AREAS.stream().anyMatch(area -> count(area, ShipType.HEAVY_RAIDER) > 0);
    }

    // the civilian ships in an area with raiders or next to one
    private int civiliansInReach() {
        int reach = 0;
        for (val area : areas.keySet()) {
            if (count(area, ShipType.RAIDER) + raidersNextTo(area) > 0) {
                reach += count(area, ShipType.CIVILIAN);
            }
        }
        return reach;
    }

    private int raidersNextTo(Location area) {
        return nextTo(area).stream().mapToInt(next -> count(next, ShipType.RAIDER)).sum();
    }

    // the areas next to one around Galactica; the Cylon Fleet board's have none here
    static List<Location> nextTo(Location area) {
        return LocationsArea.GALACTICA_SPACE.locations().contains(area) ? area.adjacentLocations() : List.of();
    }

    /**
     * The chance that a civilian ship of the area, with that many more there, is lost to the raiders before the humans
     * act again.
     */
    double civilianDanger(Location area, int moreCivilians) {
        if (area == null) {
            return 0;
        }
        val civilians = (double) Math.max(1, count(area, ShipType.CIVILIAN) + moreCivilians);
        val loose = Math.max(0, count(area, ShipType.RAIDER) - HELD_OFF * fighters(area));
        val held = count(area, ShipType.RAIDER) - loose;
        val danger = ACTIVATES * Math.min(1, loose / civilians) + HELD_DANGER * Math.min(1, held / civilians)
                + ADJACENT_DANGER * Math.min(1, raidersNextTo(area) / civilians);
        val distant = areas.keySet().stream().anyMatch(at -> cylonShips(at) > 0) ? DISTANT_DANGER : CALM_DANGER;
        return Math.min(MOST_DANGER, Math.max(distant, danger));
    }

    /**
     * What sending the civilian ship back to the deck is worth: the loss its danger threatens.
     */
    double escort(ShipProjection civilian) {
        return civilian == null ? 0 : civilianLoss * civilianDanger(civilian.location(), 0);
    }

    /**
     * Whether no other civilian ship is in more danger: by its chance to be lost, then by how far the raiders reach it.
     */
    boolean mostEndangered(int shipId) {
        val order = Comparator.comparingDouble(this::escort)
                .thenComparingDouble((ShipProjection civilian) -> raiderReach(civilian.location()));
        return ship(shipId).filter(ship -> civilians().stream().noneMatch(other -> order.compare(other, ship) > 0))
                .isPresent();
    }

    /**
     * What moving the civilian ship to the area is worth: the danger it leaves less the one it meets.
     */
    double moveCivilian(ShipProjection civilian, Location to) {
        if (civilian == null || to == null || to == civilian.location()) {
            return 0;
        }
        return civilianLoss * (civilianDanger(civilian.location(), 0) - civilianDanger(to, 1));
    }

    /**
     * The best move of the civilian ship to an area next to it, 0 when staying is safest.
     */
    double bestCivilianMove(ShipProjection civilian) {
        if (civilian == null || civilian.location() == null) {
            return 0;
        }
        return Math.max(0, nextTo(civilian.location()).stream()
                .mapToDouble(to -> moveCivilian(civilian, to)).max().orElse(0));
    }

    /**
     * Whether an unmanned viper launched has work in space: a civilian ship under immediate threat (a raider in its area
     * or the next, or a basestar, which launches them, in its area), or many civilian ships to escort.
     */
    boolean vipersNeeded() {
        val civilians = civilians();
        return civilians.size() >= MANY_CIVILIANS || civilians.stream().map(ShipProjection::location).anyMatch(area ->
                count(area, ShipType.RAIDER) + raidersNextTo(area) + count(area, ShipType.BASESTAR) > 0);
    }

    /**
     * Whether the pilot may leave his fighter for a location aboard: from an assault raptor only with Galactica's space
     * clear, no Cylon ship in it and 2 civilian ships at most.
     */
    boolean mayLand(Character pilot) {
        return piloted(pilot).map(fighter -> fighter.type() != ShipType.ASSAULT_RAPTOR || clear()).orElse(true);
    }

    /**
     * Whether Galactica's space needs no fighter: no Cylon ship in it and 2 civilian ships at most.
     */
    boolean clear() {
        return areas.keySet().stream().allMatch(area -> cylonShips(area) == 0) && civilians().size() <= CLEAR_CIVILIANS;
    }

    /**
     * Whether a pilot other than the character flies a fighter in space.
     */
    boolean otherPilotInSpace(Character pilot) {
        return ships.stream().anyMatch(ship -> ship.pilot() != null && ship.pilot() != pilot
                && ship.location() != null && ship.location().isSpaceLocation());
    }

    /**
     * How close the area is to the civilian ships in space, for a pilot's launch: each civilian ship by the areas
     * between.
     */
    double nearCivilians(Location area) {
        return civilians().stream()
                .mapToDouble(civilian -> NEAR_CIVILIAN * Math.pow(FALLOFF, distance(area, civilian.location())))
                .sum();
    }

    /**
     * The civilian ships in space.
     */
    List<ShipProjection> civilians() {
        return ships.stream().filter(ship -> ship.type() == ShipType.CIVILIAN && ship.location() != null
                && ship.location().isSpaceLocation()).toList();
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

    /**
     * The fighters in space without a pilot, which "Command" activates.
     */
    List<ShipProjection> unmanned() {
        return ships.stream().filter(ship -> FIGHTERS.contains(ship.type()) && ship.pilot() == null
                && ship.location() != null && ship.location().isSpaceLocation()).toList();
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
     * What a nuke of that roll in the area is worth to the humans: a basestar damaged on 1 or 2, destroyed from 3 and 3
     * raiders with it on 7, the raiders alone without a basestar, and every ship there from 8, the humans' too.
     */
    double nuked(Location area, int roll) {
        val basestar = weights.basestar() + BASESTAR_THREAT;
        val basestars = count(area, ShipType.BASESTAR);
        if (roll >= NUKE_DESTROYS_ALL) {
            val pilots = ships.stream().filter(ship -> ship.location() == area && ship.pilot() != null).count();
            return pressure * (basestars * basestar + count(area, ShipType.RAIDER) * weights.raider()
                    + count(area, ShipType.HEAVY_RAIDER) * (weights.heavyRaider() + BOARDING))
                    - fighters(area) * weights.viper() - pilots * weights.sickbay()
                    - count(area, ShipType.CIVILIAN) * civilianLoss;
        }
        val raiders = roll == NUKE_DESTROYS_RAIDERS ? danger(area) - danger(area, 0, -RAIDERS_NUKED) : 0;
        return pressure * ((basestars == 0 ? 0 : roll > NUKE_DAMAGES ? basestar : NUKE_DAMAGE * basestar) + raiders);
    }

    /**
     * Whether a raider is in or next to an area with a civilian ship and no fighter.
     */
    boolean civiliansUnguarded() {
        return civilians().stream().map(ShipProjection::location)
                .anyMatch(area -> fighters(area) == 0 && count(area, ShipType.RAIDER) + raidersNextTo(area) > 0);
    }

    /**
     * What the Cylon ships of the area threaten to do when they next activate.
     */
    double danger(Location area) {
        return danger(area, 0, 0);
    }

    /**
     * The same with one raider less there.
     */
    double dangerWithout(Location area) {
        return danger(area, 0, -1);
    }

    // with that many more fighters and raiders there
    double danger(Location area, int moreFighters, int moreRaiders) {
        val raiders = Math.max(0, count(area, ShipType.RAIDER) + moreRaiders);
        val held = Math.min(raiders, HELD_OFF * Math.max(0, fighters(area) + moreFighters));
        val civilians = count(area, ShipType.CIVILIAN);
        val loose = Math.min(civilians, raiders - held);
        return raiders * weights.raider() + held * FIGHTER_THREAT + loose * civilianThreat
                + count(area, ShipType.HEAVY_RAIDER) * BOARDING + count(area, ShipType.BASESTAR) * BASESTAR_THREAT;
    }

    /**
     * What the area loses when one of its fighters leaves: the civilian ships it shields from the raiders there, less
     * the attacks it draws, and its later attack on the best target there or escort of a civilian ship there.
     */
    double departure(Location area) {
        return area == null ? 0 : danger(area, -1, 0) - danger(area) + LATER * bestTarget(area);
    }

    private double bestTarget(Location area) {
        double best = 0;
        for (val ship : ships) {
            if (ship.location() == area) {
                best = Math.max(best, switch (ship.type()) {
                    case RAIDER -> VIPER_HITS_RAIDER * kill(ship);
                    case HEAVY_RAIDER -> VIPER_HITS_HEAVY_RAIDER * kill(ship);
                    case CIVILIAN -> escort(ship);
                    default -> 0;
                });
            }
        }
        return best;
    }

    /**
     * How far the raiders reach a civilian ship placed in the area, in raiders that would destroy it when they next
     * activate: those of the main board by the areas between (FALLOFF), then the Cylon Fleet board's from the area the
     * auto attack brings them to, as it nears.
     */
    double raiderReach(Location area) {
        double reach = 0;
        for (val at : areas.keySet()) {
            val loose = looseRaiders(at);
            val held = count(at, ShipType.RAIDER) - loose;
            reach += (loose + HELD_REACH * held) * Math.pow(FALLOFF, distance(at, area));
        }
        for (val entry : coming.entrySet()) {
            reach += comingSoon * entry.getValue() * Math.pow(FALLOFF, distance(entry.getKey(), area));
        }
        return reach;
    }

    // the areas from one to another around Galactica
    static int distance(Location from, Location to) {
        if (from == to) {
            return 0;
        }
        val distances = LocationsArea.DISTANCE_LOOKUP_TABLE.get(from);
        val distance = distances == null ? null : distances.get(to);
        return distance == null ? Integer.MAX_VALUE : distance;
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
