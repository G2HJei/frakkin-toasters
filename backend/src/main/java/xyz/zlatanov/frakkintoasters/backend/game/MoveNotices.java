package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Who was told of a game by a push or an email: once of each {@link Notice}, until he takes a move or the game no longer
 * waits for him so. {@code Participants.seat} clears them too, so a seat's next player starts untold.
 */
@Repository
@RequiredArgsConstructor
public class MoveNotices {

    /**
     * What he is told, each in a column of its own: told of his cards, he still hears of his move.
     */
    @RequiredArgsConstructor
    public enum Notice {
        MOVE("notified_to_move"),
        CARDS_AHEAD("notified_ahead");

        private final String column;
    }

    private final JdbcClient jdbc;

    /**
     * @return whether he is told now: not when he was told already, or lost his seat
     */
    public boolean claim(UUID gameBundleId, UUID userId, Notice notice) {
        return jdbc.sql("""
                        UPDATE participant SET %1$s = true
                        WHERE game_bundle_id = :game AND user_id = :user AND player_number IS NOT NULL
                          AND NOT %1$s""".formatted(notice.column))
                .param("game", gameBundleId)
                .param("user", userId)
                .update() > 0;
    }

    // it went out on no channel after all
    public void release(UUID gameBundleId, UUID userId, Notice notice) {
        jdbc.sql("UPDATE participant SET %s = false WHERE game_bundle_id = :game AND user_id = :user"
                        .formatted(notice.column))
                .param("game", gameBundleId)
                .param("user", userId)
                .update();
    }

    /**
     * After a change of the game, forgets what everyone else was told: that wait is over, e.g. as another player's card
     * closed the interrupt window, so he hears of the next one. Each notice goes by its own seats, as a player told of his
     * move may now only choose his cards ahead.
     *
     * @param asked the seats it asked before the change and still does
     * @param ahead those that could choose their cards ahead before it and still can
     */
    // writes nothing for a player who wasn't told, as most moves are
    void keepOnly(UUID gameBundleId, List<Integer> asked, List<Integer> ahead) {
        jdbc.sql("""
                        UPDATE participant
                        SET notified_to_move = notified_to_move AND player_number = ANY (:asked),
                            notified_ahead = notified_ahead AND player_number = ANY (:ahead)
                        WHERE game_bundle_id = :game
                          AND (notified_to_move AND player_number <> ALL (:asked)
                               OR notified_ahead AND player_number <> ALL (:ahead))""")
                .param("game", gameBundleId)
                .param("asked", asked.toArray(Integer[]::new))
                .param("ahead", ahead.toArray(Integer[]::new))
                .update();
    }
}
