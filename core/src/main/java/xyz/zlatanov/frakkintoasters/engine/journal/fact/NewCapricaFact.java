package xyz.zlatanov.frakkintoasters.engine.journal.fact;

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

    // Every civilian ship not destroyed, from the pile and from space, becomes the "Locked Civilian Ships" stack, top
    // first (rule 14.2 step 5). The order is random and the ids are dealt to the cargo anew, as a shuffle of the pile
    // deals them, so nobody knows which ship lies where.
    record ShipsLocked(List<CivilianShip> ships) implements NewCapricaFact {
    }
}
