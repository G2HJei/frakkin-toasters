package xyz.zlatanov.frakkintoasters.backend.profile;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievement;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Award;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore.FileSummary;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore.ListPage;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore.Listed;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore.ShownAchievement;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication;
import xyz.zlatanov.frakkintoasters.backend.user.Users;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileStoreTest extends BackendTest {

    @Autowired
    MockMvc      mvc;
    @Autowired
    ProfileStore profiles;
    @Autowired
    Users        users;
    @Autowired
    JournalCodec codec;
    @Autowired
    Lobby        lobby;

    @Test
    void everyoneSeesWhatHeChoseAndOnlyHeWhatIsStillLocked() throws Exception {
        val adama = createUser("Adama");
        earned(adama, 20);

        choose(adama, """
                {"portrait":"CAVIL","achievements":["CAVIL","AARON_DORAL"],"statistics":[],"timeZone":"Europe/Sofia","bio":" So say\\nwe all "}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("So say we all"));

        mvc.perform(get("/api/users/" + adama).with(authentication(new AppUserAuthentication(createUser("Roslin")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customization.portrait").value("CAVIL"))
                .andExpect(jsonPath("$.customization.achievements[1]").value("AARON_DORAL"))
                .andExpect(jsonPath("$.customization.timeZone").value("Europe/Sofia"))
                .andExpect(jsonPath("$.customization.bio").value("So say we all"))
                .andExpect(jsonPath("$.unlocks").isEmpty());
        mvc.perform(get("/api/users/" + adama).with(authentication(new AppUserAuthentication(adama))))
                .andExpect(jsonPath("$.unlocks.achievements.open").value(2))
                .andExpect(jsonPath("$.unlocks.achievements.nextAt").value(30))
                .andExpect(jsonPath("$.unlocks.statistics.open").value(0));
    }

    @Test
    void whatIsRefusedChangesNothing() throws Exception {
        val adama = createUser("Adama");
        earned(adama, 10);
        choose(adama, "{\"portrait\":\"AARON_DORAL\"}").andExpect(status().isOk());

        choose(adama, "{\"portrait\":\"WILLIAM_ADAMA\"}").andExpect(status().isBadRequest());
        choose(adama, "{\"statistics\":[\"GAMES_WON\"]}").andExpect(status().isBadRequest());
        choose(adama, "{\"statistics\":[\"NO_SUCH\"]}").andExpect(status().isBadRequest());
        choose(adama, "{\"achievements\":[null]}").andExpect(status().isBadRequest());

        assertEquals(Character.AARON_DORAL, profiles.of(adama).portrait());
    }

    @Test
    void theUsersPageListsEachWithHisRankPortraitAndShownAchievements() throws Exception {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        earned(adama, 10);
        choose(adama, "{\"portrait\":\"AARON_DORAL\",\"achievements\":[\"CAVIL\"]}").andExpect(status().isOk());

        assertEquals(new Listed(adama, name(adama), 1, Character.AARON_DORAL, List.of(new ShownAchievement(Achievement.CAVIL, 1))), listed(adama));
        assertEquals(new Listed(roslin, name(roslin), 0, null, List.of()), listed(roslin));
    }

    @Test
    void aLobbyShowsTheFileOfEachPersonThereSeatedOrNot() throws Exception {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val dualla = createUser("Dualla");
        earned(adama, 10);
        choose(adama, "{\"portrait\":\"AARON_DORAL\",\"achievements\":[\"CAVIL\"],\"bio\":\"So say we all\"}").andExpect(status().isOk());
        earned(dualla, 1);
        val game = lobby.host(adama, "Files").id();
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, dualla, Role.OBSERVER);

        // none of the bot
        assertEquals(Map.of(
                adama, new FileSummary(1, Character.AARON_DORAL, "So say we all", List.of(new ShownAchievement(Achievement.CAVIL, 1))),
                roslin, new FileSummary(0, null, null, List.of()),
                dualla, new FileSummary(1, null, null, List.of())), lobby.addBot(game, adama, BotPreset.STEADY, 3).files());
    }

    @Test
    void aSearchFindsPartOfANameWhateverItsCase() {
        val tag = UUID.randomUUID().toString().substring(0, 8);
        val gaeta = createUser("Gaeta %_" + tag);
        createUser("Dualla " + tag);

        // "%" and "_" are a name's characters like any other
        assertEquals(List.of(gaeta), ids(profiles.list(" %_" + tag.toUpperCase() + " ", 1)));
        assertEquals(new ListPage(List.of(), 0, 1, 1), profiles.list("nobody " + tag, 1));
    }

    @Test
    void theListComesInPagesByName() throws Exception {
        val tag = UUID.randomUUID().toString().substring(0, 8);
        val pilots = IntStream.rangeClosed(1, ProfileStore.PAGE_SIZE + 1)
                .mapToObj(number -> createUser((number % 2 == 0 ? "PILOT " : "pilot ") + tag + " %02d".formatted(number)))
                .toList();

        val first = profiles.list(tag, 1);
        assertEquals(pilots.subList(0, ProfileStore.PAGE_SIZE), ids(first));
        assertEquals(List.of(ProfileStore.PAGE_SIZE + 1, 1, 2), List.of(first.total(), first.page(), first.pages()));
        val last = profiles.list(tag, 2);
        assertEquals(List.of(pilots.getLast()), ids(last));

        // a page there isn't
        assertEquals(last, profiles.list(tag, Integer.MAX_VALUE));
        assertEquals(first, profiles.list(tag, 0));
        mvc.perform(get("/api/users").param("search", tag).param("page", "2")
                        .with(authentication(new AppUserAuthentication(pilots.getFirst()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users.length()").value(1))
                .andExpect(jsonPath("$.total").value(ProfileStore.PAGE_SIZE + 1))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.pages").value(2));
    }

    @Test
    void aProfileThatCantBeReadIsAnEmptyOne() {
        val adama = createUser("Adama");
        jdbc.sql("UPDATE app_user SET profile_customization = '{\"gone\": 1}' WHERE id = :id").param("id", adama).update();

        assertEquals(ProfileCustomization.NONE, profiles.of(adama));
        assertEquals(new Listed(adama, name(adama), 0, null, List.of()), listed(adama));
    }

    private String name(UUID user) {
        return users.find(user).orElseThrow().name();
    }

    private Listed listed(UUID user) {
        return profiles.list(name(user), 1).users().getFirst();
    }

    private static List<UUID> ids(ListPage page) {
        return page.users().stream().map(Listed::id).toList();
    }

    private ResultActions choose(UUID user, String chosen) throws Exception {
        return mvc.perform(put("/api/me/profile").with(authentication(new AppUserAuthentication(user))).with(csrf())
                .contentType(APPLICATION_JSON).content(chosen));
    }

    // the first ones of the enum: the rank, then characters
    private void earned(UUID user, int count) {
        val awards = new ArrayList<>(Arrays.stream(Achievement.values()).limit(count)
                .map(achievement -> new Award(achievement, 1, UUID.randomUUID(), Instant.now())).toList());
        jdbc.sql("UPDATE app_user SET achievements = :achievements::jsonb WHERE id = :id")
                .param("id", user)
                .param("achievements", JournalCodec.stringify(codec.values().write(new Achievements(awards, Set.of()), Achievements.class)))
                .update();
    }
}
