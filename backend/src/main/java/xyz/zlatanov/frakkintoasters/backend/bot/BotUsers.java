package xyz.zlatanov.frakkintoasters.backend.bot;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;

import java.util.Optional;
import java.util.UUID;

/**
 * The bot users ({@code V23__bots.sql}): six of each preset, each in as many games as it is given.
 */
@Repository
@RequiredArgsConstructor
public class BotUsers {

    private final JdbcClient jdbc;

    /**
     * A bot of the preset that isn't in the game, one that hasn't held a seat of it first: a bot that leaves a seat
     * leaves the game, and a name that comes back would seem to change seats.
     */
    public Optional<UUID> free(UUID gameBundleId, BotPreset preset) {
        return jdbc.sql("""
                        SELECT u.id FROM app_user u
                        WHERE u.bot = :preset
                          AND NOT EXISTS (SELECT 1 FROM participant p WHERE p.game_bundle_id = :game AND p.user_id = u.id)
                        ORDER BY EXISTS (SELECT 1 FROM seat_holder s WHERE s.game_bundle_id = :game AND s.user_id = u.id),
                                 u.name
                        LIMIT 1""")
                .param("game", gameBundleId)
                .param("preset", preset.name())
                .query(UUID.class)
                .optional();
    }

    public boolean isBot(UUID userId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM app_user WHERE id = :user AND bot IS NOT NULL)")
                .param("user", userId)
                .query(Boolean.class)
                .single();
    }
}
