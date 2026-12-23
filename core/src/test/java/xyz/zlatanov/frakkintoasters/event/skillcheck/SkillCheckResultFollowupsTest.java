package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.mission.MissionResolvedEvent;
import xyz.zlatanov.frakkintoasters.event.mission.TurnMissionFaceDownEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.NeedsOfThePeoplePassEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.*;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.discard;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.optional;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.treachery;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.FAILED;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.PASSED;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.WEAPONS_ARMED;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.*;

class SkillCheckResultFollowupsTest extends TestHarness {

    private static final int ADMIRAL   = 1;
    private static final int PRESIDENT = 2;
    private static final int OTHER     = 3;

    @BeforeEach
    void setUp() {
        player(ADMIRAL).character(WILLIAM_ADAMA);
        player(PRESIDENT).character(LAURA_ROSLIN);
        player(OTHER).character(KARA_STARBUCK_THRACE);
        moveTo(Location.ADMIRALS_QUARTERS, WILLIAM_ADAMA);
        moveTo(Location.PRESIDENTS_OFFICE, LAURA_ROSLIN);
        moveTo(Location.HANGAR_DECK, KARA_STARBUCK_THRACE);
        admiral(WILLIAM_ADAMA);
        president(LAURA_ROSLIN);
        for (val player : List.of(ADMIRAL, PRESIDENT, OTHER)) {
            player(player).loyaltyCards().addOnTop(NOT_CYLON);
        }
    }

    @ParameterizedTest
    @EnumSource(SkillCheckType.class)
    void shouldBuildFollowupForEveryResult(SkillCheckType type) {
        val results = type.partialPass() == null ? List.of(PASS, FAIL) : List.of(PASS, PARTIAL_PASS, FAIL);
        for (val result : results) {
            game.startSkillCheck(type).targetPlayerNumber(OTHER).result(result);
            assertNotNull(new SkillCheckResultFollowups(game).followup(), type + " " + result);
        }
    }

    @Test
    void shouldNotHavePartialPassWithoutPartialPassNumber() {
        game.startSkillCheck(COLONIAL_DAY).result(PARTIAL_PASS);
        assertThrows(FrakCallTheAdmiralException.class, () -> new SkillCheckResultFollowups(game).followup());
    }

    @Test
    void shouldHaveNoFollowupForNoEffect() {
        assertEquals(NONE, followup(DIVISIVE_BEHAVIOR, PASS));
        assertEquals(NONE, followup(MANDATORY_TESTING, PARTIAL_PASS));
        assertEquals(NONE, followup(ADMIRALS_QUARTERS, FAIL));
    }

    @Test
    void shouldComposeGenericEvents() {
        assertEquals(all(new LoseResourceEvent(MORALE, 1), new LoseResourceEvent(FOOD, 1)),
                followup(PRISON_LABOR, FAIL));
    }

    @Test
    void shouldResolvePartialPass() {
        assertEquals(single(new LoseResourceEvent(MORALE, 1)), followup(ELECTIONS_LOOM, PARTIAL_PASS));
    }

    @Test
    void shouldLetThePresidentDiscard() {
        assertEquals(all(new LoseResourceEvent(MORALE, 1), new ResolveSkillCheckFailRestEvent()),
                followup(ELECTIONS_LOOM, FAIL));
        assertEquals(single(new PlayerDecisionEvent<>(PRESIDENT, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_4)),
                failRest(ELECTIONS_LOOM));
    }

    @Test
    void shouldLetThePresidentChooseTheNextPresident() {
        assertEquals(all(new LoseResourceEvent(POPULATION, 1),
                        new PlayerDecisionEvent<>(PRESIDENT, MakePresidentEvent.class)),
                followup(PRISONER_REVOLT, FAIL));
    }

    @Test
    void shouldKeepThePresidentWhenNobodyElseCanTakeTheTitle() {
        Stream.of(ADMIRAL, OTHER).forEach(cylon -> player(cylon).loyaltyCards()
                .addOnTop(CYLON_SEND_TO_BRIG)
                .reveal(CYLON_SEND_TO_BRIG));

        assertEquals(single(new LoseResourceEvent(POPULATION, 1)), followup(PRISONER_REVOLT, FAIL));
    }

    @Test
    void shouldLetTheAdmiralOptionallySendToBrig() {
        assertEquals(one(new PlayerDecisionEvent<>(ADMIRAL, ChooseCharacterForBrigEvent.class), new NoOpEvent(ADMIRAL)),
                followup(FAMILIAR_FACE, PASS));
    }

    @Test
    void shouldSendEveryCharacterInTheLocation() {
        moveTo(Location.COMMAND, WILLIAM_ADAMA);
        moveTo(Location.COMMAND, KARA_STARBUCK_THRACE);

        assertEquals(all(new SendToSickbayEvent(ADMIRAL), new SendToSickbayEvent(OTHER)), failRest(SECURITY_BREACH));
    }

    // The character already in "Sickbay" can't be chosen (rule 9.3.2).
    @Test
    void shouldLetTheCurrentPlayerChooseACharacterForSickbay() {
        moveTo(Location.SICKBAY, LAURA_ROSLIN);

        assertEquals(one(new SendToSickbayEvent(ADMIRAL), new SendToSickbayEvent(OTHER)), failRest(WITCH_HUNT));
    }

    @Test
    void shouldSkipTheLocationEffectWhenNobodyIsThere() {
        assertEquals(NONE, failRest(SECURITY_BREACH));
    }

    @Test
    void shouldLose1MoraleOnLowSuppliesWhenFoodIs6OrMore() {
        galacticaBoard.decreaseFood(2); // 6 food left

        assertEquals(single(new LoseResourceEvent(MORALE, 1)), followup(LOW_SUPPLIES, FAIL));
    }

    @Test
    void shouldLose2MoraleOnLowSuppliesWhenFoodIsBelow6() {
        galacticaBoard.decreaseFood(3); // 5 food left

        assertEquals(single(new LoseResourceEvent(MORALE, 2)), followup(LOW_SUPPLIES, FAIL));
    }

    @Test
    void shouldSendTheChosenCharacterToTheBrig() {
        game.startSkillCheck(ADMIRALS_QUARTERS).targetPlayerNumber(OTHER).result(PASS);

        assertEquals(single(new SendToBrigEvent(OTHER)), new SkillCheckResultFollowups(game).followup());
    }

    @Test
    void shouldExecuteTheChosenCharacter() {
        game.startSkillCheck(AIRLOCK).targetPlayerNumber(OTHER).result(PASS);

        assertEquals(single(new ExecuteEvent(OTHER)), new SkillCheckResultFollowups(game).followup());
    }

    // "A character passing the Skill Check to leave the Brig can move to any location on Galactica (only)." (rule 9.2.4)
    @Test
    void shouldLetTheCharacterWhoPassedLeaveTheBrigForGalactica() {
        moveTo(Location.BRIG, KARA_STARBUCK_THRACE);
        game.startSkillCheck(BRIG).targetPlayerNumber(OTHER).result(PASS);

        assertEquals(single(new PlayerDecisionEvent<>(OTHER, LeaveBrigEvent.class, DESTINATION_GALACTICA)),
                new SkillCheckResultFollowups(game).followup());
    }

    @Test
    void shouldResolveEachPlayerStartingWithTheCurrentPlayer() {
        game.turn().currentPlayerNumber(2);

        assertEquals(all(discardAndDrawTreachery(2), discardAndDrawTreachery(3), discardAndDrawTreachery(1)),
                failRest(UNSETTLING_STORIES));
    }

    @Test
    void shouldOnlyGiveMutinyCardsToPlayersWithoutOne() {
        player(PRESIDENT).mutinyCards().addOnTop(WEAPONS_ARMED);

        assertEquals(all(new DrawMutinyCardEvent(ADMIRAL), new DrawMutinyCardEvent(OTHER)), failRest(INSUBORDINATE_CREW));
    }

    @Test
    void shouldLookAtLoyaltyCardOfPresidentOrAdmiral() {
        game.turn().currentPlayerNumber(OTHER);

        assertEquals(one(new LookAtLoyaltyCardEvent(OTHER, PRESIDENT), new LookAtLoyaltyCardEvent(OTHER, ADMIRAL)),
                failRest(CYLON_SCREENINGS));
    }

    @Test
    void shouldNotLookAtOwnLoyaltyCard() {
        game.turn().currentPlayerNumber(ADMIRAL);

        assertEquals(single(new LookAtLoyaltyCardEvent(ADMIRAL, PRESIDENT)), failRest(CYLON_SCREENINGS));
    }

    @Test
    void shouldLetThePresidentExamineTheCurrentPlayer() {
        game.turn().currentPlayerNumber(OTHER);

        assertEquals(single(new LookAtLoyaltyCardEvent(PRESIDENT, OTHER)), followup(MANDATORY_TESTING, PASS));
    }

    // He sees his own cards, and a revealed Cylon's are no secret: no examination resolves a Final Five card.
    @Test
    void shouldNotExamineThePresidentsOwnCardsOrARevealedCylons() {
        game.turn().currentPlayerNumber(PRESIDENT);
        assertEquals(NONE, followup(MANDATORY_TESTING, PASS));

        revealCylon(OTHER);
        game.turn().currentPlayerNumber(OTHER);
        assertEquals(NONE, followup(MANDATORY_TESTING, PASS));
    }

    @Test
    void shouldNotAskForALookWithNobodyToExamine() {
        game.turn().currentPlayerNumber(OTHER);
        assertEquals(single(new PlayerDecisionEvent<>(OTHER, LookAtLoyaltyCardEvent.class)),
                followup(INFORMING_THE_PUBLIC, PASS));

        revealCylon(ADMIRAL);
        revealCylon(PRESIDENT);
        assertEquals(NONE, followup(INFORMING_THE_PUBLIC, PASS));
    }

    /* revealed Cylons ignore the penalties (rule 6.1.2.1) */

    // A revealed Cylon is the current player when he resolves a Crisis Card at "Caprica".
    @Test
    void shouldNotPenalizeARevealedCylonWhoIsTheCurrentPlayer() {
        revealCylon(OTHER);
        game.turn().currentPlayerNumber(OTHER);

        assertEquals(NONE, followup(GUILTY_CONSCIENCE, FAIL));
        assertEquals(NONE, followup(HYBRID_IN_PANIC, PARTIAL_PASS));
        assertEquals(NONE, failRest(LOSS_OF_A_FRIEND));
        assertEquals(NONE, failRest(UNEXPECTED_REUNION));
        assertEquals(single(new NoOpEvent(OTHER)), followup(CYLON_ACCUSATION, FAIL)); // not to the "Brig"
    }

    // Nobody to choose: every character is in the "Brig".
    @Test
    void shouldNotAskForACharacterNobodyCouldBe() {
        game.turn().currentPlayerNumber(OTHER);
        moveTo(Location.BRIG, WILLIAM_ADAMA);
        moveTo(Location.BRIG, LAURA_ROSLIN);
        moveTo(Location.BRIG, KARA_STARBUCK_THRACE);

        assertEquals(NONE, followup(A_TRAITOR_ACCUSED, FAIL));
    }

    @Test
    void shouldStillPenalizeAHumanCurrentPlayer() {
        assertEquals(single(new DiscardRandomSkillCardsEvent(ADMIRAL, 3)), followup(GUILTY_CONSCIENCE, FAIL));
        assertEquals(single(new DiscardAllSkillCardsEvent(ADMIRAL)), failRest(UNEXPECTED_REUNION));
    }

    // "All discards are simultaneous" (BoardGameGeek FAQ).
    @Test
    void eachPlayerDiscardsAtOnce() {
        player(ADMIRAL).skillCards().addOnTop(new SkillCard(1, REPAIR));
        player(PRESIDENT).skillCards().addOnTop(new SkillCard(2, REPAIR));
        val discards = all(new OweDiscardEvent(ADMIRAL, 1), new OweDiscardEvent(PRESIDENT, 1), new OweDiscardEvent(OTHER, 1),
                new PickOwedDiscardsEvent());

        assertEquals(discards, failRest(RELIGIOUS_TURMOIL));
        assertEquals(all(discards, single(new SendToBrigEvent(ADMIRAL))), followup(CONSULT_THE_PRISONER, FAIL));
    }

    // "Each player discards 1 Skill Card": a revealed Cylon may ignore it, and nobody asks him without a card. He draws
    // the Treachery Card of "each player discards 1 Skill Card and draws 1 Treachery Card".
    @Test
    void shouldLetARevealedCylonIgnoreTheDiscardOfEachPlayer() {
        revealCylon(OTHER);

        assertEquals(all(discard1(ADMIRAL), discard1(PRESIDENT)), failRest(RELIGIOUS_TURMOIL));
        assertEquals(all(discardAndDrawTreachery(ADMIRAL), discardAndDrawTreachery(PRESIDENT), single(treachery(OTHER, 1))),
                failRest(UNSETTLING_STORIES));

        player(OTHER).skillCards().addOnTop(new SkillCard(1, REPAIR));
        assertEquals(all(discard1(ADMIRAL), discard1(PRESIDENT), optional(OTHER, discard(OTHER, 1))), failRest(RELIGIOUS_TURMOIL));
        assertEquals(all(single(new DiscardRandomSkillCardsEvent(ADMIRAL, 1)), single(new DiscardRandomSkillCardsEvent(PRESIDENT, 1)),
                optional(OTHER, new DiscardRandomSkillCardsEvent(OTHER, 1))), followup(HAUNTED_BY_THE_PAST, FAIL));
        assertEquals(all(discardAndDrawTreachery(ADMIRAL), discardAndDrawTreachery(PRESIDENT),
                all(optional(OTHER, discard(OTHER, 1)), single(treachery(OTHER, 1)))), failRest(UNSETTLING_STORIES));
    }

    private void revealCylon(int playerNumber) {
        player(playerNumber).loyaltyCards()
                .addOnTop(CYLON_SEND_TO_BRIG)
                .reveal(CYLON_SEND_TO_BRIG);
    }

    private static Followup discard1(int playerNumber) {
        return single(new PlayerDecisionEvent<>(playerNumber, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1));
    }

    // A mission's outcome is recorded before its effects, so a passed distance counts first.
    @Test
    void aMissionsOutcomeComesBeforeItsEffects() {
        assertEquals(allOf(single(new MissionResolvedEvent(FAILED)),
                        all(new LoseResourceEvent(FUEL, 1), new TurnMissionFaceDownEvent())),
                followup(MISSION_THE_SEARCH_FOR_HOME, FAIL));
        assertEquals(allOf(single(new MissionResolvedEvent(PASSED))), followup(MISSION_DIGGING_UP_THE_PAST, PASS));
    }

    // The current player picks the location to repair, and is asked only when one is damaged.
    @Test
    void needsOfThePeopleAsksForARepairOnlyWithADamagedLocation() {
        assertEquals(allOf(single(new MissionResolvedEvent(PASSED)), single(new GainResourceEvent(FOOD, 2))),
                followup(MISSION_NEEDS_OF_THE_PEOPLE, PASS));

        ops.sandbox().damage(Location.COMMAND);
        assertEquals(allOf(single(new MissionResolvedEvent(PASSED)), single(new GainResourceEvent(FOOD, 2)),
                        single(new PlayerDecisionEvent<>(1, NeedsOfThePeoplePassEvent.class))),
                followup(MISSION_NEEDS_OF_THE_PEOPLE, PASS));
    }

    // Every fail with a rest queues it last, and has one to build.
    @ParameterizedTest
    @EnumSource(SkillCheckType.class)
    void aFailWithARestQueuesIt(SkillCheckType type) {
        game.startSkillCheck(type).targetPlayerNumber(OTHER).result(FAIL);
        val followups = new SkillCheckResultFollowups(game);
        val queued = followups.followup() instanceof AllOf(List<Followup> parts)
                && parts.getLast().equals(single(new ResolveSkillCheckFailRestEvent()));

        assertEquals(SkillCheckResultFollowups.failHasRest(type), queued);
        if (queued) {
            assertNotNull(followups.failRest());
        } else {
            assertThrows(FrakCallTheAdmiralException.class, followups::failRest);
        }
    }

    private Followup failRest(SkillCheckType type) {
        game.startSkillCheck(type).result(FAIL);
        return new SkillCheckResultFollowups(game).failRest();
    }

    private Followup followup(SkillCheckType type, SkillCheckResult result) {
        game.startSkillCheck(type).result(result);
        return new SkillCheckResultFollowups(game).followup();
    }

    private static Followup discardAndDrawTreachery(int playerNumber) {
        return all(new PlayerDecisionEvent<>(playerNumber, DiscardSkillCardsEvent.class, DISCARD_EXACTLY_1),
                new DrawSkillCardsOfColorEvent(playerNumber, TREACHERY, 1));
    }
}
