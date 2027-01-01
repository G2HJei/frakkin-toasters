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
import java.util.stream.Collectors;

/**
 * What each person chose for his page ({@code app_user.profile_customization}).
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ProfileStore {

    public static final int PAGE_SIZE = 24;

    // a search is part of the name, whatever its case; an empty one is part of every name
    private static final String FOUND = "FROM app_user WHERE bot IS NULL AND strpos(lower(name), lower(:search)) > 0";

    private final JdbcClient       jdbc;
    private final JournalCodec     codec;
    private final AchievementStore achievements;

    /**
     * A person as the users page lists him.
     *
     * @param rank         the tier of {@code CHAIN_OF_COMMAND} he came to, 0 before his first game
     * @param achievements the ones he shows, in his order
     */
    public record Listed(UUID id, String name, int rank, Character portrait, List<ShownAchievement> achievements) {
    }

    public record ShownAchievement(Achievement achievement, int tier) {
    }

    /**
     * What a lobby shows of a person's page.
     *
     * @param rank         the tier of {@code CHAIN_OF_COMMAND} he came to, 0 before his first game
     * @param achievements the ones he shows, in his order
     */
    public record FileSummary(int rank, Character portrait, String bio, List<ShownAchievement> achievements) {
    }

    /**
     * @param total how many the search finds, on all its pages
     * @param page  from 1
     * @param pages 1 at least, also when nobody is found
     */
    public record ListPage(List<Listed> users, int total, int page, int pages) {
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

    private record Person(UUID id, String name, String chosen) {
    }

    /**
     * The people the search finds, by their names, no bot.
     *
     * @param page the nearest one there is where there is no such page
     */
    public ListPage list(String search, int page) {
        val name = search.strip();
        val total = jdbc.sql("SELECT count(*) " + FOUND).param("search", name).query(Integer.class).single();
        val pages = Math.max(1, Math.ceilDiv(total, PAGE_SIZE));
        val shown = Math.clamp(page, 1, pages);
        val people = jdbc.sql("SELECT id, name, profile_customization::text AS chosen " + FOUND
                        + " ORDER BY lower(name), id LIMIT :size OFFSET :before")
                .param("search", name)
                .param("size", PAGE_SIZE)
                .param("before", (shown - 1) * PAGE_SIZE)
                .query(Person.class)
                .list();
        val tiers = achievements.tiers(people.stream().map(Person::id).toList());
        return new ListPage(people.stream()
                .map(one -> listed(one.id(), one.name(), read(one.id(), one.chosen()), tiers.getOrDefault(one.id(), Map.of())))
                .toList(), total, shown, pages);
    }

    /**
     * Of everyone in a game, seated or observing, by his id: a bot has no file.
     */
    public Map<UUID, FileSummary> inGame(UUID gameBundleId) {
        val people = jdbc.sql("""
                        SELECT u.id, u.name, u.profile_customization::text AS chosen
                        FROM participant p JOIN app_user u ON u.id = p.user_id
                        WHERE p.game_bundle_id = :game AND u.bot IS NULL""")
                .param("game", gameBundleId)
                .query(Person.class)
                .list();
        val tiers = achievements.tiers(people.stream().map(Person::id).toList());
        return people.stream().collect(Collectors.toMap(Person::id,
                one -> summary(read(one.id(), one.chosen()), tiers.getOrDefault(one.id(), Map.of()))));
    }

    private static FileSummary summary(ProfileCustomization chosen, Map<Achievement, Integer> tiers) {
        return new FileSummary(rank(tiers), chosen.portrait(), chosen.bio(), shown(chosen, tiers));
    }

    private static Listed listed(UUID id, String name, ProfileCustomization chosen, Map<Achievement, Integer> tiers) {
        return new Listed(id, name, rank(tiers), chosen.portrait(), shown(chosen, tiers));
    }

    private static int rank(Map<Achievement, Integer> tiers) {
        return tiers.getOrDefault(Achievement.CHAIN_OF_COMMAND, 0);
    }

    private static List<ShownAchievement> shown(ProfileCustomization chosen, Map<Achievement, Integer> tiers) {
        return chosen.achievements().stream()
                .filter(tiers::containsKey)
                .map(achievement -> new ShownAchievement(achievement, tiers.get(achievement)))
                .toList();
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
