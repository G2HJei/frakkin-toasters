package xyz.zlatanov.frakkintoasters.backend.notes;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * What a player writes down for himself in a game: one text per user and game, which nobody else reads, whoever holds
 * his seat after him neither.
 */
@Service
@RequiredArgsConstructor
public class PlayerNotes {

    // about two printed pages, as the drawer's box takes at most (NotesDrawer's MAX_LENGTH)
    public static final int MAX_LENGTH = 5000;

    private final JdbcClient jdbc;

    /**
     * @return empty when he wrote none
     */
    public String of(UUID gameBundleId, UUID userId) {
        return jdbc.sql("SELECT text FROM player_notes WHERE game_bundle_id = :game AND user_id = :user")
                .param("game", gameBundleId)
                .param("user", userId)
                .query(String.class)
                .optional()
                .orElse("");
    }

    public void save(UUID gameBundleId, UUID userId, String text) {
        if (text.length() > MAX_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notes have at most " + MAX_LENGTH + " characters");
        }
        jdbc.sql("""
                        INSERT INTO player_notes (game_bundle_id, user_id, text) VALUES (:game, :user, :text)
                        ON CONFLICT (game_bundle_id, user_id) DO UPDATE SET text = excluded.text""")
                .param("game", gameBundleId)
                .param("user", userId)
                .param("text", text)
                .update();
    }
}
