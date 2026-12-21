package xyz.zlatanov.frakkintoasters.state.board;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.Mutates;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.NEW_CAPRICA;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.LOCKED_CIVILIAN_SHIPS;

// The New Caprica board (rules 9.8, 14.2), in play from the phase on: its locations can't be damaged, so it is no
// battlestar board. Its two boxes hold the civilian ships in stacks, and the occupation forces stand along its bottom.
public class NewCapricaBoard implements Board, NewCapricaBoardView {

    private final EnumSet<Location>            locations        = EnumSet.copyOf(NEW_CAPRICA.locations());
    private final EnumMap<Character, Location> characters       = new EnumMap<>(Character.class);
    private final List<CivilianShip>           lockedShips      = new ArrayList<>();
    private final List<CivilianShip>           preparedShips    = new ArrayList<>();
    private final EnumMap<Location, Integer>   occupationForces = new EnumMap<>(Location.class);
    private       NewCapricaStep               step             = null;

    @Override
    public Set<Location> locations() {
        return EnumSet.copyOf(locations);
    }

    @Override
    public Map<Character, Location> characters() {
        return new EnumMap<>(characters);
    }

    @Override
    public NewCapricaStep step() {
        return step;
    }

    @Override
    public List<CivilianShip> lockedShips() {
        return List.copyOf(lockedShips);
    }

    @Override
    public List<CivilianShip> preparedShips() {
        return List.copyOf(preparedShips);
    }

    @Override
    public int occupationForces(Location location) {
        return occupationForces.getOrDefault(location, 0);
    }

    @Mutates
    public void begin() {
        assert step == null;
        step = NewCapricaStep.OCCUPIED;
    }

    @Mutates
    public void returnToOrbit() {
        assert step == NewCapricaStep.OCCUPIED;
        step = NewCapricaStep.GALACTICA_IN_ORBIT;
    }

    @Mutates
    public void leave() {
        assert step == NewCapricaStep.GALACTICA_IN_ORBIT;
        step = NewCapricaStep.LEFT;
    }

    @Mutates
    public void lock(List<CivilianShip> ships) {
        lockedShips.clear();
        lockedShips.addAll(ships);
    }

    @Mutates
    public void addOnTop(ShipZone stack, CivilianShip ship) {
        stack(stack).addFirst(ship);
    }

    // Rule 14.3.1: a prepared ship goes under the ones prepared before it.
    @Mutates
    public void prepare(int shipId) {
        preparedShips.addLast(remove(LOCKED_CIVILIAN_SHIPS, shipId));
    }

    @Mutates
    public void putTopLockedShipAtBottom() {
        lockedShips.addLast(lockedShips.removeFirst());
    }

    @Mutates
    public void placeOccupationForce(Location location) {
        if (!OCCUPATION_TRACK.contains(location) || occupationForcesInSupply() == 0) {
            throw new FrakCallTheAdmiralException("No occupation force goes to " + location);
        }
        occupationForces.merge(location, 1, Integer::sum);
    }

    @Mutates
    public void removeOccupationForce(Location location) {
        if (occupationForces(location) == 0) {
            throw new FrakCallTheAdmiralException("No occupation force on " + location);
        }
        occupationForces.merge(location, -1, Integer::sum);
    }

    @Mutates
    public CivilianShip remove(ShipZone stack, int shipId) {
        val ships = stack(stack);
        val ship = ships.stream().filter(s -> s.id() == shipId).findFirst().orElseThrow(FrakCallTheAdmiralException::new);
        ships.remove(ship);
        return ship;
    }

    @Mutates
    @Override
    public void place(Location to, Character character) {
        assert locations.contains(to);
        characters.put(character, to);
    }

    @Mutates
    @Override
    public void remove(Character character) {
        characters.remove(character);
    }

    private List<CivilianShip> stack(ShipZone stack) {
        return switch (stack) {
            case LOCKED_CIVILIAN_SHIPS -> lockedShips;
            case PREPARED_CIVILIAN_SHIPS -> preparedShips;
            default -> throw new FrakCallTheAdmiralException();
        };
    }
}
