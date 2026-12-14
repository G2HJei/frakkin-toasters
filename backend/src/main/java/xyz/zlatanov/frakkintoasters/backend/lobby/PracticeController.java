package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Room;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication.AppUserPrincipal;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;

/**
 * A lobby of the user and two bots: the lobby's page opens on it.
 */
@RestController
@RequestMapping("/api/practice")
@RequiredArgsConstructor
public class PracticeController {

    private final Lobby lobby;

    // the name the user gave it, taken as hosting takes it; a preset left out is the default one
    public record Practice(String name, BotPreset preset) {
    }

    @PostMapping
    public Room practice(@AuthenticationPrincipal AppUserPrincipal user, @RequestBody Practice practice) {
        return lobby.practice(user.id(), practice.name(), practice.preset());
    }
}
