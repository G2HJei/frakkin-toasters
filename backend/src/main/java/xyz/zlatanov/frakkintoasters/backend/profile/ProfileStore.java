package xyz.zlatanov.frakkintoasters.backend.profile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievement;
import xyz.zlatanov.frakkintoasters.backend.achievement.AchievementStore;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * What each person chose for his page ({@code app_user.profile_customization}).
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ProfileStore {

    private final JdbcClient       jdbc;
    private final JournalCodec     codec;
    private final AchievementStore achievements;

    /**
     * A person as the users page lists him.
     *
     * @param rank         the tier of {@code CHAIN_OF_COMMAND} he came to, 0 before his first game
     * @param achievements the ones he shows, in his order
     */
    public record Listed(UUID id, String name, int rank, Character portrait, List<Shown> achievements) {
    }

    public record Shown(Achievement achievement, int tier) {
    }

    /**
     * @return nothing chosen where what is stored can't be read
     */
    public ProfileCustomization of(UUID userId) {
        return jdbc.sql("SELECT profile_customization::text FROM app_user WHERE id = :id")
                .param("id", userId)
                .query(String.class)
                .optional()
                .map(stored -> read(userId, stored))
                .orElse(ProfileCustomization.NONE);
    }

    /**
     * @return why it isn't saved, for him to read: what he can choose is what he unlocked
     */
    public Optional<String> customize(UUID userId, ProfileCustomization chosen) {
        val problem = chosen.problem(achievements.of(userId));
        if (problem.isEmpty()) {
            jdbc.sql("UPDATE app_user SET profile_customization = :chosen::jsonb WHERE id = :id")
                    .param("id", userId)
                    .param("chosen", JournalCodec.stringify(codec.values().write(chosen, ProfileCustomization.class)))
                    .update();
        }
        return problem;
    }

    /**
     * Every person by his name, no bot.
     */
    public List<Listed> list() {
        val tiers = achievements.tiers();
        return jdbc.sql("SELECT id, name, profile_customization::text AS chosen FROM app_user WHERE bot IS NULL ORDER BY lower(name), id")
                .query((row, ignored) -> {
                    val id = row.getObject("id", UUID.class);
                    return listed(id, row.getString("name"), read(id, row.getString("chosen")), tiers.getOrDefault(id, Map.of()));
                })
                .list();
    }

    private static Listed listed(UUID id, String name, ProfileCustomization chosen, Map<Achievement, Integer> tiers) {
        return new Listed(id, name, tiers.getOrDefault(Achievement.CHAIN_OF_COMMAND, 0), chosen.portrait(), chosen.achievements().stream()
                .filter(tiers::containsKey)
                .map(achievement -> new Shown(achievement, tiers.get(achievement)))
                .toList());
    }

    private ProfileCustomization read(UUID userId, String stored) {
        try {
            return (ProfileCustomization) codec.values().read(JournalCodec.parse(stored), ProfileCustomization.class);
        } catch (CodecException e) {
            log.error("The profile of user {} can't be read", userId, e);
            return ProfileCustomization.NONE;
        }
    }
}
