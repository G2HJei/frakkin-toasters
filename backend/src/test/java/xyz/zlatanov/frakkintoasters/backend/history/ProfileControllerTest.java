package xyz.zlatanov.frakkintoasters.backend.history;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication;
import xyz.zlatanov.frakkintoasters.backend.user.Users;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileControllerTest extends BackendTest {

    @Autowired
    MockMvc       mvc;
    @Autowired
    Users         users;
    @Autowired
    Lobby         lobby;
    @Autowired
    Seats         seats;
    @Autowired
    GameBundles   bundles;
    @Autowired
    GameSessions  sessions;
    @Autowired
    PlayerHistory history;

    @Test
    void anyoneLoggedInSeesAUsersNameJoinedAndFinishedGamesButNeverHisEmail() throws Exception {
        val email = "helo-" + UUID.randomUUID() + "@example.com";
        val name = "Helo " + UUID.randomUUID().toString().substring(0, 6);
        val helo = users.byEmail(email, name).id();
        val game = lobby.host(helo, "Caprica").id();
        lobby.join(game, createUser("Athena"), Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        lobby.start(game, helo);
        lobby.vote(game, helo, VoteKind.ABANDON, 0);
        val viewer = new AppUserAuthentication(createUser("Agathon"));

        val body = mvc.perform(get("/api/users/" + helo).with(authentication(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.createdAt").value(users.find(helo).orElseThrow().createdAt().toString()))
                .andExpect(jsonPath("$.ongoing.length()").value(0))
                .andExpect(jsonPath("$.games.length()").value(1))
                .andExpect(jsonPath("$.games[0].id").value(game.toString()))
                .andExpect(jsonPath("$.games[0].endReason").value("ABANDONED"))
                .andExpect(jsonPath("$.games[0].playerNumber").value(1))
                .andExpect(jsonPath("$.games[0].heldToTheEnd").value(true))
                .andReturn().getResponse().getContentAsString();

        assertFalse(body.contains(email));
        mvc.perform(get("/api/users/" + UUID.randomUUID()).with(authentication(viewer))).andExpect(status().isNotFound());
        mvc.perform(get("/api/users/" + helo)).andExpect(status().isUnauthorized());
    }

    // The characters are public at the table; who is a Cylon and who wins are written only once the game is won.
    @Test
    void aRunningGameShowsTheCharacterHisSeatPlaysAndNothingHidden() throws Exception {
        val adama = createUser("Adama");
        val game = lobby.host(adama, "Running").id();
        lobby.join(game, createUser("Roslin"), Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        // what the lobby's start does, with the scripted game, whose characters are picked
        for (val player : lobby.room(game).players()) {
            seats.take(game, player.playerNumber(), player.userId());
        }
        bundles.playerCount(game, 3);
        sessions.start(game, ScriptedTurns.play());
        val viewer = new AppUserAuthentication(createUser("Dualla"));

        mvc.perform(get("/api/users/" + adama).with(authentication(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ongoing.length()").value(1))
                .andExpect(jsonPath("$.ongoing[0].id").value(game.toString()))
                .andExpect(jsonPath("$.ongoing[0].playerNumber").value(1))
                .andExpect(jsonPath("$.ongoing[0].cylon").doesNotExist())
                .andExpect(jsonPath("$.games.length()").value(0));

        val characters = Set.of(Character.WILLIAM_ADAMA, Character.LAURA_ROSLIN, Character.KARA_STARBUCK_THRACE);
        assertTrue(characters.contains(history.ongoing(adama).getFirst().character()));
        assertEquals(0, jdbc.sql("""
                        SELECT count(*) FROM seat_result
                        WHERE game_bundle_id = :game AND (won IS NOT NULL OR cylon IS NOT NULL)""")
                .param("game", game)
                .query(Long.class)
                .single());
    }
}
