package xyz.zlatanov.frakkintoasters.event.sandbox;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Map;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.state.ship.ShipZone.*;

public class RelocateCivilianShipEventProcessor extends EventProcessor<RelocateCivilianShipEvent> {

    @Override
    protected boolean isValid() {
        val from = zoneOf(game, event.shipId());
        if (from.isEmpty() || event.to() == null) {
            return false;
        }
        return switch (event.to()) {
            case CIVILIAN_DECK -> from.get() != CIVILIAN_DECK && event.location() == null;
            case GALACTICA_SPACE -> LocationsArea.GALACTICA_SPACE.locations().contains(event.location())
                    && event.location() != spaceAreaOf(event.shipId());
            // the stacks lie on the New Caprica board, in play from its phase on
            case LOCKED_CIVILIAN_SHIPS, PREPARED_CIVILIAN_SHIPS -> game.boards().newCaprica().inPlay()
                    && from.get() != event.to() && event.location() == null;
            default -> false;
        };
    }

    @Override
    public Followup process() {
        ops.sandbox().relocateCivilianShip(event.shipId(), zoneOf(game, event.shipId()).orElseThrow(), event.to(),
                event.location());
        return Followup.NONE;
    }

    // null for a ship that isn't in space
    private Location spaceAreaOf(int shipId) {
        return game.boards().galactica().shipsInSpace().entrySet().stream()
                .filter(e -> e.getKey().id() == shipId)
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private static Optional<ShipZone> zoneOf(GameView game, int shipId) {
        if (game.decks().<CivilianShip>deck(DeckId.CIVILIAN_SHIPS).cards().stream().anyMatch(ship -> ship.id() == shipId)) {
            return Optional.of(CIVILIAN_DECK);
        }
        if (game.boards().galactica().shipsInSpace().keySet().stream()
                .anyMatch(ship -> ship instanceof CivilianShip && ship.id() == shipId)) {
            return Optional.of(GALACTICA_SPACE);
        }
        val board = game.boards().newCaprica();
        if (board.lockedShips().stream().anyMatch(ship -> ship.id() == shipId)) {
            return Optional.of(LOCKED_CIVILIAN_SHIPS);
        }
        if (board.preparedShips().stream().anyMatch(ship -> ship.id() == shipId)) {
            return Optional.of(PREPARED_CIVILIAN_SHIPS);
        }
        return Optional.empty();
    }
}
