package xyz.zlatanov.frakkintoasters.engine.journal.fact;

import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval;
import xyz.zlatanov.frakkintoasters.state.ally.AllySkip;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

/**
 * The Ionian Nebula's allies. A drawn card leaves the Ally deck through {@code DeckFact.CardsDrawn}; these say where it
 * goes. Ally Cards lie face up, so everyone sees these facts.
 */
public sealed interface AllyFact extends Fact {

    // Its token on its location, without a trauma token yet. drawnBy is null at setup and in a sandbox.
    record AllyPlaced(AllyCard card, Location location, Integer drawnBy) implements AllyFact {
    }

    // Out of the game instead (rule 8.3.6.1; at setup "back to the box", rule A3.10).
    record AllySkipped(AllyCard card, AllySkip reason) implements AllyFact {
    }

    // The token is revealed and goes back into the pool before the result (rule 8.3.6.1); null when it held none.
    // placedBy is the player whose token it was, null for a pool token, so the log can say who placed it.
    record AllyEncountered(int playerNumber, AllyCard card, TraumaToken token, Integer placedBy) implements AllyFact {
    }

    // Off the board and out of the game, a token still on it back into the pool.
    record AllyRemoved(AllyCard card, AllyRemoval reason) implements AllyFact {
    }
}
