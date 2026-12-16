package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * A user plays at most {@link #MAX_GAMES} games at once: a seat in a lobby or a running game, and a sandbox that isn't
 * finished. Watching doesn't count.
 */
@Component
@RequiredArgsConstructor
public class GameLimit {

    public static final int MAX_GAMES = 8;

    private final JdbcClient jdbc;

    /**
     * In the transaction that gives the user a game: it locks his row, so two requests at once can't both take his
     * last one.
     */
    public void requireRoom(UUID userId) {
        if (!hasRoom(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You play " + MAX_GAMES + " games already, sandboxes included: that is the most at once");
        }
    }

    // requireRoom's check, for a caller that leaves the user out instead. A bot plays any number of games.
    boolean hasRoom(UUID userId) {
        // Not FOR UPDATE, which also holds off every row that names the user: a rematch, which locks its players one by
        // one, and another game's start, which seats the same ones in another order, would wait for each other.
        val bot = jdbc.sql("SELECT bot IS NOT NULL FROM app_user WHERE id = :user FOR NO KEY UPDATE")
                .param("user", userId)
                .query(Boolean.class)
                .optional();
        if (bot.orElse(false)) {
            return true;
        }
        return jdbc.sql("""
                        SELECT count(*) FROM participant p JOIN game_bundle g ON g.id = p.game_bundle_id
                        WHERE p.user_id = :user AND g.status <> 'FINISHED'
                          AND (p.player_number IS NOT NULL OR g.mode = 'SANDBOX')""")
                .param("user", userId)
                .query(Long.class)
                .single() < MAX_GAMES;
    }
}
