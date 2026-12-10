package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.function.Predicate;

/**
 * A seeded game whose seats bots play from their projections and logs, as the arena plays them.
 */
final class BotPlay {

    final GameEngine  engine;
    final BotMemory[] memories;
    final Bot         bot;
    final long        seed;

    BotPlay(int players, long seed, Bot bot) {
        this.engine = GameEngine.start(players, seed);
        this.memories = new BotMemory[players + 1];
        for (int seat = 1; seat <= players; seat++) {
            memories[seat] = new BotMemory(seat);
        }
        this.bot = bot;
        this.seed = seed;
    }

    int asked() {
        return engine.pendingInput().map(PendingInput::players).map(players -> players.getFirst()).orElse(0);
    }

    GameProjection projection(int seat) {
        return GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), Viewer.player(seat),
                engine::cardsAhead);
    }

    BotMemory follow(int seat) {
        val entries = engine.journal().entries();
        memories[seat].fold(LiveUpdateProjection.of(entries, memories[seat].sequence(), Viewer.player(seat)),
                entries.size());
        return memories[seat];
    }

    BotInput input(int seat) {
        return new BotInput(projection(seat), follow(seat), BotPreset.STEADY.tuning(),
                Bot.random(seed, seat, engine.journal().playedSize()));
    }

    BotAnswer answer(int seat) {
        return bot.answer(input(seat));
    }

    void apply(int seat, BotAnswer answer) {
        switch (answer.move()) {
            case BotMove.Submit(var event) -> engine.submit(seat, event);
            case BotMove.Anytime(var event) -> engine.submit(seat, event);
            case BotMove.Choose(int option, var ignored) ->
                    engine.choose(seat, ((GameProjection.Choose) projection(seat).input()).options().get(option));
            case BotMove.Wait() -> throw new IllegalStateException("Seat " + seat + " is asked and waits");
        }
    }

    /**
     * Plays until the pause holds or the game ends, every seat folding its log at each pause.
     *
     * @return whether the pause holds
     */
    boolean playUntil(Predicate<BotPlay> pause, int inputs) {
        for (int i = 0; i < inputs && engine.pendingInput().isPresent(); i++) {
            if (pause.test(this)) {
                return true;
            }
            val seat = asked();
            apply(seat, answer(seat));
        }
        return engine.pendingInput().isPresent() && pause.test(this);
    }
}
