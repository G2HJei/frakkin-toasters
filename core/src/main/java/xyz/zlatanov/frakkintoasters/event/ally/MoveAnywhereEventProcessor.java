package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

public class MoveAnywhereEventProcessor extends EventProcessor<MoveAnywhereEvent> {

    private static final Set<LocationsArea> SHIPS = Set.of(LocationsArea.GALACTICA, LocationsArea.COLONIAL_ONE,
            LocationsArea.PEGASUS);

    // Any location a move could take him to, but the one he is in: no hazardous one, as for any move (rule 9.2).
    public static List<Location> destinations(GameView game, PlayerView player) {
        val current = game.locate(player.character()).orElse(null);
        return Arrays.stream(Location.values())
                .filter(location -> location != current && SHIPS.contains(location.area())
                        && !location.isHazardousLocation() && !game.isDestroyed(location)
                        && CharacterMoves.mayEnter(game, player, location)
                        && !CharacterMoves.cloudedBlocks(game, player, location))
                .toList();
    }

    @Override
    protected boolean isValid() {
        return player.character() != null && destinations(game, player).contains(event.destination());
    }

    @Override
    public Followup process() {
        ops.player(player.number()).sendTo(event.destination()); // a pilot lands his ship there
        return Followup.NONE;
    }
}
