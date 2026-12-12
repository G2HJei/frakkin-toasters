package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TraumaFact.*;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.*;

/**
 * The trauma tokens (rule 4.5). A draw from the pool takes a random token by its counts.
 */
public class TraumaOps extends AbstractOps {

    TraumaOps(Game game, FactRecorder recorder) {
        super(game, recorder);
    }

    public void fillPool() {
        record(new PoolFilled(BENEVOLENT.inBox(), ANTAGONISTIC.inBox(), DISASTER.inBox()));
    }

    /**
     * @return the token drawn, none when the pool is empty
     */
    public Optional<TraumaToken> draw(int playerNumber) {
        val token = randomPoolToken();
        token.ifPresent(drawn -> record(new TokenDrawn(playerNumber, drawn, null)));
        return token;
    }

    public TraumaToken takeFrom(int playerNumber, Location location) {
        val token = game.trauma().on(location);
        if (token == null) {
            throw new FrakCallTheAdmiralException("No trauma token on " + location);
        }
        record(new TokenDrawn(playerNumber, token, location));
        return token;
    }

    public void reveal(int playerNumber, TraumaToken token) {
        record(new TokenRevealed(playerNumber, token));
    }

    public void discard(int playerNumber, List<TraumaToken> tokens) {
        if (!tokens.isEmpty()) {
            record(new TokensDiscarded(playerNumber, tokens));
        }
    }

    public void discardRandom(int playerNumber, int count) {
        val held = game.randomness().shuffled(game.player(playerNumber).trauma());
        discard(playerNumber, held.subList(0, Math.min(count, held.size())));
    }

    // His disasters go back into the pool once his draw is over (rule 4.5.3).
    public void returnDisasters(int playerNumber) {
        discard(playerNumber, game.player(playerNumber).trauma().stream().filter(DISASTER::equals).toList());
    }

    /**
     * A pool token nobody sees goes on the ally, none when the pool is empty.
     */
    public void placeOnAlly(AllyCard card) {
        randomPoolToken().ifPresent(token -> record(new TokenPlacedOnAlly(card, token, null)));
    }

    public void placeOnAlly(int playerNumber, AllyCard card, TraumaToken token) {
        record(new TokenPlacedOnAlly(card, token, playerNumber));
    }

    /**
     * A pool token nobody sees goes on the location, none when the pool is empty.
     */
    public void placeOn(Location location) {
        randomPoolToken().ifPresent(token -> record(new TokenPlacedOnLocation(location, token)));
    }

    private Optional<TraumaToken> randomPoolToken() {
        val pool = game.trauma().pool();
        val size = game.trauma().poolSize();
        if (size == 0) {
            return Optional.empty();
        }
        var pick = game.randomness().nextInt(0, size);
        for (val token : TraumaToken.values()) {
            pick -= pool.get(token);
            if (pick < 0) {
                return Optional.of(token);
            }
        }
        throw new FrakCallTheAdmiralException("The pool counts " + size + " tokens: " + pool);
    }
}
