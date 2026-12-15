package xyz.zlatanov.frakkintoasters.backend.user;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.MockMvc;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.PassSettings;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LoginTest extends BackendTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    Users   users;

    @Test
    void aFirstLoginCreatesTheUserAndALaterOneFindsHim() {
        val subject = UUID.randomUUID().toString();
        val email = "starbuck-" + subject + "@example.com";
        val starbuck = "Starbuck " + subject.substring(0, 6);

        val first = users.login("google", subject, email, starbuck);
        val second = users.login("google", subject, email, "Apollo " + subject.substring(0, 6));

        assertEquals(first, second);
        assertEquals(starbuck, second.name());
        assertEquals(email, second.email());
        assertEquals(1, jdbc.sql("SELECT count(*) FROM user_identity WHERE subject = :subject")
                .param("subject", subject).query(Integer.class).single());
        assertNotEquals(first.id(), users.login("discord", subject, null, starbuck).id()); // another provider's subject
    }

    // a name is one user's
    @Test
    void aNewUserWhoseNameIsTakenGetsAFreeOne() {
        val suffix = UUID.randomUUID().toString().substring(0, 6);
        val kat = "Kat " + suffix;
        val longName = "L".repeat(Users.MAX_NAME_LENGTH - 7) + " " + suffix;

        assertEquals(kat, users.login("google", "g-" + suffix, null, kat).name());
        assertEquals(kat + " 2", users.login("discord", "d-" + suffix, null, kat).name());
        assertEquals(kat + " 3", users.byEmail("kat-" + suffix + "@example.com", kat).name());
        // whatever its case
        assertEquals("KAT " + suffix + " 4", users.login("google", "g-kat-" + suffix, null, "KAT " + suffix).name());
        assertEquals(longName, users.login("google", "g-long-" + suffix, null, longName).name());
        assertEquals(longName.substring(0, Users.MAX_NAME_LENGTH - 2) + " 2",
                users.login("discord", "d-long-" + suffix, null, longName).name());
    }

    @Test
    void theSameEmailIsOneUserWhicheverWayHeLogsIn() {
        val suffix = UUID.randomUUID().toString();
        val email = "Kara-" + suffix + "@Example.com";

        val google = users.login("google", "g-" + suffix, email, "Starbuck");
        val discord = users.login("discord", "d-" + suffix, email.toUpperCase(), "Kara");

        assertEquals(google.id(), discord.id());
        assertEquals(email.toLowerCase(), google.email());
        assertEquals(google.id(), users.byEmail(email, "Pilot").id());
        assertEquals(2, jdbc.sql("SELECT count(*) FROM user_identity WHERE user_id = :id")
                .param("id", google.id()).query(Integer.class).single());
        // a later email at the provider leaves the account as it is
        assertEquals(email.toLowerCase(), users.login("google", "g-" + suffix, "other-" + email, "Starbuck").email());
    }

    @Test
    void onlyAnEmailTheProviderVerifiedCounts() {
        assertEquals(Optional.of("kara@example.com"),
                LoginProviders.verifiedEmail("google", Map.of("email", "kara@example.com", "email_verified", true)));
        assertEquals(Optional.of("kara@example.com"),
                LoginProviders.verifiedEmail("discord", Map.of("email", "kara@example.com", "verified", true)));
        assertEquals(Optional.empty(),
                LoginProviders.verifiedEmail("google", Map.of("email", "kara@example.com", "email_verified", false)));
        assertEquals(Optional.empty(),
                LoginProviders.verifiedEmail("discord", Map.of("email", "kara@example.com", "verified", false)));
        assertEquals(Optional.empty(), LoginProviders.verifiedEmail("discord", Map.of("verified", true)));
        // Google's verified flag belongs to Google
        assertEquals(Optional.empty(),
                LoginProviders.verifiedEmail("discord", Map.of("email", "kara@example.com", "email_verified", true)));
    }

    @Test
    void theApiRefusesACallerWhoIsNotLoggedIn() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/games")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/ws/games/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/login/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devLogin").value(true))
                .andExpect(jsonPath("$.email").value(true)); // the dev profile's codes go to the log
    }

    @Test
    void theDevLoginLogsInByNameAndKeepsTheSession() throws Exception {
        val name = "Helo " + UUID.randomUUID().toString().substring(0, 6);
        val session = login(name);

        val me = mvc.perform(get("/api/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name))
                .andReturn().getResponse().getContentAsString();
        val again = login(name);
        mvc.perform(get("/api/me").cookie(again))
                .andExpect(jsonPath("$.id").value(JournalCodec.parse(me).get("id").stringValue()));
    }

    @Test
    void aUserChangesHisNameAndSettings() throws Exception {
        val suffix = UUID.randomUUID().toString().substring(0, 6);
        val session = login("Athena " + suffix);

        mvc.perform(put("/api/me").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"name\":\"Boomer " + suffix + "\",\"settings\":{\"theme\":\"dark\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Boomer " + suffix))
                .andExpect(jsonPath("$.settings.theme").value("dark"));
        mvc.perform(put("/api/me").cookie(session).with(csrf()).contentType(APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    // A name is one user's whatever its case: a rename to another user's is refused and changes nothing, one of his own
    // name's case is his.
    @Test
    void aUserCantTakeAnotherUsersName() throws Exception {
        val suffix = UUID.randomUUID().toString().substring(0, 6);
        val athena = "Athena " + suffix;
        login("Boomer " + suffix);
        val session = login(athena);

        for (val taken : List.of("Boomer " + suffix, " boomer " + suffix.toUpperCase() + " ")) {
            mvc.perform(put("/api/me").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                            .content("{\"name\":\"" + taken + "\",\"settings\":{\"theme\":\"dark\"}}"))
                    .andExpect(status().isConflict())
                    .andExpect(status().reason("Another user has that name"));
        }
        mvc.perform(get("/api/me").cookie(session))
                .andExpect(jsonPath("$.name").value(athena))
                .andExpect(jsonPath("$.settings.theme").doesNotExist());
        mvc.perform(put("/api/me").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"name\":\"" + athena.toUpperCase() + "\",\"settings\":{\"theme\":\"dark\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(athena.toUpperCase()));
    }

    // A new user starts with the recommended defaults. They hold only the catalog's toggles, each passing for good; one
    // that asks is no entry.
    @Test
    void aUserSetsHisAutoPassDefaults() throws Exception {
        val session = login("Gaeta " + UUID.randomUUID().toString().substring(0, 6));

        mvc.perform(get("/api/me/auto-pass").cookie(session)).andExpect(status().isOk())
                .andExpect(content().json(PassSettings.write(PassModes.RECOMMENDED), true));
        mvc.perform(put("/api/me/auto-pass").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"SkillCardType:STRATEGIC_PLANNING\":\"PASS\",\"CharacterAbility:RECON\":\"ASK\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"SkillCardType:STRATEGIC_PLANNING\":\"PASS\"}", true));
        mvc.perform(get("/api/me/auto-pass").cookie(session))
                .andExpect(content().json("{\"SkillCardType:STRATEGIC_PLANNING\":\"PASS\"}", true));
        mvc.perform(put("/api/me/auto-pass").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"SkillCardType:EXECUTIVE_ORDER\":\"PASS\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/me/auto-pass").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"SkillCardType:STRATEGIC_PLANNING\":\"ALWAYS\"}"))
                .andExpect(status().isBadRequest());
        // a "Pass once" is for a game, and the cards into a skill check pass for one check at a time, never for good
        mvc.perform(put("/api/me/auto-pass").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"SkillCardType:STRATEGIC_PLANNING\":\"PASS_ONCE\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/me/auto-pass").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"CardsIntoSkillCheck\":\"PASS\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/me/auto-pass").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"CardsIntoSkillCheck\":\"PASS_ONCE\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/me/auto-pass").cookie(session))
                .andExpect(content().json("{\"SkillCardType:STRATEGIC_PLANNING\":\"PASS\"}", true));
    }

    @Test
    void theUsersAreListedByNameWhateverItsCase() throws Exception {
        val suffix = UUID.randomUUID().toString().substring(0, 6);
        val session = login("Zarek " + suffix);
        login("adama " + suffix);

        val users = JournalCodec.parse(mvc.perform(get("/api/users").cookie(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        val names = new ArrayList<String>();
        for (int i = 0; i < users.size(); i++) {
            names.add(users.get(i).get("name").stringValue());
        }

        // by bytes "Zarek" would come first
        assertTrue(names.indexOf("adama " + suffix) >= 0);
        assertTrue(names.indexOf("adama " + suffix) < names.indexOf("Zarek " + suffix));
    }

    @Test
    void restCallsNeedTheCsrfToken() throws Exception {
        mvc.perform(post("/api/dev/login").contentType(APPLICATION_JSON).content("{\"name\":\"Gaeta\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void theDevLoginCantBeOnWithARealProvider() {
        val providers = new LoginProviders(new LoginProviders.Client("id", "secret"), null);

        assertThrows(IllegalStateException.class, () -> new DevLoginController(users, null, providers));
    }

    @Test
    void theDevLoginCantBeOnWithAMailServer() {
        assertThrows(IllegalStateException.class, () -> new DevLoginMail("smtp.example.com"));
    }

    // Spring Session finds the session by its SESSION cookie.
    private Cookie login(String name) throws Exception {
        val result = mvc.perform(post("/api/dev/login").with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        val session = result.getResponse().getHeaders("Set-Cookie").stream()
                .filter(header -> header.startsWith("SESSION="))
                .map(header -> header.substring("SESSION=".length(), header.indexOf(';')))
                .findFirst()
                .orElseThrow();
        return new Cookie("SESSION", session);
    }
}
