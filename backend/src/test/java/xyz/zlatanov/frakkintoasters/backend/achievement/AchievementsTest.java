package xyz.zlatanov.frakkintoasters.backend.achievement;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Award;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Standing;
import xyz.zlatanov.frakkintoasters.backend.statistics.GameTable.Finished;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.GamesPlayed;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.ObjectiveStatistics;
import xyz.zlatanov.frakkintoasters.projection.Feat;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Ending;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Moment;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TurnResources;
import xyz.zlatanov.frakkintoasters.projection.GameTally.GameFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SeatFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SeatFigures.SeatFiguresBuilder;
import xyz.zlatanov.frakkintoasters.projection.GameTally.Side;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.CylonOrigin;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.ExecutionMeans;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.PlayerStatisticsBuilder;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.Reveal;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.backend.achievement.Achievement.*;
import static xyz.zlatanov.frakkintoasters.projection.GameTally.Side.CYLON;
import static xyz.zlatanov.frakkintoasters.projection.GameTally.Side.HUMAN;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;

/**
 * What a person's games earn him, one after another.
 */
class AchievementsTest {

    private static final Instant       ENDED  = Instant.parse("2026-12-20T18:00:00Z");
    private static final TurnResources PLENTY = new TurnResources(9, true, 8, 8, 10, 12, 8);

    private Statistics   statistics = Statistics.NONE;
    private Achievements earned     = Achievements.NONE;

    @Test
    void theRanksNeedMoreAndMoreGames() {
        val games = new UUID[10];
        for (int i = 0; i < games.length; i++) {
            games[i] = play(lost(play -> play));
        }

        assertEquals(List.of(new Award(CHAIN_OF_COMMAND, 1, games[0], ENDED), new Award(CHAIN_OF_COMMAND, 2, games[2], ENDED),
                new Award(CHAIN_OF_COMMAND, 3, games[4], ENDED), new Award(CHAIN_OF_COMMAND, 4, games[9], ENDED)), earned.awards());
        assertEquals(new Standing(CHAIN_OF_COMMAND, 4, ENDED, 10), standing(CHAIN_OF_COMMAND));
        assertEquals(new Standing(ROLL_CALL, 0, null, 0), standing(ROLL_CALL));
    }

    @Test
    void aGameCanEarnSeveralTiersAtOnce() {
        val game = play(lost(play -> play.cylonShipsDestroyed(Map.of(ShipType.RAIDER, 21))));
        assertEquals(List.of(1, 2), awards(TALLIES_ON_THE_FUSELAGE).stream().map(Award::tier).toList());
        assertTrue(awards(TALLIES_ON_THE_FUSELAGE).stream().allMatch(award -> award.gameId().equals(game)));

        play(lost(play -> play.cylonShipsDestroyed(Map.of(ShipType.RAIDER, 30))));
        assertEquals(List.of(1, 2, 3), awards(TALLIES_ON_THE_FUSELAGE).stream().map(Award::tier).toList());
        assertEquals(51, standing(TALLIES_ON_THE_FUSELAGE).count());
    }

    // the most of each a player got in the arena's games
    @Test
    void whatEveryGameBringsEarnsNoMoreThanCopperInOne() {
        val titles = Map.of(Title.ADMIRAL, 51, Title.PRESIDENT, 61, Title.CAG, 53);
        play(lost(play -> play.crisisCards(18).turnsWithTitle(titles)));

        for (val achievement : List.of(JUST_ANOTHER_TUESDAY, STARS_ON_THE_COLLAR, FORTY_THIRD_IN_LINE, FIRST_OUT_OF_THE_TUBE)) {
            assertEquals(1, standing(achievement).tier(), achievement.name());
        }
    }

    @Test
    void aTierStaysWhereItTakesMoreSince() {
        val gold = new Award(JUST_ANOTHER_TUESDAY, 3, UUID.randomUUID(), ENDED);
        earned = new Achievements(List.of(gold), Set.of());
        play(lost(play -> play.crisisCards(12)));

        assertEquals(List.of(gold), awards(JUST_ANOTHER_TUESDAY));
        assertEquals(new Standing(JUST_ANOTHER_TUESDAY, 3, ENDED, 12), standing(JUST_ANOTHER_TUESDAY));
    }

    @Test
    void everyCharacterHasHisUnderHisName() {
        for (val character : Character.values()) {
            statistics = Statistics.NONE;
            earned = Achievements.NONE;
            for (int game = 1; game <= 5; game++) {
                play(lost(play -> play.characters(Map.of(character, 1))));
            }
            assertEquals(2, standing(Achievement.valueOf(character.name())).tier());
        }
    }

    @Test
    void aPracticeGameCountsAsAnyOther() {
        val won = won(HUMAN, play -> play.shotDown(3).cylonShipsDestroyed(Map.of(ShipType.RAIDER, 3)), PLENTY);
        play(won);
        assertFalse(achieved().contains(FRESH_NUGGET));

        practice(won, ObjectiveCard.EARTH);
        assertTrue(achieved().containsAll(Set.of(FRESH_NUGGET, PUT_DOWN_ROOTS, EJECT_EJECT_EJECT)));
        assertEquals(2, standing(CHAIN_OF_COMMAND).count());
        assertEquals(6, standing(TALLIES_ON_THE_FUSELAGE).count(), "3 raiders of each");
    }

    @Test
    void theObjectivesAndTheSidesAddUpOverTheGames() {
        for (val objective : ObjectiveCard.values()) {
            assertFalse(achieved().contains(THE_GRAND_TOUR));
            play(won(HUMAN, play -> play, PLENTY), objective);
        }
        assertTrue(achieved().containsAll(Set.of(BACK_TO_THE_CRADLE, PUT_DOWN_ROOTS, ALL_ALONG_THE_NEBULA, NEVER_UNPACK, THE_GRAND_TOUR)));

        play(won(CYLON, play -> play, PLENTY));
        assertFalse(achieved().contains(LOYALTY_IS_FLEXIBLE));
        play(won(Side.CYLON_LEADER, play -> play, PLENTY));
        assertTrue(achieved().contains(LOYALTY_IS_FLEXIBLE));
        assertEquals(1, standing(FRAKKIN_TOASTER).count(), "a Cylon Leader's win isn't a Cylon's");
    }

    @Test
    void everyCylonLeaderHasToWinAndEveryCharacterToPlay() {
        val leaders = Arrays.stream(Character.values()).filter(character -> character.type() == CharacterType.CYLON_LEADER).toList();
        for (val leader : leaders) {
            assertFalse(achieved().contains(THERE_ARE_MANY_COPIES));
            play(won(Side.CYLON_LEADER, results -> results.wonWith(Map.of(leader, 1)), play -> play, PLENTY));
        }
        assertEquals(7, leaders.size());
        assertTrue(achieved().contains(THERE_ARE_MANY_COPIES));

        for (val character : Character.values()) {
            assertFalse(achieved().contains(ROLL_CALL));
            play(lost(play -> play.characters(Map.of(character, 1))));
        }
        assertTrue(achieved().contains(ROLL_CALL));
    }

    @Test
    void theFourHorsemenRememberWhatRanOutInHisWinsAsACylon() {
        play(ended(CYLON, Ending.RESOURCES_DEPLETED, Resource.FUEL, Resource.FOOD));
        play(ended(CYLON, Ending.RESOURCES_DEPLETED, Resource.MORALE));
        // he lost this one
        play(new Finished(GamesPlayed.builder().table(depleted(Resource.POPULATION))
                .results(SeatFigures.builder().lost(Map.of(HUMAN, 1)).build()).build(), Set.of(), report(PLENTY)));
        assertEquals(3, standing(THE_FOUR_HORSEMEN).count());
        assertFalse(achieved().contains(THE_FOUR_HORSEMEN));

        play(ended(CYLON, Ending.RESOURCES_DEPLETED, Resource.POPULATION));
        assertTrue(achieved().contains(THE_FOUR_HORSEMEN));
    }

    @Test
    void whatACylonWinsWith() {
        val unrevealed = (UnaryOperator<SeatFiguresBuilder>) results -> results.wonUnrevealed(1);
        assertEarns(PASSED_EVERY_TEST, won(CYLON, unrevealed, play -> play, PLENTY), won(CYLON, play -> play, PLENTY));
        assertEarns(ARMY_OF_ONE, won(CYLON, results -> results.loneCylonWins(1), play -> play, PLENTY), won(CYLON, play -> play, PLENTY));
        assertEarns(LATE_BOOMER, won(CYLON, play -> play.becameCylon(Map.of(CylonOrigin.SLEEPER_AGENT_PHASE, 1)), PLENTY),
                won(CYLON, play -> play.becameCylon(Map.of(CylonOrigin.SETUP, 1)), PLENTY));
        assertEarns(NOT_MY_SOLDERING, won(CYLON, unrevealed, play -> play.strengthAgainstChecks(20), PLENTY),
                won(CYLON, unrevealed, play -> play.strengthAgainstChecks(19), PLENTY),
                won(CYLON, play -> play.strengthAgainstChecks(20), PLENTY));
        assertEarns(BARS_DONT_STOP_A_DOWNLOAD, won(CYLON, play -> play.revealed(Map.of(Reveal.IN_BRIG, 1)), PLENTY),
                won(CYLON, play -> play.revealed(Map.of(Reveal.OUTSIDE_BRIG, 1)), PLENTY));
        assertEarns(KNOCK_KNOCK, ended(CYLON, Ending.GALACTICA_BOARDED), ended(Side.CYLON_LEADER, Ending.GALACTICA_BOARDED));
        assertEarns(DECOMMISSIONED, ended(CYLON, Ending.GALACTICA_DESTROYED), ended(CYLON, Ending.GALACTICA_BOARDED));
        val president = won(CYLON, unrevealed, play -> play, PLENTY);
        assertEarns(TOASTER_IN_CHIEF, with(president, Feat.PRESIDENT_AT_THE_END), president,
                with(won(CYLON, play -> play, PLENTY), Feat.PRESIDENT_AT_THE_END));
    }

    @Test
    void whatAHumanWinsWith() {
        assertEarns(RUNNING_ON_FUMES, won(HUMAN, results -> results.comebacks(1), play -> play, PLENTY), won(HUMAN, play -> play, PLENTY));
        assertEarns(HELD_TOGETHER_WITH_DUCT_TAPE, won(HUMAN, play -> play, new TurnResources(9, true, 4, 4, 5, 6, 8)),
                won(HUMAN, play -> play, new TurnResources(9, true, 4, 4, 6, 6, 8)));
        assertEarns(THE_WHOLE_FLEET_FITS_IN_ONE_ROOM, won(HUMAN, play -> play, new TurnResources(9, true, 8, 8, 8, 2, 8)),
                won(HUMAN, play -> play, new TurnResources(9, true, 8, 8, 8, 3, 8)));
        assertEarns(WORTH_EVERY_BOLT, won(HUMAN, play -> play, PLENTY, moment(MomentKind.PEGASUS_DESTROYED)), won(HUMAN, play -> play, PLENTY));
        assertEarns(CARRIED_THE_FLEET, won(HUMAN, play -> play.strengthForChecks(50), PLENTY), lost(play -> play.strengthForChecks(50)));
        assertEarns(X_MARKS_THE_SPOT, won(HUMAN, play -> play, PLENTY, moment(MomentKind.LEGENDARY_DISCOVERY)), won(HUMAN, play -> play, PLENTY));
        assertEarns(SOME_OF_MY_BEST_FRIENDS_ARE_TOASTERS,
                won(HUMAN, play -> play, PLENTY, Moment.builder().kind(MomentKind.CYLON_CIVIL_WAR).allegiance(Allegiance.HUMAN).build()),
                won(HUMAN, play -> play, PLENTY, Moment.builder().kind(MomentKind.CYLON_CIVIL_WAR).allegiance(Allegiance.CYLON).build()));
        assertEarns(NOTHING_PERSONAL_ADMIRAL, won(HUMAN, play -> play.mutineer(1), PLENTY), won(CYLON, play -> play.mutineer(1), PLENTY));
        assertEarns(FULL_SET_OF_MUGSHOTS, with(won(HUMAN, play -> play, PLENTY), Feat.CAUGHT_EVERY_CYLON_HIDDEN),
                with(won(CYLON, play -> play, PLENTY), Feat.CAUGHT_EVERY_CYLON_HIDDEN));
        val three = won(HUMAN, play -> play, PLENTY);
        val report = three.report();
        val fourth = new GameReport(report.winner(), report.winners(), report.turns(), report.distance(),
                List.of(player(1), player(2), player(3), player(4)), null, report.resources(), List.of(), List.of());
        assertEarns(SKELETON_CREW, three, new Finished(three.games(), Set.of(), fourth));
    }

    @Test
    void whatNeedsNoWinIsEarnedByLosingToo() {
        assertEarns(MIRACLE_ON_DEMAND, lost(play -> play.abilitiesUsed(Map.of(CharacterAbility.DISCHARGE_OF_A_FIREARM, 1))),
                lost(play -> play.abilitiesUsed(Map.of(CharacterAbility.ALCOHOLIC, 1))));
        assertEarns(EJECT_EJECT_EJECT, lost(play -> play.shotDown(3)), lost(play -> play.shotDown(2)));
        assertEarns(LONG_TERM_TENANT, lost(play -> play.turnsStartedInBrig(5)), lost(play -> play.turnsStartedInBrig(4)));
        assertEarns(THE_GODS_WERENT_LISTENING, lost(play -> play.dieRolls(Map.of(1, 4))), lost(play -> play.dieRolls(Map.of(1, 3, 2, 9))));
        val executed = Map.of(ExecutionMeans.CRISIS, 1);
        assertEarns(HELL_OF_A_WEEK, lost(play -> play.brigByVote(1).sentToSickbay(1).executions(executed)),
                lost(play -> play.brigByVote(1).executions(executed)), lost(play -> play.brigOtherwise(1).sentToSickbay(2)));
        val feats = Map.of(BIG_RED_BUTTON, Feat.LAUNCHED_A_NUKE, EVERYTHING_IN_THAT_DIRECTION, Feat.NUKED_HUMAN_SHIPS,
                GRINNING_LIKE_A_MANIAC, Feat.DESTROYED_FIVE_RAIDERS_IN_ONE_ATTACK, VACUUM_SEALED, Feat.AIRLOCKED_A_HIDDEN_CYLON,
                INNOCENT_UNTIL_AIRLOCKED, Feat.AIRLOCKED_A_HUMAN, ONE_PERSON_GOVERNMENT, Feat.WAS_ADMIRAL_AND_PRESIDENT,
                CURIOSITY_KILLED_THE_COLONEL, Feat.EXECUTED_BY_A_FINAL_FIVE_CARD_HE_LOOKED_AT,
                THE_OLD_GIRLS_BELLY_FLOP, Feat.LEFT_NEW_CAPRICA_WITH_EVERY_SHIP,
                OBJECTION_SUSTAINED, Feat.SURVIVED_THE_TRIAL_AS_A_HIDDEN_CYLON);
        feats.forEach((achievement, feat) -> assertEarns(achievement, with(lost(play -> play), feat), lost(play -> play)));
    }

    @Test
    void whatNeedsAWinOnAnySide() {
        val hanged = Feat.EXECUTED_AS_A_HUMAN;
        assertEarns(THEY_NAMED_A_HALLWAY_AFTER_YOU, with(won(CYLON, play -> play, PLENTY), hanged), with(lost(play -> play), hanged));
        assertEarns(FOR_PURELY_SELFISH_REASONS, won(HUMAN, play -> play.personalGoalsRevealed(1), PLENTY),
                lost(play -> play.personalGoalsRevealed(1)));
        val filled = won(HUMAN, play -> play, PLENTY);
        assertEarns(SOMEONE_HAD_TO_FLY_IT, new Finished(new GamesPlayed(0, 0, 0, 1, filled.games().table(),
                filled.games().results(), filled.play(), 1, null), Set.of(), filled.report()), filled);
    }

    private static void assertEarns(Achievement achievement, Finished game, Finished... others) {
        assertTrue(earns(achievement, game), achievement.name());
        for (val other : others) {
            assertFalse(earns(achievement, other), achievement.name());
        }
    }

    private static boolean earns(Achievement achievement, Finished game) {
        return Achievements.NONE.with(game, Statistics.NONE, UUID.randomUUID(), ENDED).awards().stream()
                .anyMatch(award -> award.achievement() == achievement);
    }

    private UUID play(Finished game) {
        return play(game, KOBOL);
    }

    private UUID play(Finished game, ObjectiveCard objective) {
        return add(game, objective, new ObjectiveStatistics(0, game.games(), null));
    }

    private void practice(Finished game, ObjectiveCard objective) {
        add(game, objective, new ObjectiveStatistics(0, null, game.games()));
    }

    private UUID add(Finished game, ObjectiveCard objective, ObjectiveStatistics played) {
        val id = UUID.randomUUID();
        statistics = statistics.plus(new Statistics(Map.of(objective, played)));
        earned = earned.with(game, statistics, id, ENDED);
        return id;
    }

    private Set<Achievement> achieved() {
        return earned.awards().stream().map(Award::achievement).collect(toSet());
    }

    private List<Award> awards(Achievement achievement) {
        return earned.awards().stream().filter(award -> award.achievement() == achievement).toList();
    }

    private Standing standing(Achievement achievement) {
        return earned.standings(statistics).stream().filter(standing -> standing.achievement() == achievement).findFirst().orElseThrow();
    }

    private static Finished lost(UnaryOperator<PlayerStatisticsBuilder> play) {
        return game(SeatFigures.builder().lost(Map.of(HUMAN, 1)), GameFigures.builder().games(1).build(), play, PLENTY);
    }

    private static Finished won(Side side, UnaryOperator<PlayerStatisticsBuilder> play, TurnResources end, Moment... story) {
        return won(side, results -> results, play, end, story);
    }

    private static Finished won(Side side, UnaryOperator<SeatFiguresBuilder> results, UnaryOperator<PlayerStatisticsBuilder> play,
                                TurnResources end, Moment... story) {
        return game(results.apply(SeatFigures.builder().won(Map.of(side, 1))), GameFigures.builder().games(1).build(), play, end, story);
    }

    private static Finished ended(Side winner, Ending ending, Resource... depleted) {
        val table = GameFigures.builder().games(1).humansLostBy(Map.of(ending, 1)).ranOut(depleted(depleted).ranOut()).build();
        return game(SeatFigures.builder().won(Map.of(winner, 1)), table, play -> play, PLENTY);
    }

    private static GameFigures depleted(Resource... resources) {
        return GameFigures.builder().games(1)
                .ranOut(Arrays.stream(resources).collect(toMap(resource -> resource, resource -> 1))).build();
    }

    private static Finished game(SeatFiguresBuilder results, GameFigures table, UnaryOperator<PlayerStatisticsBuilder> play,
                                 TurnResources end, Moment... story) {
        return new Finished(GamesPlayed.builder().table(table).results(results.build())
                .play(play.apply(PlayerStatistics.builder()).build()).playedIn(1).build(), Set.of(), report(end, story));
    }

    private static Finished with(Finished game, Feat feat) {
        return new Finished(game.games(), Set.of(feat), game.report());
    }

    private static Moment moment(MomentKind kind) {
        return Moment.builder().kind(kind).build();
    }

    private static GameReport report(TurnResources end, Moment... story) {
        return new GameReport(Team.HUMANS, List.of(), 9, 8, List.of(player(1), player(2), player(3)), null, List.of(end), List.of(),
                List.of(story));
    }

    private static PlayerReport player(int number) {
        return new PlayerReport(number, Character.WILLIAM_ADAMA, List.of(), List.of(), List.of(), false, null, null,
                PlayerStatistics.NONE, false);
    }
}
