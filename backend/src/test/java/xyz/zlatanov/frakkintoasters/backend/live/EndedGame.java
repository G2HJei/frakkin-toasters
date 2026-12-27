package xyz.zlatanov.frakkintoasters.backend.live;

import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.game.RoomChanged;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;

import java.util.UUID;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

/**
 * Wins a running game of three for the Cylons, with everyone still at its table.
 */
final class EndedGame {

    private EndedGame() {
    }

    static void of(ApplicationContext context, UUID game) {
        context.getBean(JdbcClient.class).sql("DELETE FROM journal_entry WHERE game_bundle_id = :game").param("game", game).update();
        context.getBean(GameSessions.class).start(game, TestEngines.start(3, 1L, new ScriptEvent(single(new CylonsWinEvent()))));
        context.publishEvent(new RoomChanged(game));
    }
}
