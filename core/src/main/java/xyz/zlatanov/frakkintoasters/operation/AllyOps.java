package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact.AllyEncountered;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact.AllyPlaced;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact.AllyRemoved;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact.AllySkipped;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedToBottom;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DeckShuffled;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.ally.AllyInPlay;
import xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval;
import xyz.zlatanov.frakkintoasters.state.ally.AllySkip;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.ALLY;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.QUORUM;

/**
 * The Ionian Nebula's allies (rules 7.5, 8.3.6, A3.10). An ally out of play is out of the game: no discard pile.
 */
public class AllyOps extends AbstractOps {

    AllyOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    public void shuffleDeck() {
        record(new DeckShuffled(ALLY, game.randomness().shuffled(List.of(AllyCard.values()))));
    }

    /**
     * The top card, in no pile until it is placed or skipped.
     */
    public AllyCard draw() {
        return draw(ALLY);
    }

    public void skip(AllyCard card, AllySkip reason) {
        record(new AllySkipped(card, reason));
    }

    public void place(AllyCard card, Integer drawnBy) {
        record(new AllyPlaced(card, card.location(), drawnBy));
    }

    public void encounter(int playerNumber, AllyCard card) {
        val ally = inPlay(card);
        record(new AllyEncountered(playerNumber, card, ally.token(), ally.placedBy()));
    }

    public void remove(AllyCard card, AllyRemoval reason) {
        record(new AllyRemoved(card, reason));
    }

    // Aaron Doral's upper result: the cards he looked at, in no pile until kept or put at the bottom.
    public List<QuorumCard> takeTopQuorumCards(int count) {
        return count == 0 ? List.of() : draw(QUORUM, count);
    }

    public void putQuorumCardsAtBottom(List<QuorumCard> cards) {
        if (!cards.isEmpty()) {
            record(new CardsAddedToBottom(QUORUM, cards));
        }
    }

    private AllyInPlay inPlay(AllyCard card) {
        return game.allies().ally(card).orElseThrow(() -> new FrakCallTheAdmiralException(card + " isn't in play"));
    }
}
