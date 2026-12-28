package xyz.zlatanov.frakkintoasters.backend.history;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.achievement.AchievementStore;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Standing;
import xyz.zlatanov.frakkintoasters.backend.history.PlayerHistory.FinishedGame;
import xyz.zlatanov.frakkintoasters.backend.history.PlayerHistory.OngoingGame;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileCustomization;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore.ListPage;
import xyz.zlatanov.frakkintoasters.backend.profile.Unlocks;
import xyz.zlatanov.frakkintoasters.backend.statistics.StatisticsStore;
import xyz.zlatanov.frakkintoasters.backend.user.AppUserAuthentication.AppUserPrincipal;
import xyz.zlatanov.frakkintoasters.backend.user.Users;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The users and a user's page, for anyone logged in: his name, what he chose for it, the games he plays and the finished ones he played, with
 * their statistics. What it shows of a game is public at its table, which anyone may watch: the characters, and once it was won, its results.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class ProfileController {

    static final int GAMES          = 200;
    static final int RESPONSE_GAMES = 10;

    private final Users            users;
    private final PlayerHistory    history;
    private final StatisticsStore  statistics;
    private final AchievementStore achievements;
    private final ProfileStore     profiles;

    /**
     * @param createdAt when he joined the site
     * @param ongoing   the running games he holds a seat of
     * @param games     the finished ones, the last first
     * @param averagePbemResponseSeconds over his last {@link #RESPONSE_GAMES} play-by-email games played to their end,
     *                                   none before the first
     * @param statistics what his finished games add up to ({@code Statistics})
     * @param achievements to himself all of them, to anyone else only the ones he earned
     * @param unlocks how much of it he may choose, to himself alone
     */
    public record Profile(UUID id, String name, Instant createdAt, List<OngoingGame> ongoing, List<FinishedGame> games,
                          Long averagePbemResponseSeconds, JsonNode statistics, List<Standing> achievements,
                          ProfileCustomization customization, Unlocks unlocks) {
    }

    @GetMapping
    public ListPage list(@RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "1") int page) {
        return profiles.list(search, page);
    }

    @GetMapping("/{id}")
    public Profile profile(@AuthenticationPrincipal AppUserPrincipal viewer, @PathVariable UUID id) {
        var user = users.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such user"));
        var mine = viewer.id().equals(id);
        var standings = achievements.of(id);
        return new Profile(user.id(), user.name(), user.createdAt(), history.ongoing(id), history.finished(id, GAMES),
                history.averageResponseSeconds(id, RESPONSE_GAMES).orElse(null), statistics.ofUser(id),
                standings.stream().filter(standing -> standing.tier() > 0 || mine).toList(),
                profiles.of(id), mine ? Unlocks.of(standings) : null);
    }
}
