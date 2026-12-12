package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.CrossroadsFact.*;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DeckShuffled;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CROSSROADS;

/**
 * The Ionian Nebula's Crossroads phase (rule 15) and its Trial (rule 15.4.1).
 */
public class CrossroadsOps extends AbstractOps {

    CrossroadsOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    // Shuffled once, at setup (rule A3.6.2): the phase deals from its top (choices.md).
    public void shuffleDeck() {
        record(new DeckShuffled(CROSSROADS, game.randomness().shuffled(List.of(CrossroadsCard.values()))));
    }

    public void start(List<Integer> humanLeaders, List<Integer> cylonLeaders) {
        record(new PhaseStarted(humanLeaders, cylonLeaders));
    }

    public void deal(int playerNumber) {
        CrossroadsCard card = draw(CROSSROADS);
        record(new CardDealt(playerNumber, card));
    }

    public void playToken(int playerNumber, TraumaToken token) {
        record(new TokenPlayed(playerNumber, token));
    }

    public void reveal(int playerNumber) {
        val crossroads = game.crossroads();
        record(new CardRevealed(playerNumber, crossroads.cards().get(playerNumber), crossroads.tokens().get(playerNumber)));
    }

    public void chooseResult(int playerNumber, TraumaToken result) {
        record(new ResultChosen(playerNumber, result));
    }

    public void clearForTrial() {
        record(new TrialCleared());
    }

    public void showTokens(int playerNumber) {
        record(new TrialTokensShown(playerNumber, game.player(playerNumber).trauma()));
    }

    public void discardInTrial(int playerNumber, List<TraumaToken> tokens) {
        if (!tokens.isEmpty()) {
            record(new TrialTokensDiscarded(playerNumber, List.copyOf(tokens)));
        }
    }

    public void boxTokens() {
        record(new TokensBoxed());
    }

    public void end() {
        record(new PhaseEnded());
    }
}
