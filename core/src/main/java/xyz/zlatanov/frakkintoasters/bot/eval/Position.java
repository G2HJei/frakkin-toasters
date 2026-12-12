package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.LocationProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The humans' position as a seat's projection shows it, a level for each {@link Measure}, so an {@link Effect} adds to
 * it. The Treachery in the Destiny deck isn't shown: its level stays 0, and only an effect's change of it counts.
 */
public final class Position {

    private static final Set<ShipType> VIPERS  = Set.of(ShipType.VIPER, ShipType.VIPER_MARK_VII);
    private static final Set<ShipType> RAPTORS = Set.of(ShipType.RAPTOR, ShipType.ASSAULT_RAPTOR);

    private final double[]      levels;
    private final ObjectiveCard objective;
    private final int           nukes;
    // what the Cylon ships in space threaten
    private final int           civiliansInSpace;

    private Position(double[] levels, ObjectiveCard objective, int nukes, int civiliansInSpace) {
        this.levels = levels;
        this.objective = objective;
        this.nukes = nukes;
        this.civiliansInSpace = civiliansInSpace;
    }

    public static Position of(GameProjection game) {
        val levels = new double[Measure.values().length];
        val galactica = game.galactica();
        levels[Measure.FUEL.ordinal()] = galactica.fuel();
        levels[Measure.FOOD.ordinal()] = galactica.food();
        levels[Measure.MORALE.ordinal()] = galactica.morale();
        levels[Measure.POPULATION.ordinal()] = galactica.population();
        levels[Measure.GALACTICA_DAMAGE.ordinal()] = damaged(galactica.locations());
        levels[Measure.PEGASUS_DAMAGE.ordinal()] = game.pegasus() == null ? 0 : damaged(game.pegasus().locations());
        val space = galactica.ships();
        val flying = Stream.concat(space.stream(), galactica.reserves().stream()).toList();
        levels[Measure.VIPERS.ordinal()] = count(flying, VIPERS);
        levels[Measure.RAPTORS.ordinal()] = count(flying, RAPTORS);
        val civilians = count(space, Set.of(ShipType.CIVILIAN));
        levels[Measure.CIVILIAN_SHIPS.ordinal()] = civilians + game.decks().stream()
                .filter(deck -> deck.deck() == DeckId.CIVILIAN_SHIPS)
                .mapToInt(GameProjection.DeckProjection::size)
                .sum();
        levels[Measure.RAIDERS.ordinal()] = count(space, Set.of(ShipType.RAIDER));
        levels[Measure.HEAVY_RAIDERS.ordinal()] = count(space, Set.of(ShipType.HEAVY_RAIDER));
        levels[Measure.BASESTARS.ordinal()] = count(space, Set.of(ShipType.BASESTAR));
        levels[Measure.CENTURIONS.ordinal()] = galactica.boardingParty().stream()
                .mapToInt(centurion -> centurion.position().ordinal() + 1)
                .sum();
        levels[Measure.JUMP.ordinal()] = galactica.jumpPreparation().ordinal();
        levels[Measure.DISTANCE.ordinal()] = game.distanceTraveled();
        val humans = game.players().stream().filter(player -> !player.revealedCylon()).toList();
        levels[Measure.SKILL_CARDS.ordinal()] = humans.stream().mapToInt(player -> player.skillCards().count()).sum();
        levels[Measure.BRIG.ordinal()] = located(humans, Location.BRIG);
        levels[Measure.SICKBAY.ordinal()] = located(humans, Location.SICKBAY);
        levels[Measure.EXECUTED.ordinal()] = game.removedCharacters().size();
        levels[Measure.MUTINY_CARDS.ordinal()] = humans.stream().mapToInt(player -> player.mutinyCards().count()).sum();
        return new Position(levels, game.objective(), game.nukes(), civilians);
    }

    /**
     * A position of the levels given and nothing else, for a test or an estimate.
     */
    public static Position of(ObjectiveCard objective, Effect levels) {
        val values = new double[Measure.values().length];
        for (val measure : Measure.values()) {
            values[measure.ordinal()] = levels.get(measure);
        }
        return new Position(values, objective, 0, 0);
    }

    public double level(Measure measure) {
        return levels[measure.ordinal()];
    }

    public Position plus(Effect effect) {
        val values = levels.clone();
        for (val measure : Measure.values()) {
            values[measure.ordinal()] += effect.get(measure);
        }
        return new Position(values, objective, nukes, civiliansInSpace);
    }

    public ObjectiveCard objective() {
        return objective;
    }

    public int nukes() {
        return nukes;
    }

    public int civiliansInSpace() {
        return civiliansInSpace;
    }

    private static int damaged(List<LocationProjection> locations) {
        return (int) locations.stream().filter(LocationProjection::damaged).count();
    }

    private static int count(List<ShipProjection> ships, Set<ShipType> types) {
        return (int) ships.stream().filter(ship -> types.contains(ship.type())).count();
    }

    private static int located(List<PlayerProjection> players, Location location) {
        return (int) players.stream().filter(player -> player.location() == location).count();
    }
}
