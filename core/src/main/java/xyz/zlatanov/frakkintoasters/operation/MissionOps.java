package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.MissionFact.*;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.MISSION;

/**
 * The card on Demetrius' "Active Mission" space (rule 9.9).
 */
public class MissionOps extends AbstractOps {

    MissionOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    /**
     * The "Bridge": the top card goes face up on "Active Mission". An empty deck is shuffled from its discard pile
     * first (rule A2.3.12).
     */
    public MissionCard activate() {
        MissionCard card = draw(MISSION);
        record(new Activated(card));
        return card;
    }

    public void resolve(MissionOutcome outcome) {
        record(new Resolved(outcome));
    }

    public void turnFaceDown() {
        record(new TurnedFaceDown());
    }

    // The jump's step 3 (rule 12.1.1): where the card on "Active Mission" goes.

    public void reach() {
        record(new Reached(game.missions().active()));
    }

    public void discard() {
        record(new Discarded(game.missions().active()));
    }

    public void shuffleBack() {
        val card = game.missions().active();
        Deck<MissionCard> deck = game.decks().deck(MISSION);
        val drawPile = new ArrayList<>(deck.cards());
        drawPile.add(card);
        record(new ShuffledBack(card, game.randomness().shuffled(drawPile)));
    }
}
