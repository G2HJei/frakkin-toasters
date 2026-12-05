package xyz.zlatanov.frakkintoasters.state.board;

import xyz.zlatanov.frakkintoasters.state.Mutates;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.BoardView;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.DEMETRIUS;

// Demetrius (rule 9.9), in play in every Earth game: its locations can't be damaged, so it is no battlestar board. The
// card on its "Active Mission" space is GameView.missions().
public class DemetriusBoard implements Board, BoardView {

    private final EnumSet<Location>            locations  = EnumSet.copyOf(DEMETRIUS.locations());
    private final EnumMap<Character, Location> characters = new EnumMap<>(Character.class);

    @Override
    public Set<Location> locations() {
        return EnumSet.copyOf(locations);
    }

    @Override
    public Map<Character, Location> characters() {
        return new EnumMap<>(characters);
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
