package xyz.zlatanov.frakkintoasters.backend.statistics;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.game.JournalStore;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.sandbox.Sandboxes;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.GamesPlayed;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.ObjectiveStatistics;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.projection.GameTally;
import xyz.zlatanov.frakkintoasters.projection.GameTally.Side;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SiteFigures;
import xyz.zlatanov.frakkintoasters.projection.Totals;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.EARTH;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;

/**
 * Games of three that ask player 1 and player 2 for a character, lose a civilian ship and end with a win of the Cylons,
 * which every seat loses.
 */
class StatisticsTest extends BackendTest {

    // a decision with more than one answer, or the engine would take the only one
    private static final Followup SCRIPT = all(single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class)),
            single(new PlayerDecisionEvent<>(2, SelectCharacterEvent.class)),
            all(new DrawAndDestroyCivilianShipsEvent(1), new CylonsWinEvent()));

    @Autowired
    MockMvc         mvc;
    @Autowired
    GameBundles     bundles;
    @Autowired
    GameSessions    sessions;
    @Autowired
    JournalStore    journals;
    @Autowired
    JournalCodec    codec;
    @Autowired
    Lobby           lobby;
    @Autowired
    Seats           seats;
    @Autowired
    Sandboxes       sandboxes;
    @Autowired
    StatisticsStore statistics;

    private final List<UUID> users = new ArrayList<>();

    @Test
    void theEndOfAGameCountsForEachWhatHappenedWhileHeHeldTheSeat() {
        val before = site();
        val game = start(Pace.PBEM, false);
        submit(game, 1);
        hourPasses(game);
        lobby.kick(game, users.getFirst(), users.get(1), false);
        val dualla = createUser("Dualla");
        lobby.join(game, dualla, Role.OBSERVER);
        lobby.takeSeat(game, dualla, 2);
        hourPasses(game);
        assertEquals(Statistics.NONE, of(users.get(1)), "the game goes on");

        submit(game, 2);

        val tigh = regular(users.getFirst());
        assertEquals(1, tigh.table().games());
        assertEquals(Map.of(Side.HUMAN, 1), tigh.results().lost());
        assertEquals(Map.of(CharacterType.MILITARY_LEADER, 1), tigh.play().startingTypes());
        assertEquals(0, tigh.seatsFilled());
        val taken = regular(dualla);
        assertEquals(1, taken.table().games());
        assertEquals(1, taken.seatsFilled());
        assertEquals(Map.of(LAURA_ROSLIN, 1), taken.play().characters());
        assertEquals(GamesPlayed.builder().left(1).playedIn(1).build(), regular(users.get(1)), "he left before he did anything");
        // once for the game, and the rest for each of the four
        val site = site();
        assertEquals(before.table().games() + 1, site.table().games());
        assertEquals(before.left() + 1, site.left());
        assertEquals(before.seatsFilled() + 1, site.seatsFilled());
        assertEquals(before.playedIn() + 4, site.playedIn());
        assertEquals(before.results().lost().getOrDefault(Side.HUMAN, 0) + 3, site.results().lost().get(Side.HUMAN));
        assertEquals(before.play().characters().getOrDefault(SAUL_TIGH, 0) + 1, site.play().characters().get(SAUL_TIGH));
        // the site's alone
        assertEquals(before.site().shipsLost().getOrDefault(ShipType.CIVILIAN, 0) + 1, site.site().shipsLost().get(ShipType.CIVILIAN));
        assertEquals(SiteFigures.NONE, tigh.site());

        // what the migration reads from the rows
        val stored = journals.load(game);
        val table = statistics.table(game).orElseThrow();
        val shares = table.won(GameTally.of(stored.journal().entries(), table.holders(stored.times())).orElseThrow());
        shares.people().forEach((user, share) -> assertEquals(of(user), share));
        assertEquals(4, shares.people().size());
    }

    @Test
    void whoComesBackToHisSeatNeitherLeftNorFilledOne() {
        val game = start(Pace.PBEM, false);
        submit(game, 1);
        lobby.leave(game, users.get(1));
        lobby.takeSeat(game, users.get(1), 2);
        submit(game, 2);

        val played = regular(users.get(1));
        assertEquals(1, played.table().games());
        assertEquals(0, played.left());
        assertEquals(0, played.seatsFilled());
    }

    @Test
    void aLiveAndAPracticeGameCountApart() {
        val live = start(Pace.LIVE, false);
        submit(live, 1);
        submit(live, 2);
        assertEquals(1, regular(users.getFirst()).live());

        val practice = start(Pace.PBEM, true);
        val bot = jdbc.sql("SELECT id FROM app_user WHERE bot IS NOT NULL LIMIT 1").query(UUID.class).single();
        jdbc.sql("UPDATE seat_holder SET user_id = :bot WHERE game_bundle_id = :game AND player_number = 3")
                .param("bot", bot)
                .param("game", practice)
                .update();
        submit(practice, 1);
        submit(practice, 2);
        val counted = of(users.getFirst()).objectives().get(KOBOL);
        assertEquals(GamesPlayed.NONE, counted.regular());
        assertEquals(1, counted.practice().table().games());
        assertEquals(0, counted.practice().live());
        assertEquals(1, counted.practice().bots());
        assertEquals(Statistics.NONE, of(bot));
    }

    @Test
    void anAbandonedGameCountsOnlyForWhoLeftItBefore() {
        val before = site();
        val game = start(Pace.PBEM, false);
        submit(game, 1);
        lobby.kick(game, users.getFirst(), users.get(2), false);
        val dualla = createUser("Dualla");
        lobby.join(game, dualla, Role.OBSERVER);
        lobby.takeSeat(game, dualla, 3);
        lobby.vote(game, users.getFirst(), VoteKind.ABANDON, 0);

        assertTrue(bundles.find(game).isEmpty());
        val left = GamesPlayed.builder().left(1).build();
        assertEquals(left, regular(users.get(2)));
        for (val user : List.of(users.getFirst(), users.get(1), dualla)) {
            assertEquals(Statistics.NONE, of(user));
        }
        assertEquals(Totals.sum(before, left), site());
    }

    @Test
    void aSandboxCountsOnlyAsCreated() {
        val user = createUser("Baltar");
        sandboxes.start(user, 3, 1L, "Lab", EARTH, GameOptions.DEFAULT);

        assertEquals(new Statistics(Map.of(EARTH, new ObjectiveStatistics(1, null, null))), of(user));
    }

    @Test
    void statisticsThatCantBeReadDontKeepAGameFromEnding() {
        val game = start(Pace.PBEM, false);
        jdbc.sql("UPDATE app_user SET statistics = '{\"gone\": 1}' WHERE id = :id").param("id", users.getFirst()).update();
        submit(game, 1);
        submit(game, 2);

        assertEquals(GameStatus.FINISHED, bundles.find(game).orElseThrow().status());
        assertEquals("{\"gone\":1}", statistics.ofUser(users.getFirst()).toString());
        assertEquals(1, regular(users.get(1)).table().games());
    }

    @Test
    void anyoneLoggedInSeesAUsersStatisticsAndTheSites() throws Exception {
        val game = start(Pace.PBEM, false);
        submit(game, 1);
        submit(game, 2);
        val viewer = authentication(new AppUserAuthentication(createUser("Agathon")));

        mvc.perform(get("/api/users/" + users.getFirst()).with(viewer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statistics.objectives.KOBOL.regular.table.games").value(1));
        mvc.perform(get("/api/statistics").with(viewer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.objectives.KOBOL.regular.table.games").isNumber());
        mvc.perform(get("/api/statistics")).andExpect(status().isUnauthorized());
    }

    // what the lobby's start does, with the script
    private UUID start(Pace pace, boolean practice) {
        users.clear();
        for (int seat = 1; seat <= 3; seat++) {
            users.add(createUser("Player " + seat));
        }
        val game = bundles.create("Counted", users.getFirst(), practice);
        users.forEach(user -> lobby.join(game, user, Role.PLAYER));
        bundles.pace(game, pace, 60);
        for (int seat = 1; seat <= 3; seat++) {
            seats.take(game, seat, users.get(seat - 1));
        }
        bundles.playerCount(game, 3);
        sessions.start(game, TestEngines.start(3, 1L, new ScriptEvent(SCRIPT)));
        return game;
    }

    private void hourPasses(UUID game) {
        jdbc.sql("UPDATE journal_entry SET recorded_at = recorded_at - interval '1 hour' WHERE game_bundle_id = :game")
                .param("game", game)
                .update();
        jdbc.sql("UPDATE seat_holder SET since = since - interval '1 hour', until = until - interval '1 hour' WHERE game_bundle_id = :game")
                .param("game", game)
                .update();
        sessions.evict(game);
    }

    private void submit(UUID game, int player) {
        val viewer = Viewer.player(player);
        assertInstanceOf(Accepted.class, sessions.submit(game, viewer, sessions.status(game, viewer).token(),
                codec.writeEvent(new SelectCharacterEvent(player, player == 1 ? SAUL_TIGH : LAURA_ROSLIN))));
    }

    private Statistics of(UUID user) {
        return (Statistics) codec.values().read(statistics.ofUser(user), Statistics.class);
    }

    private GamesPlayed regular(UUID user) {
        return of(user).objectives().get(KOBOL).regular();
    }

    private GamesPlayed site() {
        val site = (Statistics) codec.values().read(statistics.ofSite(), Statistics.class);
        return site.objectives().getOrDefault(KOBOL, new ObjectiveStatistics(0, null, null)).regular();
    }
}
