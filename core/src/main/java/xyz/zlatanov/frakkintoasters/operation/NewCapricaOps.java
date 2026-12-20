package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.PhaseStarted;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.ShipsLocked;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.CivilianShipForgotten;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

import java.util.ArrayList;
import java.util.HashSet;

/**
 * The New Caprica phase (rule 14).
 */
public class NewCapricaOps extends AbstractOps {

    NewCapricaOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    public void start() {
        record(new PhaseStarted());
    }

    /**
     * Rule 14.2 step 5: the ships of the pile and of space, in a random order, each id dealt to a cargo anew. Who looked
     * at a ship in space forgets it, as when it goes back into the pile.
     */
    public void lockCivilianShips() {
        val ships = new ArrayList<CivilianShip>(game.decks().civilianShips().cards());
        game.boards().galactica().shipsInSpace().keySet().stream()
                .filter(CivilianShip.class::isInstance)
                .map(CivilianShip.class::cast)
                .forEach(ships::add);
        val ids = new HashSet<Integer>();
        ships.forEach(ship -> ids.add(ship.id()));
        game.players().forEach(player -> player.revealedCivilianShipIds().stream()
                .filter(ids::contains)
                .toList() // each fact takes one out of the set
                .forEach(id -> record(new CivilianShipForgotten(player.number(), id))));
        // the id of a ship that leaves a stack says nothing of its cargo, as after a shuffle of the pile
        record(new ShipsLocked(dealCivilianShipIds(game.randomness().shuffled(ships))));
    }
}
