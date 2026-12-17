package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpEarthEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpGalacticaEvent;
import xyz.zlatanov.frakkintoasters.engine.StackDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.KeepCrisisCardInPlayEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveSuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardAllSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveLoyaltyCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PutMissionCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Moment;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerStatistics;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TitleChange;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIDGE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * What the report reads from scripted games: the moments of its story and the counts a random game doesn't tell apart.
 * The script ends each game, as only a finished one has a report.
 */
class GameReporterTest {

    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private static final SkillCard CALCULATIONS_1 = new SkillCard(1, CALCULATIONS);
    // "Keep Tabs on Visitor" loses 2 population on 4 or lower, and the first roll of this seed is a 5
    private static final long      ROLLS_A_5      = 7;

    private GameEngine engine;

    @Test
    void anExecutedPlayerIsToldOnceAHumanOrACylon() {
        start(all(setUp(),
                all(new GiveLoyaltyCardToPlayerEvent(3, LoyaltyCard.CYLON_DAMAGE_GALACTICA),
                        new ExecuteEvent(2), new ExecuteEvent(3)),
                CYLONS_WIN));
        playOut();

        val executed = story(MomentKind.EXECUTED);
        assertEquals(List.of(LAURA_ROSLIN, KARA_STARBUCK_THRACE), executed.stream().map(Moment::character).toList());
        assertEquals(List.of(2, 3), executed.stream().map(Moment::playerNumber).toList());
        assertEquals(List.of(LAURA_ROSLIN), report().players().get(1).formerCharacters());
        assertEquals(List.of(KARA_STARBUCK_THRACE), story(MomentKind.CYLON_REVEALED).stream().map(Moment::character).toList());
    }

    // "For Love" is asked about his hand first, so the execution runs in two parts.
    @Test
    void anExecutionThatAsksForLoveIsToldOnce() {
        engine = TestEngines.start(4, Randomness.seeded(42), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new SelectCharacterEvent(4, SHARON_ATHENA_AGATHON),
                        new CreateDestinyDeckEvent(), new GiveSkillCardEvent(2, CALCULATIONS_1)),
                single(new ExecuteEvent(2)),
                CYLONS_WIN)));
        playOut();

        val executions = scopesOpened().stream().filter(ExecuteEvent.class::isInstance).count();
        assertEquals(2, executions, "the script has to ask for \"For Love\"");
        assertEquals(List.of(LAURA_ROSLIN), story(MomentKind.EXECUTED).stream().map(Moment::character).toList());
    }

    // The Trial takes his character away, and he holds no Loyalty Card that says it.
    @Test
    void anEliminatedCylonLeaderIsStillACylon() {
        engine = TestEngines.start(4, Randomness.seeded(42), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new SelectCharacterEvent(4, SHARON_ATHENA_AGATHON)),
                single(new EliminatePlayerEvent(4)),
                CYLONS_WIN)));
        playOut();

        val leader = report().players().get(3);
        assertNull(leader.character());
        assertEquals(List.of(SHARON_ATHENA_AGATHON), leader.formerCharacters());
        assertEquals(List.of(false, false, false, true), report().players().stream().map(PlayerReport::cylon).toList());
    }

    @Test
    void onlyTheAdmiralsQuartersTellWhoTheySentToTheBrig() {
        val cards = Map.of(1, List.of(new SkillCard(3, EXECUTIVE_ORDER), new SkillCard(5, EXECUTIVE_ORDER)));
        // William Adama may not activate his quarters ("Emotionally Attached")
        start(all(setUp(GAIUS_BALTAR_ALT, KARA_STARBUCK_THRACE),
                single(new StackDestinyDeckEvent(List.of(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, LAUNCH_SCOUT)))),
                all(cards.get(1).stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(Event[]::new)),
                single(new SendToBrigEvent(2)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));

        engine.submit(1, new AdmiralsQuartersEvent(1, 3));
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player));
        }
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, cards.getOrDefault(player, List.of())));
        }
        playOut();

        assertEquals(List.of(KARA_STARBUCK_THRACE), story(MomentKind.BRIGGED).stream().map(Moment::character).toList());
        assertEquals(1, statistics(2).sentToBrig());
        assertEquals(1, statistics(3).sentToBrig());
        assertEquals(2, statistics(1).cardsIntoChecks());
        assertEquals(0, statistics(1).skillCardsDiscarded());
    }

    @Test
    void aSuperCrisisCardIsToldWithWhoPlayedIt() {
        start(all(setUp(), single(new ResolveSuperCrisisCardEvent(2, SuperCrisisCard.FIRE_ALL_MISSILES)), CYLONS_WIN));
        playOut();

        val played = story(MomentKind.SUPER_CRISIS).getFirst();
        assertEquals(LAURA_ROSLIN, played.character());
        assertEquals(SuperCrisisCard.FIRE_ALL_MISSILES, played.superCrisis());
    }

    @Test
    void legendaryDiscoveryIsToldWithTheDistanceItMakes() {
        start(all(setUp(),
                all(new KeepCrisisCardInPlayEvent(SkillCheckType.DETECTOR_SABOTAGE),
                        new KeepCrisisCardInPlayEvent(SkillCheckType.LEGENDARY_DISCOVERY)),
                CYLONS_WIN));

        assertEquals(List.of(1), story(MomentKind.LEGENDARY_DISCOVERY).stream().map(Moment::distance).toList());
    }

    @Test
    void aPassedMissionIsTold() {
        val politics = IntStream.range(0, 5).mapToObj(i -> new SkillCard(5, CONSOLIDATE_POWER)).toList();
        playMission(MissionCard.DIGGING_UP_THE_PAST, politics);

        val completed = story(MomentKind.MISSION_COMPLETED).getFirst();
        assertEquals(MissionCard.DIGGING_UP_THE_PAST, completed.mission());
        assertEquals(1, completed.distance());
    }

    @Test
    void aFailedMissionIsntToldButCylonCivilWarIs() {
        playMission(MissionCard.RESCUE_HERA, List.of());
        assertTrue(story(MomentKind.MISSION_COMPLETED).isEmpty());

        playMission(MissionCard.CYLON_CIVIL_WAR, List.of());
        assertEquals(List.of(Allegiance.CYLON), story(MomentKind.CYLON_CIVIL_WAR).stream().map(Moment::allegiance).toList());
        assertTrue(story(MomentKind.MISSION_COMPLETED).isEmpty());
    }

    // At the start of the track there is nothing to lose.
    @Test
    void onlyASuccessfulStepBackLosesJumpPreparation() {
        start(all(setUp(),
                all(new DecreaseJumpPreparationEvent(), new IncreaseJumpPreparationEvent(), new DecreaseJumpPreparationEvent()),
                CYLONS_WIN));

        assertEquals(1, report().statistics().jumpPreparationLost());
    }

    @Test
    void discardsAndSickbayCount() {
        start(all(setUp(),
                all(new GiveSkillCardEvent(2, CALCULATIONS_1), new GiveSkillCardEvent(2, new SkillCard(1, EXECUTIVE_ORDER)),
                        new DiscardAllSkillCardsEvent(2)),
                // a second time changes nothing, as he is there already
                all(new SendToSickbayEvent(2), new SendToSickbayEvent(2)),
                CYLONS_WIN));

        assertEquals(2, statistics(2).skillCardsDiscarded()); // one pile each
        assertEquals(0, statistics(2).skillCardsPlayed());
        assertEquals(1, statistics(2).sentToSickbay());
        assertEquals(0, statistics(1).sentToSickbay());
    }

    @Test
    void anExecutiveOrderCountsForWhomItIsPlayedOn() {
        val order = new SkillCard(1, EXECUTIVE_ORDER);
        start(all(setUp(), single(new GiveSkillCardEvent(1, order)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN));
        engine.submit(1, new ExecutiveOrderEvent(1, order, 2));
        playOut();

        assertEquals(1, statistics(2).executiveOrders());
        assertEquals(0, statistics(1).executiveOrders());
        assertEquals(0, statistics(1).skillCardsDiscarded()); // a card played for its text isn't a discard
    }

    // The title changes lie on the chart of the resources, with the ones of the setup on turn 0.
    @Test
    void theTitlesAreToldInOrder() {
        start(all(setUp(), all(new MakeAdmiralEvent(WILLIAM_ADAMA), new MakeAdmiralEvent(LAURA_ROSLIN)), CYLONS_WIN));

        assertEquals(List.of(new TitleChange(0, Title.ADMIRAL, 1, WILLIAM_ADAMA), new TitleChange(0, Title.ADMIRAL, 2, LAURA_ROSLIN)),
                report().titles());
    }

    // A 5 made a 4 loses the population, a 5 made a 6 changes nothing.
    @Test
    void aCardChangesARollWhenItsOutcomeIsAnotherWithoutIt() {
        for (val modifier : List.of(-1, 1)) {
            start(all(setUp(), single(new GiveSkillCardEvent(2, CALCULATIONS_1)), single(new KeepTabsOnVisitorFailEvent()),
                    CYLONS_WIN), ROLLS_A_5);
            engine.submit(2, PlayInterruptCardEvent.play(2, modifier, CALCULATIONS_1));

            assertEquals(modifier == -1 ? 1 : 0, statistics(2).rollsChanged(), "a modifier of " + modifier);
            assertEquals(0, statistics(1).rollsChanged());
        }
    }

    @Test
    void aRerollChangesARollWhenTheNewFaceComesToSomethingElse() {
        var changed = 0;
        for (long seed = 1; seed <= 20; seed++) {
            start(all(setUp(KARL_HELO_AGATHON, KARA_STARBUCK_THRACE), single(new KeepTabsOnVisitorFailEvent()),
                    CYLONS_WIN), seed);
            val first = engine.view().turn().dieRoll().value();
            engine.submit(1, UseRollAbilityEvent.use(1, CharacterAbility.ECO_OFFICER));
            val second = engine.view().turn().dieRoll().value();

            val expected = first <= 4 != second <= 4 ? 1 : 0;
            assertEquals(expected, statistics(1).rollsChanged(), first + " rerolled to " + second);
            changed += expected;
        }
        assertTrue(changed > 0 && changed < 20, changed + " of 20 rerolls");
    }

    // No die shows what it would have come to.
    @Test
    void aFaceChosenInsteadOfTheRollCounts() {
        start(all(setUp(SAMUEL_T_ANDERS, WILLIAM_ADAMA), single(new KeepTabsOnVisitorFailEvent()), CYLONS_WIN));
        engine.submit(1, new UseRollAbilityEvent(1, CharacterAbility.LONGSHOT, null, 8));

        assertEquals(1, statistics(1).rollsChanged());
    }

    // Player 1 activates the "Bridge" and plays his cards into the check, the others none.
    private void playMission(MissionCard mission, List<SkillCard> hand) {
        val script = new ArrayList<>(List.of(
                single(new SetUpEarthEvent()),
                all(new SelectCharacterEvent(1, LEE_ADAMA), new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new SelectCharacterEvent(4, CHIEF_GALEN_TYROL),
                        new CreateDestinyDeckEvent()),
                single(new SetUpGalacticaEvent()),
                single(new MoveCharacterEvent(LEE_ADAMA, BRIDGE)),
                single(new PutMissionCardOnTopEvent(mission))));
        hand.forEach(card -> script.add(single(new GiveSkillCardEvent(1, card))));
        script.add(single(new PlayerDecisionEvent<>(1, ActionEvent.class)));
        script.add(CYLONS_WIN);
        engine = TestEngines.start(4, 42, ObjectiveCard.EARTH, new ScriptEvent(all(script.toArray(Followup[]::new))));
        engine.submit(1, new BridgeEvent(1));
        while (engine.pendingInput().orElse(null) instanceof AwaitingDecision(var decision)
                && decision.action() == PlayCardsIntoSkillCheckEvent.class) {
            val player = decision.playerNumber();
            engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, player == 1 ? hand : List.of()));
        }
        playOut();
    }

    private static Followup setUp() {
        return setUp(WILLIAM_ADAMA, KARA_STARBUCK_THRACE);
    }

    // Player 1 is the current player, player 2 Laura Roslin.
    private static Followup setUp(Character first, Character third) {
        return all(new SelectCharacterEvent(1, first), new SelectCharacterEvent(2, LAURA_ROSLIN),
                new SelectCharacterEvent(3, third), new CreateDestinyDeckEvent());
    }

    private void start(Followup script) {
        start(script, 42);
    }

    private void start(Followup script, long seed) {
        engine = TestEngines.start(3, Randomness.seeded(seed), new ScriptEvent(script));
    }

    // Whatever is still asked is answered at random, to the script's end.
    private void playOut() {
        val random = new Random(1);
        while (engine.view().outcome().isEmpty()) {
            GameReportTest.answerNext(engine, random);
        }
    }

    private GameReport report() {
        return GameReport.of(engine.journal().entries()).orElseThrow();
    }

    private PlayerStatistics statistics(int player) {
        return report().players().get(player - 1).statistics();
    }

    private List<Moment> story(MomentKind kind) {
        return report().story().stream().filter(moment -> moment.kind() == kind).toList();
    }

    private List<Event> scopesOpened() {
        return GameReportTest.scopesOpened(engine);
    }
}
