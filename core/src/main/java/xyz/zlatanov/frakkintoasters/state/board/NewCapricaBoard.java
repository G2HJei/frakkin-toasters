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

// The New Caprica board (rules 9.8, 14.2), in play from the phase on: its locations can't be damaged, so it is no
// battlestar board. Its two boxes hold the civilian ships in stacks.
public class NewCapricaBoard implements Board, NewCapricaBoardView {

    private final EnumSet<Location>            locations     = EnumSet.copyOf(NEW_CAPRICA.locations());
    private final EnumMap<Character, Location> characters    = new EnumMap<>(Character.class);
    private final List<CivilianShip>           lockedShips   = new ArrayList<>();
    private final List<CivilianShip>           preparedShips = new ArrayList<>();
    private       NewCapricaStep               step          = null;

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

    @Mutates
    public void begin() {
        assert step == null;
        step = NewCapricaStep.OCCUPIED;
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
