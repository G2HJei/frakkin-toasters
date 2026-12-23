package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.CrisisDeckReplaced;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.GalacticaLeft;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.GalacticaReturned;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.LockedShipPutBack;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.LockedShipSeen;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.OccupationForceDestroyed;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.OccupationForceLeft;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.OccupationForceMoved;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.OccupationForcePlaced;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.PhaseStarted;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.ShipPrepared;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact.ShipsLocked;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.CivilianShipForgotten;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.ShipMoved;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView;

import java.util.ArrayList;
import java.util.HashSet;

import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.GALACTICA_SPACE;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.PREPARED_CIVILIAN_SHIPS;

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

    public void returnGalactica() {
        record(new GalacticaReturned());
    }

    public void leave() {
        record(new GalacticaLeft());
    }

    /**
     * Rule 14.2 step 6: the Crisis deck's cards go back to the box, and the set-aside New Caprica deck becomes the Crisis
     * deck in its order. A Crisis Card kept in play stays in play, and one of the turn leaves the game when the turn ends
     * ({@code GameOps.discardCrisisCards}).
     */
    public void replaceCrisisDeck() {
        Deck<CrisisCard> crisis = game.decks().deck(DeckId.CRISIS);
        val removed = new ArrayList<CrisisCard>(crisis.cards());
        removed.addAll(crisis.discardedCards());
        record(new CrisisDeckReplaced(removed, game.decks().<CrisisCard>deck(DeckId.NEW_CAPRICA_CRISIS).cards()));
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

    /**
     * The top Locked ship goes to the bottom of the Prepared stack (rule 14.3.1).
     */
    public void prepareShip() {
        record(new ShipPrepared(board().lockedShips().getFirst().id()));
    }

    /**
     * The top Prepared ship goes to a space area of Galactica (rule 14.5.2), face down as any civilian ship.
     */
    public void evacuateShip(Location area) {
        record(new ShipMoved(board().preparedShips().getFirst().id(), PREPARED_CIVILIAN_SHIPS, GALACTICA_SPACE, area));
    }

    /**
     * @return the ship on top of the Locked stack, which the player knows from now on
     */
    public CivilianShip lookAtTopLockedShip(int playerNumber) {
        val ship = board().lockedShips().getFirst();
        record(new LockedShipSeen(playerNumber, ship));
        return ship;
    }

    public void putBackTopLockedShip(int playerNumber, boolean onTop) {
        record(new LockedShipPutBack(playerNumber, onTop));
    }

    /**
     * Nothing is placed once all the tokens are on the board (rule 8.6.1.2).
     */
    public void placeOccupationForce(Location location) {
        if (board().occupationForcesInSupply() > 0) {
            record(new OccupationForcePlaced(location));
        }
    }

    public void destroyOccupationForce(Location location) {
        record(new OccupationForceDestroyed(location));
    }

    /**
     * Every token one space along the track, the last space first, so none moves twice (rule 8.6.1.2).
     *
     * @return how many left the board from the last space, each of which destroys a ship
     */
    public int advanceOccupationForces() {
        val leaving = board().occupationForces(NewCapricaBoardView.OCCUPATION_TRACK.getLast());
        for (val location : NewCapricaBoardView.OCCUPATION_TRACK.reversed()) {
            val tokens = board().occupationForces(location);
            for (int i = 0; i < tokens; i++) {
                advanceOccupationForce(location);
            }
        }
        return leaving;
    }

    /**
     * @return whether the token left the board, which destroys a ship
     */
    public boolean advanceOccupationForce(Location location) {
        val track = NewCapricaBoardView.OCCUPATION_TRACK;
        if (location == track.getLast()) {
            record(new OccupationForceLeft(location));
            return true;
        }
        record(new OccupationForceMoved(location, track.get(track.indexOf(location) + 1)));
        return false;
    }

    private NewCapricaBoardView board() {
        return game.boards().newCaprica();
    }
}
