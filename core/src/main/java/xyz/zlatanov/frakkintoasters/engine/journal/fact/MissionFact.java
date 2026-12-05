package xyz.zlatanov.frakkintoasters.engine.journal.fact;

import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;

import java.util.List;

/**
 * The Mission Card on Demetrius' "Active Mission" space (rule 9.9). Its draw is the deck's {@code CardsDrawn}.
 */
public sealed interface MissionFact extends Fact {

    // The "Bridge" puts the card it drew face up on "Active Mission" (rule 9.9.2).
    record Activated(MissionCard card) implements MissionFact {
    }

    record Resolved(MissionOutcome outcome) implements MissionFact {
    }

    // A failed distance mission counts nothing (rule 9.9.3.3).
    record TurnedFaceDown() implements MissionFact {
    }

    // The jump (rule 12.1.1 step 3): a face up distance mission goes next to the Objective Card,
    record Reached(MissionCard card) implements MissionFact {
    }

    // another face up one onto the discard pile, face up,
    record Discarded(MissionCard card) implements MissionFact {
    }

    // and a face down one into the deck, which is shuffled. Only the draw pile: the discard pile stays.
    record ShuffledBack(MissionCard card, List<MissionCard> drawOrder) implements MissionFact {
    }
}
