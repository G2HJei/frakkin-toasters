package xyz.zlatanov.frakkintoasters.backend.achievement;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.achievement.AchievementStore.Unlocked;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Award;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Standing;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveLoyaltyCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static xyz.zlatanov.frakkintoasters.backend.achievement.Achievement.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DAMAGE_GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

/**
 * Games of three that ask player 1 once and end with a win of the Cylons, whose only one is player 3, never revealed.
 */
class AchievementStoreTest extends BackendTest {

    @Autowired
    MockMvc          mvc;
    @Autowired
    GameBundles      bundles;
    @Autowired
    GameSessions     sessions;
    @Autowired
    JournalCodec     codec;
    @Autowired
    Lobby            lobby;
    @Autowired
    Seats            seats;
    @Autowired
    AchievementStore achievements;

    private final List<UUID> users = new ArrayList<>();

    @Test
    void theEndOfAGameAwardsWhoHeldASeatThen() {
        val game = start(false);
        assertEquals(List.of(), lobby.room(game).achievements(), "the game goes on");
        lobby.kick(game, users.getFirst(), users.get(1), false);
        val taker = createUser("Dualla");
        lobby.join(game, taker, Role.OBSERVER);
        lobby.takeSeat(game, taker, 2);
        finish(game);

        assertEquals(List.of(new Unlocked(1, CHAIN_OF_COMMAND, 1), new Unlocked(1, Achievement.WILLIAM_ADAMA, 1),
                new Unlocked(2, CHAIN_OF_COMMAND, 1), new Unlocked(2, Achievement.LAURA_ROSLIN, 1),
                new Unlocked(3, CHAIN_OF_COMMAND, 1), new Unlocked(3, Achievement.KARA_STARBUCK_THRACE, 1),
                new Unlocked(3, FRAKKIN_TOASTER, 1), new Unlocked(3, PASSED_EVERY_TEST, 1)), lobby.room(game).achievements());
        assertEquals(List.of(), unlocked(users.get(1)), "he left before the end");
        assertEquals(List.of(CHAIN_OF_COMMAND, Achievement.LAURA_ROSLIN), unlocked(taker));
        val ended = bundles.find(game).orElseThrow().endedAt();
        assertTrue(Duration.between(achievements.of(taker).getFirst().at(), ended).abs().toSeconds() < 5);
    }

    @Test
    void aSecondGameShowsOnlyWhatItEarned() {
        finish(start(false));
        val first = List.copyOf(users);
        val second = start(false, first);
        finish(second);

        assertEquals(List.of(), lobby.room(second).achievements());
        assertEquals(2, achievements.of(first.getFirst()).getFirst().count());
        val third = start(false, first);
        finish(third);
        assertTrue(lobby.room(third).achievements().contains(new Unlocked(1, CHAIN_OF_COMMAND, 2)));
    }

    // as those of the games that ended before there were achievements
    @Test
    void whatHisStatisticsCountAlreadyUnlocksWithTheNextGameHeCompletes() {
        finish(start(false));
        val players = List.copyOf(users);
        jdbc.sql("UPDATE app_user SET achievements = '{}' WHERE id = :id").param("id", players.get(2)).update();
        assertEquals(List.of(), unlocked(players.get(2)));
        val next = start(false, players);
        finish(next);

        assertTrue(lobby.room(next).achievements().containsAll(List.of(new Unlocked(3, FRAKKIN_TOASTER, 1),
                new Unlocked(3, Achievement.KARA_STARBUCK_THRACE, 1))));
    }

    @Test
    void aPracticeGameEarnsWhatAnyGameDoesAndFreshNugget() {
        val game = start(true);
        finish(game);

        assertEquals(List.of(CHAIN_OF_COMMAND, Achievement.WILLIAM_ADAMA, FRESH_NUGGET), unlocked(users.getFirst()));
    }

    @Test
    void someoneElseSeesOnlyTheUnlockedOnes() throws Exception {
        finish(start(false));
        val owner = users.getFirst();
        val path = get("/api/users/" + owner);

        mvc.perform(path.with(authentication(new AppUserAuthentication(owner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.achievements.length()").value(Achievement.values().length))
                .andExpect(jsonPath("$.achievements[0].achievement").value("CHAIN_OF_COMMAND"))
                .andExpect(jsonPath("$.achievements[0].count").value(1));
        mvc.perform(get("/api/users/" + owner).with(authentication(new AppUserAuthentication(createUser("Agathon")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.achievements.length()").value(2))
                .andExpect(jsonPath("$.achievements[*].tier").value(everyItem(greaterThan(0))));
    }

    @Test
    void aLobbyTellsTheRankOfEachPersonThereWhoHasOne() {
        val captain = createUser("Thrace");
        val ensign = createUser("Dualla");
        ranked(captain, 3);
        ranked(ensign, 1);
        val game = lobby.host(captain, "Ranked").id();
        lobby.join(game, createUser("Baltar"), Role.PLAYER);
        lobby.join(game, ensign, Role.OBSERVER);

        assertEquals(Map.of(captain, 3, ensign, 1), lobby.addBot(game, captain, BotPreset.STEADY, 3).ranks());
    }

    @Test
    void achievementsThatCantBeReadDontKeepAGameFromEnding() {
        val game = start(false);
        jdbc.sql("UPDATE app_user SET achievements = '{\"gone\": 1}' WHERE id = :id").param("id", users.getFirst()).update();
        finish(game);

        assertEquals(GameStatus.FINISHED, bundles.find(game).orElseThrow().status());
        assertEquals(List.of(), achievements.of(users.getFirst()));
        assertTrue(lobby.room(game).achievements().stream().noneMatch(unlocked -> unlocked.playerNumber() == 1));
        assertEquals(Map.of(), lobby.host(users.getFirst(), "Unread").ranks());
        assertFalse(unlocked(users.get(2)).isEmpty());
    }

    private void ranked(UUID user, int rank) {
        val awards = IntStream.rangeClosed(1, rank).mapToObj(tier -> new Award(CHAIN_OF_COMMAND, tier, UUID.randomUUID(), Instant.now())).toList();
        jdbc.sql("UPDATE app_user SET achievements = :achievements::jsonb WHERE id = :id")
                .param("id", user)
                .param("achievements", JournalCodec.stringify(codec.values().write(new Achievements(awards, Set.of()), Achievements.class)))
                .update();
    }

    private UUID start(boolean practice) {
        return start(practice, List.of(createUser("Player 1"), createUser("Player 2"), createUser("Player 3")));
    }

    // what the lobby's start does, with the script
    private UUID start(boolean practice, List<UUID> players) {
        users.clear();
        users.addAll(players);
        val game = bundles.create("Awarded", users.getFirst(), practice);
        users.forEach(user -> lobby.join(game, user, Role.PLAYER));
        for (int seat = 1; seat <= 3; seat++) {
            seats.take(game, seat, users.get(seat - 1));
        }
        bundles.playerCount(game, 3);
        sessions.start(game, TestEngines.start(3, 1L, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)),
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(new CylonsWinEvent())))));
        return game;
    }

    private void finish(UUID game) {
        // or the last entries were stored in the second the seats were taken
        jdbc.sql("UPDATE journal_entry SET recorded_at = recorded_at - interval '1 hour' WHERE game_bundle_id = :game")
                .param("game", game).update();
        jdbc.sql("UPDATE seat_holder SET since = since - interval '1 hour', until = until - interval '1 hour' WHERE game_bundle_id = :game")
                .param("game", game).update();
        sessions.evict(game);
        val viewer = Viewer.player(1);
        assertInstanceOf(Accepted.class, sessions.submit(game, viewer, sessions.status(game, viewer).token(),
                codec.writeEvent(new NoOpEvent(1))));
    }

    private List<Achievement> unlocked(UUID user) {
        return achievements.of(user).stream().filter(standing -> standing.tier() > 0).map(Standing::achievement).toList();
    }
}
