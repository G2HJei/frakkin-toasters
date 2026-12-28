package xyz.zlatanov.frakkintoasters.backend.profile;

import lombok.val;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievement;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Standing;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a person chose for his page, as {@code app_user.profile_customization} stores it.
 *
 * @param portrait     none for his initial
 * @param achievements the ones he shows, in his order
 * @param statistics   the ones he shows, in his order
 * @param timeZone     an IANA id, none where he doesn't tell it
 */
public record ProfileCustomization(Character portrait, List<Achievement> achievements, List<ProfileStatistic> statistics,
                                   String timeZone, String bio) {

    public static final ProfileCustomization NONE = new ProfileCustomization(null, null, null, null, null);

    static final int MAX_BIO_LENGTH = 64;

    public ProfileCustomization {
        achievements = achievements == null ? List.of() : List.copyOf(achievements);
        statistics = statistics == null ? List.of() : List.copyOf(statistics);
        timeZone = timeZone == null || timeZone.isBlank() ? null : timeZone;
        // a single line, whoever sends it
        bio = bio == null || bio.isBlank() ? null : bio.strip().replaceAll("\\s+", " ");
    }

    /**
     * @param standings his, of every achievement
     * @return why he can't have it, for him to read
     */
    public Optional<String> problem(List<Standing> standings) {
        val earned = standings.stream().filter(standing -> standing.tier() > 0).map(Standing::achievement).collect(Collectors.toSet());
        val unlocks = Unlocks.of(standings);
        if (portrait != null && !earned.contains(Achievement.of(portrait))) {
            return Optional.of("That portrait is still locked");
        }
        if (!earned.containsAll(achievements)) {
            return Optional.of("You can only show achievements you unlocked");
        }
        if (repeats(achievements) || repeats(statistics)) {
            return Optional.of("Each can be shown only once");
        }
        if (achievements.size() > unlocks.achievements().open()) {
            return Optional.of("More achievements than your %d open slots".formatted(unlocks.achievements().open()));
        }
        if (statistics.size() > unlocks.statistics().open()) {
            return Optional.of("More statistics than your %d open slots".formatted(unlocks.statistics().open()));
        }
        if (timeZone != null && !ZoneId.getAvailableZoneIds().contains(timeZone)) {
            return Optional.of("Unknown time zone");
        }
        return bio != null && bio.length() > MAX_BIO_LENGTH
                ? Optional.of("A bio has at most %d characters".formatted(MAX_BIO_LENGTH))
                : Optional.empty();
    }

    private static boolean repeats(List<?> chosen) {
        final Set<Object> once = new HashSet<>(chosen);
        return once.size() < chosen.size();
    }
}
