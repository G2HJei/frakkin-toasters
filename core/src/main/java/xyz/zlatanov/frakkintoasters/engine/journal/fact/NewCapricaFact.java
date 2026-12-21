package xyz.zlatanov.frakkintoasters.engine.journal.fact;

import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

import java.util.List;

/**
 * The New Caprica phase (rule 14). The characters' moves and the jump track's reset are the facts there are; a ship
 * between the pile, space and the board's two stacks is {@code ShipFact.ShipMoved}.
 */
public sealed interface NewCapricaFact extends Fact {

    // The board in play and Galactica away (rule 14.2 steps 1 and 3): Colonial One's overlay shows its destroyed side.
    record PhaseStarted() implements NewCapricaFact {
    }

    // The Crisis deck's draw and discard piles leave the game, and the set-aside New Caprica deck becomes its draw pile
    // in its order (rule 14.2 step 6): removed names the cards that left, the draw pile first, drawPile the new one,
    // top first.
    record CrisisDeckReplaced(List<CrisisCard> removed, List<CrisisCard> drawPile) implements NewCapricaFact {
        public CrisisDeckReplaced {
            removed = List.copyOf(removed);
            drawPile = List.copyOf(drawPile);
        }
    }

    // Every civilian ship not destroyed, from the pile and from space, becomes the "Locked Civilian Ships" stack, top
    // first (rule 14.2 step 5). The order is random and the ids are dealt to the cargo anew, as a shuffle of the pile
    // deals them, so nobody knows which ship lies where.
    record ShipsLocked(List<CivilianShip> ships) implements NewCapricaFact {
    }

    // The ship from the top of the Locked stack to the bottom of the Prepared one (rule 14.3.1).
    record ShipPrepared(int shipId) implements NewCapricaFact {
    }

    // The "Shipyard"'s Cylon Action: he looks at the top Locked ship, and knows its cargo from then on.
    record LockedShipSeen(int playerNumber, CivilianShip ship) implements NewCapricaFact {
    }

    // The ship he looked at stays on top of the Locked stack or goes to its bottom.
    record LockedShipPutBack(int playerNumber, boolean onTop) implements NewCapricaFact {
    }

    record OccupationForcePlaced(Location location) implements NewCapricaFact {
    }

    record OccupationForceMoved(Location from, Location to) implements NewCapricaFact {
    }

    // Activated on the last space of its track: back to the supply (rule 8.6.1.2). The ship it destroys is
    // ShipFact.ShipMoved, with the losses after it.
    record OccupationForceLeft(Location from) implements NewCapricaFact {
    }

    // Back to the supply by an attack or a card (rule 8.4.2).
    record OccupationForceDestroyed(Location location) implements NewCapricaFact {
    }

    // Galactica is back in orbit at "Auto Jump" (rule 14.5). The ships it brings are ShipFact's.
    record GalacticaReturned() implements NewCapricaFact {
    }

    // The Admiral ordered Galactica to leave (rule 14.6). The ships lost and the executions are the facts there are.
    record GalacticaLeft() implements NewCapricaFact {
    }
}
