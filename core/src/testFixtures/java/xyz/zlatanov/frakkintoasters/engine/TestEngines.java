package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

public final class TestEngines {

    private TestEngines() {
    }

    public static GameEngine start(int playerCount, Randomness randomness, Event first) {
        return new GameEngine(playerCount, randomness, ObjectiveCard.KOBOL, first);
    }

    /**
     * A seeded engine: its randomness comes from the seed and the size of the journal, so a restore with the seed goes
     * on like the original.
     */
    public static GameEngine start(int playerCount, long seed, Event first) {
        return start(playerCount, seed, ObjectiveCard.KOBOL, first);
    }

    public static GameEngine start(int playerCount, long seed, ObjectiveCard objective, Event first) {
        return new GameEngine(playerCount, seed, objective, first);
    }

    public static GameEngine start(int playerCount, Randomness randomness, GameOptions options, Event first) {
        return new GameEngine(playerCount, randomness, ObjectiveCard.KOBOL, options, first);
    }

    /**
     * The options of a game with all 39 Loyalty Cards, for a script that deals a Personal Goal or one of the Final Five.
     */
    public static final GameOptions ALL_LOYALTY_CARDS = GameOptions.builder().personalGoals(true).finalFive(true).build();

    public static GameEngine start(int playerCount, long seed, ObjectiveCard objective, GameOptions options, Event first) {
        return new GameEngine(playerCount, seed, objective, options, first);
    }

    public static GameEngine start(int playerCount, Randomness randomness, ObjectiveCard objective, GameOptions options,
                                   Event first) {
        return new GameEngine(playerCount, randomness, objective, options, first);
    }
}
