package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Who was told by a push or an email that a game waits for him ({@code participant.notified_to_move}): once, until he
 * takes a move. {@code Participants.seat} clears it too, so a seat's next player starts untold.
 */
@Repository
@RequiredArgsConstructor
public class MoveNotices {

    private final JdbcClient jdbc;

    /**
     * @return whether he is told now: not when he was told already, or lost his seat
     */
    public boolean claim(UUID gameBundleId, UUID userId) {
        return jdbc.sql("""
                        UPDATE participant SET notified_to_move = true
                        WHERE game_bundle_id = :game AND user_id = :user AND player_number IS NOT NULL
                          AND NOT notified_to_move""")
                .param("game", gameBundleId)
                .param("user", userId)
                .update() > 0;
    }

    // it went out on no channel after all
    public void release(UUID gameBundleId, UUID userId) {
        jdbc.sql("UPDATE participant SET notified_to_move = false WHERE game_bundle_id = :game AND user_id = :user")
                .param("game", gameBundleId)
                .param("user", userId)
                .update();
    }

    // writes nothing for a player who wasn't told, as most moves are
    void clear(UUID gameBundleId, int seat) {
        jdbc.sql("""
                        UPDATE participant SET notified_to_move = false
                        WHERE game_bundle_id = :game AND player_number = :seat AND notified_to_move""")
                .param("game", gameBundleId)
                .param("seat", seat)
                .update();
    }
}
