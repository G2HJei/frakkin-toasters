package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.EndReason;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class GameBundles {

    private final JdbcClient   jdbc;
    private final JournalCodec codec;

    public UUID create(String name, UUID hostUserId) {
        return create(name, hostUserId, false);
    }

    public UUID create(String name, UUID hostUserId, boolean practice) {
        var id = UUID.randomUUID();
        var now = Timestamp.from(Instant.now());
        jdbc.sql("""
                        INSERT INTO game_bundle (id, name, status, turn, host_user_id, created_at, updated_at, practice)
                        VALUES (:id, :name, 'LOBBY', 0, :host, :now, :now, :practice)""")
                .param("id", id)
                .param("name", name)
                .param("host", hostUserId)
                .param("now", now)
                .param("practice", practice)
                .update();
        return id;
    }

    public UUID createSandbox(String name, UUID userId) {
        var id = UUID.randomUUID();
        var now = Timestamp.from(Instant.now());
        jdbc.sql("""
                        INSERT INTO game_bundle (id, name, status, turn, host_user_id, created_at, updated_at, mode)
                        VALUES (:id, :name, 'LOBBY', 0, :host, :now, :now, 'SANDBOX')""")
                .param("id", id)
                .param("name", name)
                .param("host", userId)
                .param("now", now)
                .update();
        return id;
    }

    public Optional<GameBundle> find(UUID id) {
        return jdbc.sql("SELECT * FROM game_bundle WHERE id = :id")
                .param("id", id)
                .query(this::map)
                .optional();
    }

    /**
     * Locks the row until the transaction ends, so two users can't change the seats of a lobby at once.
     */
    public Optional<GameBundle> findForUpdate(UUID id) {
        return jdbc.sql("SELECT * FROM game_bundle WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(this::map)
                .optional();
    }

    /**
     * The first summary is the start's, and the one of the command that ends the game is the last: a finished game takes
     * no command.
     *
     * @param waitingInSecret whether the input those players are asked for is secret, which hides who they are
     */
    public void updateSummary(UUID id, GameStatus status, int turn, Team winnerTeam,
                              List<Integer> waitingForPlayerNumbers, boolean waitingInSecret) {
        jdbc.sql("""
                        UPDATE game_bundle
                        SET status = :status, turn = :turn, winner_team = :winner, waiting_for_player_numbers = :waiting,
                            waiting_in_secret = :secret, updated_at = :now,
                            started_at = COALESCE(started_at, :now),
                            end_reason = CASE WHEN :status = 'FINISHED' THEN 'WON' END,
                            ended_at = CASE WHEN :status = 'FINISHED' THEN CAST(:now AS timestamptz) END
                        WHERE id = :id""")
                .param("id", id)
                .param("status", status.name())
                .param("turn", turn)
                .param("winner", winnerTeam == null ? null : winnerTeam.name())
                .param("waiting", waitingForPlayerNumbers.toArray(Integer[]::new))
                .param("secret", waitingInSecret)
                .param("now", Timestamp.from(Instant.now()))
                .update();
    }

    /**
     * A game that finished already keeps how and when it ended.
     *
     * @return whether this ended it
     */
    public boolean end(UUID id, EndReason reason) {
        return jdbc.sql("""
                        UPDATE game_bundle
                        SET status = 'FINISHED', end_reason = :reason, waiting_for_player_numbers = '{}', updated_at = :now,
                            ended_at = :now
                        WHERE id = :id AND status <> 'FINISHED'""")
                .param("id", id)
                .param("reason", reason.name())
                .param("now", Timestamp.from(Instant.now()))
                .update() > 0;
    }

    public void playerCount(UUID id, int playerCount) {
        jdbc.sql("UPDATE game_bundle SET player_count = :count WHERE id = :id")
                .param("id", id)
                .param("count", playerCount)
                .update();
    }

    public void objective(UUID id, ObjectiveCard objective) {
        jdbc.sql("UPDATE game_bundle SET objective = :objective WHERE id = :id")
                .param("id", id)
                .param("objective", objective.name())
                .update();
    }

    public void options(UUID id, GameOptions options) {
        jdbc.sql("UPDATE game_bundle SET options = CAST(:options AS jsonb) WHERE id = :id")
                .param("id", id)
                .param("options", JournalCodec.stringify(codec.values().write(options, GameOptions.class)))
                .update();
    }

    public void pace(UUID id, Pace pace, int minutesPerPlayer) {
        jdbc.sql("UPDATE game_bundle SET pace = :pace, minutes_per_player = :minutes WHERE id = :id")
                .param("id", id)
                .param("pace", pace.name())
                .param("minutes", minutesPerPlayer)
                .update();
    }

    /**
     * Leaves {@code updated_at} alone: it is the last move, and time that runs out is none.
     */
    void time(UUID id, SeatClock clock) {
        jdbc.sql("UPDATE game_bundle SET time_left = :left, time_shown = :shown WHERE id = :id")
                .param("id", id)
                .param("left", clock.left().toArray(Long[]::new))
                .param("shown", clock.shown().toArray(Long[]::new))
                .update();
    }

    /**
     * Sets {@code updated_at} as a move does: the seat's new player gets the whole time before a game without a
     * move is deleted.
     */
    void seatsChanged(UUID id) {
        jdbc.sql("UPDATE game_bundle SET updated_at = :now WHERE id = :id")
                .param("id", id)
                .param("now", Timestamp.from(Instant.now()))
                .update();
    }

    List<UUID> runningLive() {
        return jdbc.sql("SELECT id FROM game_bundle WHERE status = 'RUNNING' AND pace = 'LIVE'").query(UUID.class).list();
    }

    public void closedSeats(UUID id, int closedSeats) {
        jdbc.sql("UPDATE game_bundle SET closed_seats = :closed WHERE id = :id")
                .param("id", id)
                .param("closed", closedSeats)
                .update();
    }

    public void rematch(UUID id, UUID rematchId) {
        jdbc.sql("UPDATE game_bundle SET rematch_id = :rematch WHERE id = :id")
                .param("id", id)
                .param("rematch", rematchId)
                .update();
    }

    public void seed(UUID id, Long seed) {
        jdbc.sql("UPDATE game_bundle SET seed = :seed WHERE id = :id")
                .param("id", id)
                .param("seed", seed)
                .update();
    }

    public void formatVersion(UUID id, int formatVersion) {
        jdbc.sql("UPDATE game_bundle SET format_version = :version WHERE id = :id")
                .param("id", id)
                .param("version", formatVersion)
                .update();
    }

    public Set<Integer> botSeats(UUID id) {
        return seats(id, true);
    }

    Set<Integer> peoplesSeats(UUID id) {
        return seats(id, false);
    }

    private Set<Integer> seats(UUID id, boolean bots) {
        return Set.copyOf(jdbc.sql("""
                        SELECT p.player_number FROM participant p JOIN app_user u ON u.id = p.user_id
                        WHERE p.game_bundle_id = :id AND p.player_number IS NOT NULL AND (u.bot IS NOT NULL) = :bots""")
                .param("id", id)
                .param("bots", bots)
                .query(Integer.class)
                .list());
    }

    public List<UUID> rematchOf(UUID id) {
        return jdbc.sql("SELECT id FROM game_bundle WHERE rematch_id = :id").param("id", id).query(UUID.class).list();
    }

    public void forgetRematch(UUID id) {
        jdbc.sql("UPDATE game_bundle SET rematch_id = NULL WHERE rematch_id = :id").param("id", id).update();
    }

    /**
     * Deletes the game with everything that belongs to it. A finished game whose rematch it was offers a new one.
     */
    public void delete(UUID id) {
        forgetRematch(id);
        for (var table : List.of("journal_entry", "participant", "seat_holder", "game_ban", "vote", "chat_message",
                "problem_report", "seat_result", "response_time", "player_notes")) {
            jdbc.sql("DELETE FROM " + table + " WHERE game_bundle_id = :id").param("id", id).update();
        }
        jdbc.sql("DELETE FROM game_bundle WHERE id = :id").param("id", id).update();
    }

    public GameBundle map(ResultSet row, int ignored) throws SQLException {
        var winner = row.getString("winner_team");
        var endReason = row.getString("end_reason");
        return new GameBundle(
                row.getObject("id", UUID.class),
                row.getString("name"),
                GameStatus.valueOf(row.getString("status")),
                row.getInt("turn"),
                row.getObject("host_user_id", UUID.class),
                winner == null ? null : Team.valueOf(winner),
                List.of((Integer[]) row.getArray("waiting_for_player_numbers").getArray()),
                row.getTimestamp("created_at").toInstant(),
                row.getTimestamp("updated_at").toInstant(),
                (Integer) row.getObject("format_version"),
                GameBundle.GameMode.valueOf(row.getString("mode")),
                (Long) row.getObject("seed"),
                endReason == null ? null : EndReason.valueOf(endReason),
                row.getObject("rematch_id", UUID.class),
                (Integer) row.getObject("player_count"),
                instant(row.getTimestamp("started_at")),
                instant(row.getTimestamp("ended_at")),
                ObjectiveCard.valueOf(row.getString("objective")),
                (GameOptions) codec.values().read(JournalCodec.parse(row.getString("options")), GameOptions.class),
                row.getBoolean("practice"),
                row.getInt("closed_seats"),
                Pace.valueOf(row.getString("pace")),
                row.getInt("minutes_per_player"),
                times(row, "time_left"),
                times(row, "time_shown"));
    }

    private static List<Long> times(ResultSet row, String column) throws SQLException {
        var times = row.getArray(column);
        return times == null ? null : List.of((Long[]) times.getArray());
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
