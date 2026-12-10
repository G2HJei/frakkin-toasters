package xyz.zlatanov.frakkintoasters.fuzz;

import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns.Input;

import java.util.Optional;

/**
 * Who answers for a seat of a playout, in place of the fuzzer's {@link AnswerFinder}: the arena's bots.
 */
public interface Answerer {

    /**
     * @return the seat's input at the pause where the engine asks it, empty to let the fuzzer answer
     */
    Optional<Input> answer(GameEngine engine, int seat);

    /**
     * @return what the seat does at this pause without being asked, empty for nothing
     */
    default Optional<Input> anytime(GameEngine engine, int seat) {
        return Optional.empty();
    }
}
