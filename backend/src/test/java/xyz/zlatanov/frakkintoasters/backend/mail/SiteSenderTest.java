package xyz.zlatanov.frakkintoasters.backend.mail;

import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SiteSenderTest {

    @Test
    void everyMailComesFromTheSitesName() {
        for (val mailFrom : List.of("login@example.com", "<login@example.com>", "Frakkin Toasters <login@example.com>",
                "\"The Login\" <login@example.com>")) {
            assertEquals("Frakkin Toasters <login@example.com>", SiteSender.of(mailFrom));
        }
    }

    // the server says so at its start, not at the first mail
    @Test
    void theSettingHasToBeAnAddress() {
        for (val mailFrom : List.of("", "Frakkin Toasters", "login@")) {
            assertThrows(IllegalStateException.class, () -> SiteSender.of(mailFrom));
        }
    }
}
