package xyz.zlatanov.frakkintoasters.engine.journal.fact;

import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;

/**
 * The Ionian Nebula's Crossroads phase (rule 15) and its Trial (rule 15.4.1). A dealt card leaves the Crossroads deck
 * through {@code DeckFact.CardsDrawn}.
 */
public sealed interface CrossroadsFact extends Fact {

    // The sides the Cylon Leaders are judged on in the phase, by their Infiltration as it begins (rule 15.3.2).
    record PhaseStarted(List<Integer> humanLeaders, List<Integer> cylonLeaders) implements CrossroadsFact {
    }

    // Only he sees it until it is revealed (rule 15.3.3).
    record CardDealt(int playerNumber, CrossroadsCard card) implements CrossroadsFact {
    }

    // From his trauma, face down beside his card (rule 15.3.3).
    record TokenPlayed(int playerNumber, TraumaToken token) implements CrossroadsFact {
    }

    // The card and the token face up (rule 15.3.4); token null when he played none.
    record CardRevealed(int playerNumber, CrossroadsCard card, TraumaToken token) implements CrossroadsFact {
    }

    // The result a player without a token picks as his card is revealed (rule 15.3.3).
    record ResultChosen(int playerNumber, TraumaToken result) implements CrossroadsFact {
    }

    // The Trial's step 1 (rule 15.4.1): the played tokens and those on the allies, "Sickbay" and the "Brig" back into the
    // pool, the allies and the Crossroads Cards out of the game.
    record TrialCleared() implements CrossroadsFact {
    }

    // The Trial's step 2: everyone shows his tokens.
    record TrialTokensShown(int playerNumber, List<TraumaToken> tokens) implements CrossroadsFact {
    }

    // The Trial's steps 2 and 3: the tokens of his side's discarded kind, then all of 2 or fewer, back into the pool.
    record TrialTokensDiscarded(int playerNumber, List<TraumaToken> tokens) implements CrossroadsFact {
    }

    // The Trial's step 6: every trauma token, in the pool and with the players, out of the game.
    record TokensBoxed() implements CrossroadsFact {
    }

    record PhaseEnded() implements CrossroadsFact {
    }
}
