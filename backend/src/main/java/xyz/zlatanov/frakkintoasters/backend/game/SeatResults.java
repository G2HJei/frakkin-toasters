package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.UUID;

/**
 * Written with the game's summary, so the histories never replay one: the characters as they change while the game runs,
 * the whole result in the transaction that ends it. A seat's row is its own: the results name every user who held it from
 * {@code seat_holder}. An eliminated player has no character any more: his row keeps the last one he played, and that he
 * is out.
 */
@Repository
@RequiredArgsConstructor
public class SeatResults {

    private final JdbcClient jdbc;

    /**
     * Nothing is hidden once the game was won: who won, and who was a Cylon at the end.
     */
    public void won(UUID gameBundleId, GameReport report) {
        clear(gameBundleId);
        for (val player : report.players()) {
            insert(gameBundleId, player.number(),
                    player.eliminated() ? player.formerCharacters().getLast() : player.character(), player.eliminated(),
                    report.winners().contains(player.number()), player.cylon());
        }
    }

    /**
     * Only the characters and who is eliminated, which everyone sees: a running game hides who is a Cylon.
     */
    public void characters(UUID gameBundleId, GameView game) {
        clear(gameBundleId);
        for (val player : game.allPlayers()) {
            insert(gameBundleId, player.number(),
                    player.eliminated() ? player.eliminatedCharacter() : player.character(), player.eliminated(), null,
                    null);
        }
    }

    private void clear(UUID gameBundleId) {
        jdbc.sql("DELETE FROM seat_result WHERE game_bundle_id = :game").param("game", gameBundleId).update();
    }

    private void insert(UUID gameBundleId, int playerNumber, Character character, boolean eliminated, Boolean won,
                        Boolean cylon) {
        jdbc.sql("""
                        INSERT INTO seat_result (game_bundle_id, player_number, character, eliminated, won, cylon)
                        VALUES (:game, :seat, :character, :eliminated, :won, :cylon)""")
                .param("game", gameBundleId)
                .param("seat", playerNumber)
                .param("character", character == null ? null : character.name())
                .param("eliminated", eliminated)
                .param("won", won)
                .param("cylon", cylon)
                .update();
    }
}
