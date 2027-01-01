package xyz.zlatanov.frakkintoasters.backend.user;

import jakarta.servlet.http.Cookie;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AccessToken.TokenType;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.util.UriComponentsBuilder;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Through the whole security chain, without the dev profile, which refuses a real provider: only what Discord answers is
// made up, and the code it sends back names its user.
@SpringBootTest(properties = {"frakkin.login.discord.client-id=id", "frakkin.login.discord.client-secret=secret"})
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ProviderLoginTest.Discord.class})
class ProviderLoginTest {

    @TestConfiguration
    static class Discord {

        @Bean
        OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> tokens() {
            return request -> OAuth2AccessTokenResponse
                    .withToken(request.getAuthorizationExchange().getAuthorizationResponse().getCode())
                    .tokenType(TokenType.BEARER)
                    .expiresIn(60)
                    .build();
        }

        @Bean
        OAuth2UserService<OAuth2UserRequest, OAuth2User> discordUsers() {
            return request -> discordUser(request.getAccessToken().getTokenValue());
        }
    }

    @Autowired
    MockMvc                   mvc;
    @Autowired
    Users                     users;
    @Autowired
    JdbcClient                jdbc;
    @Autowired
    SecurityContextRepository contexts;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);

    @Test
    void aLinkedLoginLogsInTheUserWhoAskedWhateverItsEmail() throws Exception {
        val starbuck = logIn("starbuck");
        val id = me(starbuck);
        mvc.perform(post("/api/me/logins").cookie(starbuck).with(csrf())).andExpect(status().isNoContent());

        val linked = comeBack(starbuck, "code", "other-starbuck");

        assertEquals("/settings#logins", linked.getResponse().getRedirectedUrl());
        assertEquals(id, me(session(linked))); // he stays logged in as himself
        assertEquals(id, me(logIn("other-starbuck")));
        assertEquals(id, me(logIn("starbuck")));
        assertTrue(users.findByEmail(email("other-starbuck")).isEmpty());
    }

    // Without the ask it is the login of whoever has that email.
    @Test
    void aLoginThatNobodyAskedToLinkIsItsOwnUsers() throws Exception {
        val starbuck = logIn("starbuck");

        val kat = comeBack(starbuck, "code", "kat");

        assertEquals("/play", kat.getResponse().getRedirectedUrl());
        assertNotEquals(me(logIn("starbuck")), me(session(kat)));
    }

    // The user a login with another email made by mistake gives it up, once he can't miss it.
    @Test
    void aLoginOfAnotherUserIsLinkedOnlyWhileHeNeverPlayed() throws Exception {
        val mistake = UUID.fromString(me(logIn("mistake")));
        val player = UUID.fromString(me(logIn("player")));
        game(player);
        val observed = game(player);
        jdbc.sql("INSERT INTO participant (game_bundle_id, user_id) VALUES (:game, :user)")
                .param("game", observed).param("user", mistake).update();
        var starbuck = logIn("starbuck");
        val id = me(starbuck);

        mvc.perform(post("/api/me/logins").cookie(starbuck).with(csrf())).andExpect(status().isNoContent());
        val refused = comeBack(starbuck, "code", "player");
        starbuck = session(refused);
        assertEquals("/settings?error=taken#logins", refused.getResponse().getRedirectedUrl());
        assertEquals(id, me(starbuck));
        assertEquals(player.toString(), me(logIn("player")));

        mvc.perform(post("/api/me/logins").cookie(starbuck).with(csrf())).andExpect(status().isNoContent());
        assertEquals("/settings#logins", comeBack(starbuck, "code", "mistake").getResponse().getRedirectedUrl());
        assertEquals(id, me(logIn("mistake")));
        assertEquals(mistake, users.findByEmail(email("mistake")).orElseThrow().id()); // whom his email still logs in
    }

    @Test
    void aSeatOfAGameKeepsALoginToo() {
        val host = users.byEmail(email("host"), "Host " + suffix).id();
        val game = game(host);
        val seated = users.login("discord", "seated-" + suffix, email("seated"), "Seated " + suffix).id();
        val held = users.login("discord", "held-" + suffix, email("held"), "Held " + suffix).id();
        jdbc.sql("INSERT INTO participant (game_bundle_id, user_id, player_number) VALUES (:game, :user, 2)")
                .param("game", game).param("user", seated).update();
        jdbc.sql("INSERT INTO seat_holder (game_bundle_id, player_number, user_id, since) VALUES (:game, 3, :user, now())")
                .param("game", game).param("user", held).update();

        assertFalse(users.link(host, "discord", "seated-" + suffix));
        assertFalse(users.link(host, "discord", "held-" + suffix));
        assertTrue(users.link(seated, "discord", "seated-" + suffix)); // his own already
    }

    @Test
    void aRefusalAtTheProviderLeavesTheUserLoggedIn() throws Exception {
        val starbuck = logIn("starbuck");
        val id = me(starbuck);
        mvc.perform(post("/api/me/logins").cookie(starbuck).with(csrf())).andExpect(status().isNoContent());

        assertEquals("/settings?error=failed#logins",
                comeBack(starbuck, "error", "access_denied").getResponse().getRedirectedUrl());
        assertEquals(id, me(starbuck));
        // the ask went with it
        assertEquals("/login?error", comeBack(starbuck, "error", "access_denied").getResponse().getRedirectedUrl());
    }

    @Test
    void theSettingsNameTheProvidersThatLogTheUserIn() throws Exception {
        val starbuck = logIn("starbuck");
        users.link(UUID.fromString(me(starbuck)), "google", "google-" + suffix);

        val logins = mvc.perform(get("/api/me/logins").cookie(starbuck)).andReturn().getResponse().getContentAsString();

        assertEquals("[\"discord\",\"google\"]", logins);
        mvc.perform(get("/api/me/logins")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/me/logins").with(csrf())).andExpect(status().isUnauthorized());
    }

    // The next one at this browser may be someone else.
    @Test
    void anAskToLinkGoesAfterAWhile() throws Exception {
        val starbuck = users.byEmail(email("starbuck"), "Starbuck " + suffix).id();
        val request = new MockHttpServletRequest();
        val response = new MockHttpServletResponse();
        new ProviderLogin(users, contexts).linkNext(starbuck, request);

        new ProviderLogin(users, contexts, Clock.offset(Clock.systemUTC(), ProviderLogin.LINK_VALID.plus(Duration.ofSeconds(1))))
                .onAuthenticationSuccess(request, response, new OAuth2AuthenticationToken(
                        discordUser(suffix + ":kat"), AuthorityUtils.NO_AUTHORITIES, "discord"));

        assertEquals("/play", response.getRedirectedUrl());
        assertTrue(users.providers(starbuck).isEmpty());
        assertEquals(1, users.providers(users.findByEmail(email("kat")).orElseThrow().id()).size());
    }

    private static OAuth2User discordUser(String code) {
        val name = code.substring(code.indexOf(':') + 1);
        val suffix = code.substring(0, code.indexOf(':'));
        return new DefaultOAuth2User(AuthorityUtils.createAuthorityList("OAUTH2_USER"),
                Map.of("id", name + "-" + suffix, "email", name + "-" + suffix + "@example.com", "verified", true), "id");
    }

    private String email(String name) {
        return name + "-" + suffix + "@example.com";
    }

    private UUID game(UUID host) {
        val id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at)
                        VALUES (:id, 'Kobol', 'LOBBY', :host, now(), now())""")
                .param("id", id).param("host", host).update();
        return id;
    }

    private Cookie logIn(String name) throws Exception {
        val result = comeBack(null, "code", name);
        assertEquals("/play", result.getResponse().getRedirectedUrl());
        return session(result);
    }

    // To Discord and back, in the browser of the session: with a code for its user of that name, or with an error.
    private MvcResult comeBack(Cookie session, String answer, String value) throws Exception {
        val start = get("/oauth2/authorization/discord");
        val away = mvc.perform(session == null ? start : start.cookie(session)).andExpect(status().isFound()).andReturn();
        val state = UriComponentsBuilder.fromUri(URI.create(away.getResponse().getRedirectedUrl())).build()
                .getQueryParams().getFirst("state");
        return mvc.perform(get("/login/oauth2/code/discord")
                        .param(answer, answer.equals("code") ? suffix + ":" + value : value)
                        .param("state", URLDecoder.decode(state, StandardCharsets.UTF_8))
                        .cookie(session == null ? session(away) : session))
                .andExpect(status().isFound())
                .andReturn();
    }

    private String me(Cookie session) throws Exception {
        return JournalCodec.parse(mvc.perform(get("/api/me").cookie(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").stringValue();
    }

    private static Cookie session(MvcResult result) {
        return result.getResponse().getHeaders("Set-Cookie").stream()
                .filter(header -> header.startsWith("SESSION="))
                .map(header -> new Cookie("SESSION", header.substring("SESSION=".length(), header.indexOf(';'))))
                .reduce((first, second) -> second) // the browser keeps the last one
                .orElseThrow();
    }
}
