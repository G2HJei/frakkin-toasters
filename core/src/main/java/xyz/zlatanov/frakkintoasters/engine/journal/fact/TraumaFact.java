package xyz.zlatanov.frakkintoasters.engine.journal.fact;

import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;

/**
 * The Ionian Nebula's trauma tokens (rule 4.5). Every fact names its tokens; the projections decide who sees them.
 */
public sealed interface TraumaFact extends Fact {

    // The pool, face down and mixed (rule A3.6.2).
    record PoolFilled(int benevolent, int antagonistic, int disaster) implements TraumaFact {
    }

    // From the pool, or the token on "Sickbay" or the "Brig" (rule 8.2.1); from is null for the pool.
    record TokenDrawn(int playerNumber, TraumaToken token, Location from) implements TraumaFact {
    }

    // A disaster is shown as it is drawn (rule 4.5.3). It changes nothing, it tells everyone.
    record TokenRevealed(int playerNumber, TraumaToken token) implements TraumaFact {
    }

    // Back into the pool, face down and mixed (rules 4.5.1, 4.5.3).
    record TokensDiscarded(int playerNumber, List<TraumaToken> tokens) implements TraumaFact {
        public TokensDiscarded {
            tokens = List.copyOf(tokens);
        }
    }

    // A pool token nobody sees goes on the location (rules A3.6.2, 8.2.1).
    // From the player's tokens, or from the pool unseen when placedBy is null (rules 7.5.1, 8.3.6.1, A3.10).
    record TokenPlacedOnAlly(AllyCard card, TraumaToken token, Integer placedBy) implements TraumaFact {
    }

    record TokenPlacedOnLocation(Location location, TraumaToken token) implements TraumaFact {
    }

    record LocationTokenDiscarded(Location location, TraumaToken token) implements TraumaFact {
    }
}
