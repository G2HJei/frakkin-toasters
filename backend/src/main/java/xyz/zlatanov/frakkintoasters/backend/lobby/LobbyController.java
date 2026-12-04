package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Games;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Room;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication.AppUserPrincipal;

/**
 * The list of games and hosting a new one. Everything from a game's lobby on goes over its socket
 * ({@code GameSocketHandler}).
 */
@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
public class LobbyController {

    private final Lobby lobby;

    public record Host(String name) {
    }

    @GetMapping
    public Games games(@AuthenticationPrincipal AppUserPrincipal user) {
        return lobby.games(user.id());
    }

    @PostMapping
    public Room host(@AuthenticationPrincipal AppUserPrincipal user, @RequestBody Host host) {
        return lobby.host(user.id(), host.name());
    }
}
