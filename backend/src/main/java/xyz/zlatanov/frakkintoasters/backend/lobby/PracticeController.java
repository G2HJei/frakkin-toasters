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
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

/**
 * A game against bots, started at once: the table opens on it.
 */
@RestController
@RequestMapping("/api/practice")
@RequiredArgsConstructor
public class PracticeController {

    private final Lobby lobby;

    // a preset or an objective left out is the default one
    public record Practice(int playerCount, ObjectiveCard objective, BotPreset preset) {
    }

    @PostMapping
    public Room practice(@AuthenticationPrincipal AppUserPrincipal user, @RequestBody Practice practice) {
        return lobby.practice(user.id(), practice.playerCount(), practice.objective(), practice.preset());
    }
}
