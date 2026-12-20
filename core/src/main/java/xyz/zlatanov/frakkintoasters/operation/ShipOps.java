package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.CivilianShipForgotten;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedOnTop;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.BasestarDamageAttached;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.BasestarDamageCleared;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.PilotChanged;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.ShipMoved;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.*;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.BASESTAR_DAMAGE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CIVILIAN_SHIPS;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.*;

public class ShipOps extends GameOps {

    private final int shipId;

    ShipOps(Game game, FactRecorder recorder, int shipId) {
        super(game, recorder);
        this.shipId = shipId;
    }

    public void moveTo(Location location) {
        assert LocationsArea.GALACTICA_SPACE.locations().contains(location);
        galacticaBoard().shipInSpace(shipId, Ship.class); // fails when the ship is not in space
        record(new ShipMoved(shipId, GALACTICA_SPACE, GALACTICA_SPACE, location));
    }

    public void damage() {
        if (!damageInReserves()) {
            damageInSpace();
        }
    }

    public void destroy() {
        galacticaBoard()
                .reserves().stream()
                .filter(s -> s.id() == shipId)
                .findFirst()
                .ifPresentOrElse(s -> record(new ShipMoved(shipId, RESERVES, REMOVED, null)),
                        this::destroyInSpace);
    }

    /**
     * Destroys a civilian ship that is still in the civilian ship deck, as when one is drawn to be destroyed (rule 13.6).
     */
    public void destroyFromDeck() {
        val civilianShip = game.decks().civilianShips().cards().stream()
                .filter(ship -> ship.id() == shipId)
                .findFirst()
                .orElseThrow(FrakCallTheAdmiralException::new);
        destroyCivilianShip(civilianShip, CIVILIAN_DECK);
    }

    /**
     * Destroys a civilian ship of the New Caprica board's stacks (rule 8.6.1.2). "Escort" doesn't apply, as the ship isn't
     * in space.
     */
    public void destroyFromStack() {
        val board = game.boards().newCaprica();
        val locked = board.lockedShips().stream().filter(ship -> ship.id() == shipId).findFirst();
        val ship = locked.or(() -> board.preparedShips().stream().filter(prepared -> prepared.id() == shipId).findFirst())
                .orElseThrow(FrakCallTheAdmiralException::new);
        destroyCivilianShip(ship, locked.isPresent() ? LOCKED_CIVILIAN_SHIPS : PREPARED_CIVILIAN_SHIPS);
    }

    public void repair() {
        if (galacticaBoard().damagedShips().stream().anyMatch(ship -> ship.id() == shipId)) {
            record(new ShipMoved(shipId, DAMAGED, RESERVES, null));
            return;
        }
        val removed = game.removedComponents().items().stream()
                .anyMatch(item -> item instanceof Ship ship && ship.id() == shipId);
        if (!removed) {
            throw new FrakCallTheAdmiralException();
        }
        record(new ShipMoved(shipId, REMOVED, RESERVES, null));
    }

    public void launchRaiders(int count) {
        val location = galacticaBoard().locate(basestar());
        for (int i = 0; i < count; i++) {
            takeFromSupply(Raider.class, location);
        }
    }

    public void launchHeavyRaider() {
        val location = galacticaBoard().locate(basestar());
        takeFromSupply(HeavyRaider.class, location);
    }

    public void boardGalactica() {
        val heavyRaider = galacticaBoard().shipInSpace(shipId, HeavyRaider.class);
        game.cylonShips()
                .nextCenturion()
                .ifPresent(centurion -> {
                    record(new ShipMoved(heavyRaider.id(), GALACTICA_SPACE, CYLON_SUPPLY, null));
                    record(new ShipMoved(centurion.id(), CENTURION_SUPPLY, BOARDING_PARTY, null));
                });
    }

    private Basestar basestar() {
        return galacticaBoard().shipInSpace(shipId, Basestar.class);
    }

    private boolean damageInReserves() {
        val humanFighter = galacticaBoard().reserves().stream()
                .filter(s -> s.id() == shipId && s instanceof HumanFighter)
                .findFirst();
        if (humanFighter.isEmpty()) {
            return false;
        }
        // A damaged assault raptor is destroyed, in the "Reserves" too (rule 11.3.2.3).
        record(new ShipMoved(shipId, RESERVES, humanFighter.get() instanceof Viper ? DAMAGED : REMOVED, null));
        return true;
    }

    private void damageInSpace() {
        val ship = galacticaBoard().shipInSpace(shipId, Ship.class);
        if (ship instanceof Basestar) {
            BasestarDamage card = draw(BASESTAR_DAMAGE);
            record(new BasestarDamageAttached(shipId, card));
        } else {
            damageHumanFighter(galacticaBoard().shipInSpace(shipId, HumanFighter.class));
        }
    }

    private void damageHumanFighter(HumanFighter humanFighter) {
        handlePilot(humanFighter);
        record(new ShipMoved(shipId, GALACTICA_SPACE, humanFighter instanceof Viper ? DAMAGED : REMOVED, null));
    }

    private void destroyInSpace() {
        val ship = galacticaBoard().shipInSpace(shipId, Ship.class);
        if (ship instanceof CylonShip) {
            destroyCylonShip(ship);
        } else if (ship instanceof HumanFighter humanFighter) {
            handlePilot(humanFighter);
            record(new ShipMoved(shipId, GALACTICA_SPACE, REMOVED, null));
        } else if (ship instanceof CivilianShip civilianShip) {
            destroyCivilianShip(civilianShip);
        } else {
            record(new ShipMoved(shipId, GALACTICA_SPACE, REMOVED, null));
        }
    }

    private void handlePilot(HumanFighter humanFighter) {
        val pilot = humanFighter.pilot();
        if (pilot != null) {
            record(new PilotChanged(shipId, null));
            player(pilot).moveTo(SICKBAY);
        }
    }

    private void destroyCylonShip(Ship ship) {
        if (ship instanceof Basestar basestar && !basestar.damage().isEmpty()) {
            val damage = new ArrayList<>(basestar.damage());
            record(new BasestarDamageCleared(shipId));
            record(new CardsAddedOnTop(BASESTAR_DAMAGE, damage));
            shuffle(BASESTAR_DAMAGE);
        }
        record(new ShipMoved(shipId, GALACTICA_SPACE, CYLON_SUPPLY, null));
    }

    private void destroyCivilianShip(CivilianShip civilianShip) {
        destroyCivilianShip(civilianShip, GALACTICA_SPACE);
    }

    // The ship goes first, then what it carried: the log tells the losses after the ship they come from.
    private void destroyCivilianShip(CivilianShip civilianShip, ShipZone from) {
        record(new ShipMoved(shipId, from, REMOVED, null));
        decrease(FUEL, civilianShip.fuelCost());
        decrease(MORALE, civilianShip.moraleCost());
        decrease(POPULATION, civilianShip.populationCost());
    }

    private void decrease(xyz.zlatanov.frakkintoasters.state.board.Resource resource, int amount) {
        loseResource(resource, amount);
    }

    public void land(Location destination) {
        val pilot = galacticaBoard().shipInSpace(shipId, HumanFighter.class).pilot();
        returnToReserves();
        player(pilot).moveTo(destination);
    }

    public void returnToReserves() {
        val ship = galacticaBoard().shipInSpace(shipId, HumanFighter.class);
        if (ship.pilot() != null) {
            record(new PilotChanged(shipId, null));
        }
        record(new ShipMoved(shipId, GALACTICA_SPACE, RESERVES, null));
    }

    public void escort() {
        galacticaBoard().shipInSpace(shipId, CivilianShip.class); // fails when it is not a civilian ship in space
        record(new ShipMoved(shipId, GALACTICA_SPACE, CIVILIAN_DECK, null));
        game.players().stream()
                .filter(player -> player.revealedCivilianShipIds().contains(shipId))
                .forEach(player -> record(new CivilianShipForgotten(player.number(), shipId)));
        shuffle(CIVILIAN_SHIPS);
    }
}
