package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.history.PlayerHistory;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;

/**
 * Games of three whose hours pass by moving what is stored into the past, so their waits may be a few seconds longer.
 */
class ResponseTimesTest extends BackendTest {

    // a decision with more than one answer, or the engine would take the only one
    private static final Followup PLAYER_1   = single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class));
    private static final Followup PLAYER_2   = single(new PlayerDecisionEvent<>(2, SelectCharacterEvent.class));
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    @Autowired
    MockMvc       mvc;
    @Autowired
    GameBundles   bundles;
    @Autowired
    GameSessions  sessions;
    @Autowired
    JournalCodec  codec;
    @Autowired
    Lobby         lobby;
    @Autowired
    Seats         seats;
    @Autowired
    PlayerHistory history;

    private final List<UUID> users = new ArrayList<>();

    @Test
    void theEndOfAGameByEmailCountsWhatEachPlayerTookToRespond() throws Exception {
        val game = start(Pace.PBEM, false);
        hoursPass(game, 5);
        submit(game, 1);
        hoursPass(game, 2);
        assertEquals(Optional.empty(), average(0), "the game goes on");

        submit(game, 2);

        assertEquals(GameStatus.FINISHED, bundles.find(game).orElseThrow().status());
        assertHours(5, average(0));
        assertHours(2, average(1));
        assertEquals(Optional.empty(), average(2), "nobody asked him");
        val viewer = authentication(new AppUserAuthentication(users.get(2)));
        mvc.perform(get("/api/users/" + users.getFirst()).with(viewer))
                .andExpect(jsonPath("$.averagePbemResponseSeconds").value(average(0).orElseThrow()));
        mvc.perform(get("/api/users/" + users.get(2)).with(viewer))
                .andExpect(jsonPath("$.averagePbemResponseSeconds").isEmpty());
    }

    @Test
    void whoTakesASeatKeptNobodyWaitingBefore() {
        val game = start(Pace.PBEM, false);
        submit(game, 1);
        hoursPass(game, 30);
        lobby.kick(game, users.getFirst(), users.get(1), false);
        val dualla = createUser("Dualla");
        lobby.join(game, dualla, Role.OBSERVER);
        lobby.takeSeat(game, dualla, 2);
        hoursPass(game, 3);

        submit(game, 2);

        assertHours(3, history.averageResponseSeconds(dualla, 10));
        assertEquals(Optional.empty(), average(1), "he never answered");
    }

    @Test
    void aLiveAPracticeAndAnAbandonedGameCountNothing() {
        for (val game : List.of(start(Pace.LIVE, false), start(Pace.PBEM, true))) {
            submit(game, 1);
            submit(game, 2);
            assertEquals(GameStatus.FINISHED, bundles.find(game).orElseThrow().status());
        }
        val abandoned = start(Pace.PBEM, false);
        submit(abandoned, 1);
        lobby.vote(abandoned, users.getFirst(), VoteKind.ABANDON, 0);

        assertEquals(0, jdbc.sql("SELECT count(*) FROM response_time WHERE user_id IN (:users)")
                .param("users", users)
                .query(Long.class)
                .single());
    }

    @Test
    void aBotsAnswersAreNobodys() {
        val game = start(Pace.PBEM, false);
        val bot = jdbc.sql("SELECT id FROM app_user WHERE bot IS NOT NULL LIMIT 1").query(UUID.class).single();
        jdbc.sql("UPDATE seat_holder SET user_id = :bot WHERE game_bundle_id = :game AND player_number = 2")
                .param("bot", bot)
                .param("game", game)
                .update();
        submit(game, 1);
        submit(game, 2);

        assertEquals(List.of(users.getFirst()), jdbc.sql("SELECT user_id FROM response_time WHERE game_bundle_id = :game")
                .param("game", game)
                .query(UUID.class)
                .list());
    }

    // Two responses of an hour and one of four are two hours on average, not two and a half.
    @Test
    void theAverageIsOverTheResponsesOfTheLastGames() {
        val user = createUser("Helo");
        ended(user, 3, 1, 100 * 3600);
        ended(user, 2, 2, 2 * 3600);
        ended(user, 1, 1, 4 * 3600);

        assertEquals(Optional.of(2 * 3600L), history.averageResponseSeconds(user, 2));
    }

    @Test
    void aDeletedGameTakesItsResponsesWithIt() {
        val user = createUser("Helo");
        val game = ended(user, 1, 1, 60);

        bundles.delete(game);

        assertEquals(Optional.empty(), history.averageResponseSeconds(user, 10));
    }

    private UUID ended(UUID user, int daysAgo, int responses, long seconds) {
        val game = bundles.create("Ended", user);
        jdbc.sql("UPDATE game_bundle SET status = 'FINISHED', end_reason = 'WON', ended_at = now() - make_interval(days => :days) WHERE id = :game")
                .param("days", daysAgo)
                .param("game", game)
                .update();
        jdbc.sql("INSERT INTO response_time VALUES (:game, :user, :responses, :seconds)")
                .param("game", game)
                .param("user", user)
                .param("responses", responses)
                .param("seconds", seconds)
                .update();
        return game;
    }

    // what the lobby's start does, with a script that asks player 1, then player 2, and ends
    private UUID start(Pace pace, boolean practice) {
        users.clear();
        for (int seat = 1; seat <= 3; seat++) {
            users.add(createUser("Player " + seat));
        }
        val game = bundles.create("By email", users.getFirst(), practice);
        lobby.join(game, users.getFirst(), Role.PLAYER);
        users.subList(1, 3).forEach(user -> lobby.join(game, user, Role.PLAYER));
        bundles.pace(game, pace, 60);
        for (int seat = 1; seat <= 3; seat++) {
            seats.take(game, seat, users.get(seat - 1));
        }
        bundles.playerCount(game, 3);
        sessions.start(game, TestEngines.start(3, 1L, new ScriptEvent(all(PLAYER_1, PLAYER_2, CYLONS_WIN))));
        return game;
    }

    private void hoursPass(UUID game, int hours) {
        jdbc.sql("UPDATE journal_entry SET recorded_at = recorded_at - make_interval(hours => :hours) WHERE game_bundle_id = :game")
                .param("hours", hours)
                .param("game", game)
                .update();
        jdbc.sql("UPDATE seat_holder SET since = since - make_interval(hours => :hours) WHERE game_bundle_id = :game")
                .param("hours", hours)
                .param("game", game)
                .update();
        sessions.evict(game);
    }

    private void submit(UUID game, int player) {
        val viewer = Viewer.player(player);
        assertInstanceOf(Accepted.class, sessions.submit(game, viewer, sessions.status(game, viewer).token(),
                codec.writeEvent(new SelectCharacterEvent(player, player == 1 ? SAUL_TIGH : LAURA_ROSLIN))));
    }

    private Optional<Long> average(int user) {
        return history.averageResponseSeconds(users.get(user), 10);
    }

    private static void assertHours(int hours, Optional<Long> seconds) {
        val over = seconds.orElseThrow() - hours * 3600L;
        assertTrue(over >= 0 && over < 60, seconds + " is not " + hours + " hours");
    }
}
