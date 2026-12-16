package xyz.zlatanov.frakkintoasters.backend.notify;

import jakarta.servlet.http.Cookie;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.user.Users;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationSettingsTest extends BackendTest {

    private static final NotificationSettings DEFAULTS = new NotificationSettings(true, false, true);

    @Autowired
    MockMvc mvc;
    @Autowired
    Users   users;

    // the sound and the email on, the push off until an app turns it on
    @Test
    void everyUserStartsWithTheDefaults() {
        val suffix = UUID.randomUUID().toString();

        assertEquals(DEFAULTS, users.notifications(users.byEmail(suffix + "@example.com", "Dee").id()).orElseThrow());
        assertEquals(DEFAULTS, users.notifications(users.login("google", suffix, null, "Dee").id()).orElseThrow());
    }

    @Test
    void aUserSetsAllThreeAtOnce() throws Exception {
        val session = login();
        mvc.perform(get("/api/me/notifications").cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sound").value(true))
                .andExpect(jsonPath("$.push").value(false))
                .andExpect(jsonPath("$.email").value(true));

        mvc.perform(put("/api/me/notifications").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"sound\":false,\"push\":true,\"email\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.push").value(true));
        for (val incomplete : List.of("{\"sound\":true,\"push\":true}", "{\"sound\":\"OFF\",\"push\":true,\"email\":true}",
                "{\"sound\":null,\"push\":true,\"email\":true}", "[]", "null")) {
            mvc.perform(put("/api/me/notifications").cookie(session).with(csrf()).contentType(APPLICATION_JSON)
                    .content(incomplete)).andExpect(status().isBadRequest());
        }

        mvc.perform(get("/api/me/notifications").cookie(session))
                .andExpect(jsonPath("$.sound").value(false))
                .andExpect(jsonPath("$.push").value(true))
                .andExpect(jsonPath("$.email").value(false));
        mvc.perform(get("/api/me/notifications")).andExpect(status().isUnauthorized());
    }

    private Cookie login() throws Exception {
        val name = "Dee " + UUID.randomUUID().toString().substring(0, 6);
        return mvc.perform(post("/api/dev/login").with(csrf()).contentType(APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
    }
}
