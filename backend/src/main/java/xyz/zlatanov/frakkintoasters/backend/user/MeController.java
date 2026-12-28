package xyz.zlatanov.frakkintoasters.backend.user;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.game.PassSettings;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.notify.NotificationSettings;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSubscriptions;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileCustomization;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication.AppUserPrincipal;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final Users             users;
    private final PushSubscriptions apps;
    private final ProfileStore      profiles;

    public record MeUpdate(String name, JsonNode settings) {
    }

    /**
     * @param pushApps how many installed apps receive his pushes: the settings page turns them off from anywhere
     */
    public record Notifications(boolean sound, boolean push, boolean email, int pushApps) {
    }

    @GetMapping
    public AppUser me(@AuthenticationPrincipal AppUserPrincipal principal) {
        return users.find(principal.id()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @GetMapping("/auto-pass")
    public JsonNode autoPass(@AuthenticationPrincipal AppUserPrincipal principal) {
        return PassSettings.json(users.passDefaults(principal.id()));
    }

    /**
     * The defaults of the games joined from now on; the games he is in keep their own toggles.
     */
    @PutMapping("/auto-pass")
    public JsonNode autoPass(@AuthenticationPrincipal AppUserPrincipal principal, @RequestBody JsonNode modes) {
        final PassModes validated;
        try {
            validated = PassSettings.validatedDefaults(modes);
        } catch (CodecException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        return PassSettings.json(users.passDefaults(principal.id(), validated));
    }

    @GetMapping("/notifications")
    public Notifications notifications(@AuthenticationPrincipal AppUserPrincipal principal) {
        val settings = users.notifications(principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return new Notifications(settings.sound(), settings.push(), settings.email(), apps.of(principal.id()).size());
    }

    @PutMapping("/notifications")
    public Notifications notifications(@AuthenticationPrincipal AppUserPrincipal principal, @RequestBody JsonNode settings) {
        final NotificationSettings validated;
        try {
            validated = NotificationSettings.validated(settings);
        } catch (CodecException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        users.notifications(principal.id(), validated);
        return notifications(principal);
    }

    /**
     * What he chooses for his page, all of it at once: {@code GET /api/users/{id}} shows it.
     */
    @PutMapping("/profile")
    public ProfileCustomization profile(@AuthenticationPrincipal AppUserPrincipal principal, @RequestBody ProfileCustomization chosen) {
        profiles.customize(principal.id(), chosen).ifPresent(problem -> {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, problem);
        });
        return profiles.of(principal.id());
    }

    @PutMapping
    public AppUser update(@AuthenticationPrincipal AppUserPrincipal principal, @RequestBody MeUpdate update) {
        if (update.name() == null || update.name().isBlank() || update.name().length() > Users.MAX_NAME_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A name has 1 to 40 characters");
        }
        var settings = update.settings() == null || !update.settings().isObject()
                ? JsonNodeFactory.instance.objectNode()
                : update.settings();
        try {
            return users.update(principal.id(), update.name().strip(), settings);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Another user has that name");
        }
    }
}
