package xyz.zlatanov.frakkintoasters.state.board;

import xyz.zlatanov.frakkintoasters.state.Mutates;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.RebelBasestarBoardView;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.REBEL_BASESTAR;

// The Rebel Basestar (rule 9.10): its locations can't be damaged, so it is no battlestar board.
public class RebelBasestarBoard implements Board, RebelBasestarBoardView {

    private final EnumSet<Location>            locations  = EnumSet.copyOf(REBEL_BASESTAR.locations());
    private final EnumMap<Character, Location> characters = new EnumMap<>(Character.class);
    private       Allegiance                   allegiance = null;

    @Override
    public Set<Location> locations() {
        return EnumSet.copyOf(locations);
    }

    @Override
    public Map<Character, Location> characters() {
        return new EnumMap<>(characters);
    }

    @Override
    public Allegiance allegiance() {
        return allegiance;
    }

    // In play with the marker on that side, or the marker set again by another "Cylon Civil War".
    @Mutates
    public void place(Allegiance allegiance) {
        this.allegiance = allegiance;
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
}
