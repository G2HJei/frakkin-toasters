package xyz.zlatanov.frakkintoasters.backend.profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievement;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Standing;
import xyz.zlatanov.frakkintoasters.backend.profile.Unlocks.Slots;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.backend.achievement.Achievement.*;
import static xyz.zlatanov.frakkintoasters.backend.profile.ProfileStatistic.*;

class ProfileCustomizationTest {

    // the ranks and the characters come first in the enum
    private static final List<Achievement> FIRST_TWO = Arrays.stream(Achievement.values()).limit(2).toList();

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {"0, 0, 10", "9, 0, 10", "10, 1, 20", "23, 2, 30", "90, 9, 96", "95, 9, 96", "96, 10, none"})
    void everyTenAchievementsOpenASlotAndAllOfThemTheTenth(int earned, int open, Integer nextAt) {
        assertEquals(96, Achievement.values().length);
        assertEquals(new Slots(open, nextAt, earned), Unlocks.of(standings(earned, 0)).achievements());
    }

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {"0, 0, 5", "4, 0, 5", "5, 1, 10", "14, 2, 15", "15, 3, none", "200, 3, none"})
    void everyFiveCompletedGamesOpenAStatisticUpToThree(int games, int open, Integer nextAt) {
        assertEquals(new Slots(open, nextAt, games), Unlocks.of(standings(1, games)).statistics());
    }

    @Test
    void aPortraitIsUnlockedByTheAchievementOfItsCharacter() {
        assertEquals(Achievement.AARON_DORAL, FIRST_TWO.getLast());
        assertTrue(portrait(Character.AARON_DORAL).problem(standings(2, 1)).isEmpty());
        assertEquals(Optional.of("That portrait is still locked"), portrait(Character.CAVIL).problem(standings(2, 1)));
        for (var character : Character.values()) {
            assertEquals(character.name(), Achievement.of(character).name());
        }
    }

    @Test
    void heShowsOnlyAchievementsHeUnlockedAsManyAsHeHasSlots() {
        assertTrue(achievements(AARON_DORAL).problem(standings(10, 1)).isEmpty());
        assertEquals(Optional.of("More achievements than your 1 open slots"), achievements(AARON_DORAL, CAVIL).problem(standings(10, 1)));
        assertTrue(achievements(AARON_DORAL, CAVIL).problem(standings(20, 1)).isEmpty());
        assertEquals(Optional.of("Each can be shown only once"), achievements(CAVIL, CAVIL).problem(standings(20, 1)));
        assertEquals(Optional.of("You can only show achievements you unlocked"), achievements(HELL_OF_A_WEEK).problem(standings(20, 1)));
    }

    @Test
    void heShowsAsManyStatisticsAsHeHasSlots() {
        assertFalse(statistics(GAMES_WON).problem(standings(1, 4)).isEmpty());
        assertTrue(statistics(GAMES_WON).problem(standings(1, 5)).isEmpty());
        assertFalse(statistics(GAMES_WON, SENT_TO_BRIG).problem(standings(1, 9)).isEmpty());
        assertFalse(statistics(GAMES_WON, GAMES_WON).problem(standings(1, 15)).isEmpty());
        assertTrue(statistics(GAMES_WON, SENT_TO_BRIG, DIE_ROLLS).problem(standings(1, 15)).isEmpty());
    }

    @Test
    void theTimeZoneAndTheBioAreOpenFromTheStart() {
        assertTrue(about("Europe/Sofia", "a".repeat(64)).problem(standings(0, 0)).isEmpty());
        assertEquals(Optional.of("Unknown time zone"), about("Caprica/Delphi", null).problem(standings(0, 0)));
        assertEquals(Optional.of("A bio has at most 64 characters"), about(null, "a".repeat(65)).problem(standings(0, 0)));
    }

    @Test
    void aBioIsOneLineAndABlankOneIsNone() {
        assertEquals("So say we all", about(null, "  So say\n we  all ").bio());
        assertEquals(ProfileCustomization.NONE, about(" ", " \n "));
    }

    // the first ones of the enum, whose first is the ranks
    private static List<Standing> standings(int earned, int games) {
        return Arrays.stream(Achievement.values())
                .map(achievement -> new Standing(achievement, achievement.ordinal() < earned ? 1 : 0, null, achievement == CHAIN_OF_COMMAND ? games : 0))
                .toList();
    }

    private static ProfileCustomization portrait(Character character) {
        return new ProfileCustomization(character, null, null, null, null);
    }

    private static ProfileCustomization achievements(Achievement... achievements) {
        return new ProfileCustomization(null, List.of(achievements), null, null, null);
    }

    private static ProfileCustomization statistics(ProfileStatistic... statistics) {
        return new ProfileCustomization(null, null, List.of(statistics), null, null);
    }

    private static ProfileCustomization about(String timeZone, String bio) {
        return new ProfileCustomization(null, null, null, timeZone, bio);
    }
}
