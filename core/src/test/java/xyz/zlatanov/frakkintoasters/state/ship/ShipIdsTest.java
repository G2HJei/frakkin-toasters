package xyz.zlatanov.frakkintoasters.state.ship;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.state.Game;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Replay relies on ship ids being the same in every game, independent of shuffles.
 */
class ShipIdsTest {

    @Test
    void shipIdsDoNotDependOnRandomness() {
        assertEquals(ids(Game.builder().build()), ids(Game.builder().build()));
    }

    @Test
    void reserveViperIsPickedDeterministically() {
        var first = Game.builder().build().boards().galactica().removeFromReserves(Viper.class).orElseThrow().id();
        var second = Game.builder().build().boards().galactica().removeFromReserves(Viper.class).orElseThrow().id();
        assertEquals(first, second);
    }

    // The models of rule A2.4, with the 2 vipers of the board's setup still in the "Reserves".
    @Test
    void thereAreAsManyShipsAsModels() {
        var game = Game.builder().build();
        var galactica = game.boards().galactica();

        assertEquals(Map.of(Viper.class, 6L, Raptor.class, 4L, AssaultRaptor.class, 1L), galactica.reserves().stream()
                .collect(groupingBy(Ship::getClass, counting())));
        assertEquals(3, galactica.supply().size()); // the other assault raptors
        assertEquals(4, galactica.damagedShips().stream().filter(ViperMarkVII.class::isInstance).count());
        assertEquals(20, game.cylonShips().raiders().size());
        assertEquals(4, game.cylonShips().heavyRaiders().size());
        assertEquals(2, game.cylonShips().basestars().size());
        assertEquals(4, game.cylonShips().centurions().size());
    }

    private List<Integer> ids(Game game) {
        var ids = new ArrayList<Integer>();
        game.boards().galactica().reserves().stream().map(Ship::id).sorted().forEach(ids::add);
        game.cylonShips().basestars().forEach(s -> ids.add(s.id()));
        game.cylonShips().raiders().forEach(s -> ids.add(s.id()));
        game.cylonShips().heavyRaiders().forEach(s -> ids.add(s.id()));
        game.cylonShips().centurions().forEach(s -> ids.add(s.id()));
        game.decks().civilianShips().cards().stream().map(Ship::id).sorted().forEach(ids::add);
        return ids;
    }
}
