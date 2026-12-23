package xyz.zlatanov.frakkintoasters.event.crisis;

import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEventProcessor;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.character.ChooseADifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.character.DeceitfulEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardAllSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.OweDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickOwedDiscardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBattlestarEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyRaptorEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ReturnVipersToReservesEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CylonActivation;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_3;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_5;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_6;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.RANDOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.VIPERS_ONLY;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

class CrisisCardFollowupsTest extends TestHarness {

    // a 4 or less costs the fleet in either section; a 6 or less shuffles the Treachery in
    private static final RollFor STARVATION  = new RollFor(RollKind.OTHER, java.util.List.of(5), RollSource.STARVATION_IN_DOGSVILLE);
    private static final RollFor REQUISITION = new RollFor(RollKind.OTHER, java.util.List.of(7), RollSource.REQUISITION_FOR_DEMETRIUS);

    private static final int CURRENT   = 1;
    private static final int PRESIDENT = 2;
    private static final int ADMIRAL   = 3;
    private static final int CAG       = 4;

    @BeforeEach
    void setUp() {
        setUpPlayers(FELIX_GAETA);
    }

    private void setUpPlayers(Character currentPlayer) {
        setUpGame(4);
        player(CURRENT).character(currentPlayer);
        player(PRESIDENT).character(LAURA_ROSLIN);
        player(ADMIRAL).character(WILLIAM_ADAMA);
        player(CAG).character(LOUANNE_KAT_KATRAINE);
        president(LAURA_ROSLIN);
        admiral(WILLIAM_ADAMA);
        cag(LOUANNE_KAT_KATRAINE);
    }

    static Stream<CrisisCard> cardsWithAChooser() {
        return Arrays.stream(CrisisCard.values()).filter(card -> card.chooser() != null);
    }

    @ParameterizedTest
    @MethodSource("cardsWithAChooser")
    void shouldBuildTheBottomSectionOfEveryCardWithAChooser(CrisisCard card) {
        assertNotNull(followup(card, BOTTOM));
    }

    // The top of a skill check crisis is the skill check, which its section's processor starts.
    @ParameterizedTest
    @MethodSource("cardsWithAChooser")
    void shouldBuildTheTopSectionOfEveryEventCrisis(CrisisCard card) {
        if (card.skillCheck() == null) {
            assertNotNull(followup(card, TOP));
        } else {
            assertThrows(FrakCallTheAdmiralException.class, () -> followup(card, TOP));
        }
    }

    @Test
    void shouldNotOfferAChoiceOnASkillCheckCardWithoutAlternative() {
        assertThrows(FrakCallTheAdmiralException.class, () -> new CrisisCardFollowups(game).choice(WITCH_HUNT));
    }

    @Test
    void shouldLetTheCurrentPlayerChooseTheSkillCheckOrTheAlternative() {
        assertEquals(Followup.one(new ChooseCrisisSectionEvent(CURRENT, WATER_SABOTAGED, TOP),
                new ChooseCrisisSectionEvent(CURRENT, WATER_SABOTAGED, BOTTOM)), new CrisisCardFollowups(game).choice(WATER_SABOTAGED));
    }

    // "Discard 1 nuke token. If you do not have any nuke tokens, you cannot choose this option."
    @ParameterizedTest
    @EnumSource(value = CrisisCard.class, names = {"ABANDON_GALACTICA", "BUILD_CYLON_DETECTOR"})
    void shouldOnlyOfferTheTopWithANukeToken(CrisisCard card) {
        val followups = new CrisisCardFollowups(game);
        assertEquals(Followup.one(new ChooseCrisisSectionEvent(ADMIRAL, card, TOP),
                new ChooseCrisisSectionEvent(ADMIRAL, card, BOTTOM)), followups.choice(card));

        game.discardNuke();
        game.discardNuke();
        assertEquals(single(new ChooseCrisisSectionEvent(ADMIRAL, card, BOTTOM)), followups.choice(card));
    }

    @Test
    void shouldActivateTheShipsOfEachIcon() {
        assertEquals(new ActivateRaidersEvent(), CrisisCardFollowups.activation(CylonActivation.ACTIVATE_RAIDERS));
        assertEquals(new LaunchRaidersEvent(), CrisisCardFollowups.activation(CylonActivation.LAUNCH_RAIDERS));
        assertEquals(new ActivateHeavyRaidersAndCenturionsEvent(),
                CrisisCardFollowups.activation(CylonActivation.ACTIVATE_HEAVY_RAIDERS));
        assertEquals(new ActivateCylonBasestarsEvent(), CrisisCardFollowups.activation(CylonActivation.ACTIVATE_BASESTARS));
    }

    @Test
    void shouldResolveDetente() {
        assertEquals(all(new ReturnVipersToReservesEvent(), new AdvancePursuitTrackEvent()), followup(DETENTE, TOP));
        assertEquals(all(new ActivateCylonBasestarsEvent(), new ActivateRaidersEvent(),
                new ActivateHeavyRaidersAndCenturionsEvent()), followup(DETENTE, BOTTOM));
    }

    @Test
    void shouldResolveTrackedByRadiation() {
        assertEquals(single(new PlaceShipsEvent(1, 3, 2)), followup(TRACKED_BY_RADIATION, TOP));
        assertEquals(single(lose(FUEL, 1)), followup(TRACKED_BY_RADIATION, BOTTOM));
    }

    // "Any character on Galactica with piloting in his skill set may immediately launch himself in a viper": each pilot
    // may, then the raiders launch. Himself, so not an unmanned viper.
    @Test
    void shouldLetEveryPilotLaunchBeforeTheRaidersLaunch() {
        setUpPlayers(KARA_STARBUCK_THRACE);
        moveTo(Location.HANGAR_DECK, KARA_STARBUCK_THRACE);
        moveTo(Location.COMMAND, LOUANNE_KAT_KATRAINE);

        // Each is asked as the "Reserves" are when it is his turn (F-a3729e).
        assertEquals(all(
                all(new OfferPilotLaunchEvent(CURRENT), new OfferPilotLaunchEvent(CAG)),
                single(new LaunchRaidersEvent())), followup(RETURN_TO_DUTY, TOP));
    }

    // "Activate one unmanned viper", without the "may" of "Review Camera Footage".
    @Test
    void theCagHasToActivateAnUnmannedViperToTrainARookie() {
        assertEquals(all(new PlayerDecisionEvent<>(CAG, ActivateUnmannedViperEvent.class), new ActivateRaidersEvent()),
                followup(TRAINING_A_ROOKIE, TOP));
    }

    @Test
    void onlyTheRaidersActivateWithoutAViperToTrainARookieIn() {
        galacticaBoard.reserves().stream()
                .filter(HumanFighterView.class::isInstance)
                .forEach(fighter -> ops.ship(fighter.id()).destroy());

        assertEquals(single(new ActivateRaidersEvent()), followup(TRAINING_A_ROOKIE, TOP));
    }

    // "The CAG chooses 2 vipers", not the current player.
    @Test
    void theCagChoosesTheVipersARookieDamages() {
        assertEquals(single(new DamageVipersEvent(2, VIPERS_ONLY, CAG)), followup(TRAINING_A_ROOKIE, BOTTOM));
    }

    private static Event launchHimself(int playerNumber) {
        return new PlayerDecisionEvent<>(playerNumber, LaunchViperEvent.class, EventConstraint.MUST_LAUNCH_IN_VIPER);
    }

    @Test
    void shouldResolveTheAlternateInstructionsOnTheCurrentPlayer() {
        assertEquals(all(single(discard(PRESIDENT, DISCARD_EXACTLY_3)),
                single(new DrawMutinyCardEvent(CURRENT))), followup(A_DESPERATE_PACT, BOTTOM));
        assertEquals(single(new SendToSickbayEvent(CURRENT)), followup(RAPTOR_MALFUNCTION, BOTTOM));
        assertEquals(single(discard(CURRENT, EventConstraint.DISCARD_EXACTLY_5)), followup(A_TRAITOR_ACCUSED, BOTTOM));
    }

    @Test
    void shouldNotResolveAnAlternateInstructionOnARevealedCylon() {
        revealCylon();
        assertEquals(Followup.NONE, followup(RAPTOR_MALFUNCTION, BOTTOM));
        assertEquals(Followup.NONE, followup(A_TRAITOR_ACCUSED, BOTTOM));
    }

    // "Amoral": Tory Foster, as current player, takes the first option of a card the current player chooses on.
    @Test
    void amoralTakesTheFirstOption() {
        setUpPlayers(TORY_FOSTER);

        assertEquals(single(new ChooseCrisisSectionEvent(CURRENT, WATER_SABOTAGED, TOP)),
                new CrisisCardFollowups(game).choice(WATER_SABOTAGED));
    }

    // "Choose a Different Path": Lee Adama may make the result "the current player discards 5 Skill Cards" instead.
    @Test
    void leeAdamaMayChooseADifferentPath() {
        setUpPlayers(LEE_ADAMA);

        assertEquals(Followup.one(
                        new ChooseCrisisSectionEvent(CURRENT, WATER_SABOTAGED, TOP),
                        new ChooseCrisisSectionEvent(CURRENT, WATER_SABOTAGED, BOTTOM),
                        new ChooseADifferentPathEvent(CURRENT, WATER_SABOTAGED)),
                new CrisisCardFollowups(game).choice(WATER_SABOTAGED));
        assertEquals(single(discard(CURRENT, EventConstraint.DISCARD_EXACTLY_5)), new CrisisCardFollowups(game).differentPath());
        ops.player(CURRENT).loseMiracleTokens();
        assertEquals(Followup.one(
                        new ChooseCrisisSectionEvent(CURRENT, WATER_SABOTAGED, TOP),
                        new ChooseCrisisSectionEvent(CURRENT, WATER_SABOTAGED, BOTTOM)),
                new CrisisCardFollowups(game).choice(WATER_SABOTAGED));
    }

    // "Deceitful": Romo Lampkin's first discard of the card is 1 smaller, the others' aren't.
    @Test
    void deceitfulReducesRomoLampkinsDiscard() {
        setUpPlayers(ROMO_LAMPKIN);

        assertEquals(single(new DeceitfulEvent(CURRENT, CHOSEN, 5)), followup(A_TRAITOR_ACCUSED, BOTTOM));
        assertEquals(all(new DeceitfulEvent(CURRENT, CHOSEN, 2), discard(PRESIDENT, DISCARD_EXACTLY_2),
                discard(ADMIRAL, DISCARD_EXACTLY_2), discard(CAG, DISCARD_EXACTLY_2)), followup(CYLON_SCREENINGS, BOTTOM));
        assertEquals(single(new DeceitfulEvent(CURRENT, RANDOM, 4)), followup(KEEP_TABS_ON_VISITOR, BOTTOM));
    }

    @Test
    void shouldAskEachHumanToDiscardOnCylonScreenings() {
        assertEquals(all(discard(CURRENT, DISCARD_EXACTLY_2), discard(PRESIDENT, DISCARD_EXACTLY_2),
                discard(ADMIRAL, DISCARD_EXACTLY_2), discard(CAG, DISCARD_EXACTLY_2)), followup(CYLON_SCREENINGS, BOTTOM));
        revealCylon();
        assertEquals(all(discard(PRESIDENT, DISCARD_EXACTLY_2), discard(ADMIRAL, DISCARD_EXACTLY_2),
                discard(CAG, DISCARD_EXACTLY_2)), followup(CYLON_SCREENINGS, BOTTOM));
    }

    @Test
    void shouldCheckTheRollOfTheSection() {
        val followups = new CrisisCardFollowups(game);
        assertEquals(single(lose(FOOD, 1)), followups.rollResult(GALACTICA_FALLING_APART, BOTTOM, 6));
        assertEquals(Followup.NONE, followups.rollResult(GALACTICA_FALLING_APART, BOTTOM, 7));
        assertEquals(single(lose(FUEL, 1)), followups.rollResult(SEND_SURVEY_TEAM, BOTTOM, 5));
        assertEquals(Followup.NONE, followups.rollResult(SEND_SURVEY_TEAM, BOTTOM, 6));
        assertEquals(single(new DrawAndDestroyCivilianShipsEvent(1)), followups.rollResult(FOOD_HOARDING_IN_THE_FLEET, TOP, 3));
        assertEquals(Followup.NONE, followups.rollResult(FOOD_HOARDING_IN_THE_FLEET, TOP, 4));
    }

    @Test
    void shouldRollForTheSectionThatSaysSo() {
        assertEquals(rollDie(1, STARVATION, new ResolveCrisisRollEvent(STARVATION_IN_DOGSVILLE, TOP)), followup(STARVATION_IN_DOGSVILLE, TOP));
        assertEquals(rollDie(1, STARVATION, new ResolveCrisisRollEvent(STARVATION_IN_DOGSVILLE, BOTTOM)),
                followup(STARVATION_IN_DOGSVILLE, BOTTOM));
        assertEquals(all(single(lose(FOOD, 1)), rollDie(1, REQUISITION, new ResolveCrisisRollEvent(REQUISITION_FOR_DEMETRIUS, TOP))),
                followup(REQUISITION_FOR_DEMETRIUS, TOP));
    }

    @Test
    void shouldAskTheChooserForTheTargetOfACard() {
        assertEquals(single(new PlayerDecisionEvent<>(PRESIDENT, ChooseCrisisTargetEvent.class)), followup(THE_CIRCLE, TOP));
    }

    // Nobody to choose, so nobody is asked: everybody still has a miracle token.
    @Test
    void shouldNotAskForTheMiracleTokenWhenEverybodyHasOne() {
        assertEquals(single(lose(FUEL, 1)), followup(AN_AMBITIOUS_OPERATION, TOP));
    }

    @Test
    void shouldAskForTheMiracleTokenWhenSomebodyLacksOne() {
        player(CAG).exhaustMiracleToken();
        assertEquals(all(single(lose(FUEL, 1)), single(new PlayerDecisionEvent<>(ADMIRAL, ChooseCrisisTargetEvent.class))),
                followup(AN_AMBITIOUS_OPERATION, TOP));
    }

    @Test
    void shouldSendTheCurrentPlayerBackToTheCrisisStep() {
        assertEquals(all(single(discard(CURRENT, EventConstraint.DISCARD_EXACTLY_1)), single(new ReturnToCrisisStepEvent())),
                followup(FULFILLER_OF_PROPHECY, BOTTOM));
    }

    @Test
    void shouldResolveWidespreadStarvation() {
        assertEquals(single(lose(FOOD, 2)), followup(WIDESPREAD_STARVATION, TOP));
        assertEquals(all(lose(FOOD, 1), lose(POPULATION, 1)), followup(WIDESPREAD_STARVATION, BOTTOM));
    }

    @Test
    void shouldResolveRescueCapricaSurvivors() {
        assertEquals(all(lose(FUEL, 1), lose(FOOD, 1), new GainResourceEvent(POPULATION, 1)),
                followup(RESCUE_CAPRICA_SURVIVORS, TOP));
        assertEquals(single(lose(MORALE, 1)), followup(RESCUE_CAPRICA_SURVIVORS, BOTTOM));
    }

    @ParameterizedTest
    @EnumSource(value = CrisisCard.class, names = {"RIOTS_JUMP", "RIOTS_NO_JUMP"})
    void shouldResolveRiots(CrisisCard card) {
        assertEquals(all(lose(FOOD, 1), lose(MORALE, 1)), followup(card, TOP));
        assertEquals(all(lose(POPULATION, 1), lose(FUEL, 1)), followup(card, BOTTOM));
    }

    @Test
    void shouldResolveControversialManuscript() {
        assertEquals(single(lose(MORALE, 1)), followup(CONTROVERSIAL_MANUSCRIPT, TOP));
        assertEquals(all(new GainResourceEvent(MORALE, 1), new DamageBattlestarEvent(), new DamageBattlestarEvent()),
                followup(CONTROVERSIAL_MANUSCRIPT, BOTTOM));
    }

    @Test
    void shouldResolveLaborDispute() {
        assertEquals(single(lose(MORALE, 2)), followup(LABOR_DISPUTE, TOP));
        assertEquals(all(lose(FUEL, 1), new DecreaseJumpPreparationEvent()), followup(LABOR_DISPUTE, BOTTOM));
    }

    @Test
    void shouldResolveHiddenExplosives() {
        assertEquals(all(new DestroyRaptorEvent(), new SendToSickbayEvent(CURRENT)), followup(HIDDEN_EXPLOSIVES, TOP));
        assertEquals(single(lose(MORALE, 1)), followup(HIDDEN_EXPLOSIVES, BOTTOM));
    }

    @ParameterizedTest
    @EnumSource(value = CrisisCard.class, names = {"RESCUE_MISSION_BASESTAR", "RESCUE_MISSION_RAIDER"})
    void shouldResolveRescueMission(CrisisCard card) {
        assertEquals(all(lose(MORALE, 1), new SendToSickbayEvent(CURRENT)), followup(card, TOP));
        assertEquals(all(lose(FUEL, 1), new DestroyRaptorEvent()), followup(card, BOTTOM));
    }

    @Test
    void shouldResolveAmbushedByThePress() {
        assertEquals(single(lose(MORALE, 1)), followup(AMBUSHED_BY_THE_PRESS, TOP));
        assertEquals(single(new DiscardAllSkillCardsEvent(PRESIDENT)), followup(AMBUSHED_BY_THE_PRESS, BOTTOM));
    }

    @Test
    void shouldResolveQuestionProcedure() {
        assertEquals(single(lose(MORALE, 1)), followup(QUESTION_PROCEDURE, TOP));
        assertEquals(all(new DamageBattlestarEvent(), discard(PRESIDENT, DISCARD_EXACTLY_3)),
                followup(QUESTION_PROCEDURE, BOTTOM));
    }

    @Test
    void shouldResolveRaidersInbound() {
        assertEquals(all(lose(POPULATION, 1), new DamageBattlestarEvent()), followup(RAIDERS_INBOUND, TOP));
        assertEquals(all(discard(CAG, DISCARD_EXACTLY_3), discard(ADMIRAL, DISCARD_EXACTLY_3)),
                followup(RAIDERS_INBOUND, BOTTOM));
    }

    // "All discards are simultaneous" (BoardGameGeek FAQ).
    @Test
    void theCagAndTheAdmiralDiscardAtOnce() {
        player(CAG).skillCards().addOnTop(new SkillCard(1, REPAIR));
        player(ADMIRAL).skillCards().addOnTop(new SkillCard(2, REPAIR));

        assertEquals(all(new OweDiscardEvent(CAG, 3), new OweDiscardEvent(ADMIRAL, 3), new PickOwedDiscardsEvent()),
                followup(RAIDERS_INBOUND, BOTTOM));
    }

    @Test
    void shouldLetOnePlayerDiscardTwiceWhenTheyAreCagAndAdmiral() {
        cag(WILLIAM_ADAMA);

        assertEquals(all(discard(ADMIRAL, DISCARD_EXACTLY_3), discard(ADMIRAL, DISCARD_EXACTLY_3)),
                followup(RAIDERS_INBOUND, BOTTOM));
    }

    @Test
    void shouldResolveFoodShortage() {
        assertEquals(single(lose(FOOD, 2)), followup(FOOD_SHORTAGE, TOP));
        assertEquals(all(single(lose(FOOD, 1)), holderThenCurrentPlayerDiscard(PRESIDENT)),
                followup(FOOD_SHORTAGE, BOTTOM));
    }

    @ParameterizedTest
    @EnumSource(value = CrisisCard.class,
            names = {"WATER_SHORTAGE_BASESTAR_AND_JUMP", "WATER_SHORTAGE_BASESTAR_NO_JUMP", "WATER_SHORTAGE_RAIDERS"})
    void shouldResolveWaterShortage(CrisisCard card) {
        assertEquals(single(lose(FOOD, 1)), followup(card, TOP));
        assertEquals(holderThenCurrentPlayerDiscard(PRESIDENT), followup(card, BOTTOM));
    }

    @Test
    void shouldLetAPresidentWhoIsTheCurrentPlayerDiscardBothAtOnce() {
        president(FELIX_GAETA);

        assertEquals(single(discard(CURRENT, DISCARD_EXACTLY_5)), followup(WATER_SHORTAGE_RAIDERS, BOTTOM));
        assertEquals(all(single(lose(FOOD, 1)), single(discard(CURRENT, DISCARD_EXACTLY_5))),
                followup(FOOD_SHORTAGE, BOTTOM));
    }

    @Test
    void shouldLetTheCagDiscardThenTheCurrentPlayerOnReviewCameraFootage() {
        assertEquals(holderThenCurrentPlayerDiscard(CAG), followup(REVIEW_CAMERA_FOOTAGE, BOTTOM));
    }

    @Test
    void shouldLetACagWhoIsTheCurrentPlayerDiscardBothAtOnce() {
        cag(FELIX_GAETA);

        assertEquals(single(discard(CURRENT, DISCARD_EXACTLY_5)), followup(REVIEW_CAMERA_FOOTAGE, BOTTOM));
    }

    @ParameterizedTest
    @EnumSource(value = CrisisCard.class, names = {"INTERROGATION", "CONSULT_THE_PRISONER"})
    void shouldLetTheAdmiralDiscardThenTheCurrentPlayer(CrisisCard card) {
        assertEquals(holderThenCurrentPlayerDiscard(ADMIRAL), followup(card, BOTTOM));
    }

    @ParameterizedTest
    @EnumSource(value = CrisisCard.class, names = {"INTERROGATION", "CONSULT_THE_PRISONER"})
    void shouldLetAnAdmiralWhoIsTheCurrentPlayerDiscardBothAtOnce(CrisisCard card) {
        admiral(FELIX_GAETA);

        assertEquals(single(discard(CURRENT, DISCARD_EXACTLY_5)), followup(card, BOTTOM));
    }

    @Test
    void shouldResolveAssassinationPlot() {
        assertEquals(all(all(discard(ADMIRAL, DISCARD_EXACTLY_3), treachery(ADMIRAL, 3)),
                        all(discard(CURRENT, DISCARD_EXACTLY_3), treachery(CURRENT, 3))),
                followup(ASSASSINATION_PLOT, TOP));
    }

    @Test
    void shouldLetAnAdmiralWhoIsTheCurrentPlayerDiscardBothBeforeDrawingTreachery() {
        admiral(FELIX_GAETA);

        assertEquals(all(discard(CURRENT, DISCARD_EXACTLY_6), treachery(CURRENT, 6)), followup(ASSASSINATION_PLOT, TOP));
    }

    @ParameterizedTest
    @EnumSource(value = CrisisCard.class, names = {"RESCUE_MISSION_BASESTAR", "RESCUE_MISSION_RAIDER"})
    void shouldNotSendARevealedCylonToSickbayOnRescueMission(CrisisCard card) {
        revealCylon();

        assertEquals(single(lose(MORALE, 1)), followup(card, TOP));
    }

    @Test
    void shouldNotSendARevealedCylonToSickbayOnHiddenExplosives() {
        revealCylon();

        assertEquals(single(new DestroyRaptorEvent()), followup(HIDDEN_EXPLOSIVES, TOP));
    }

    @Test
    void shouldNotMakeARevealedCylonDiscardOnFoodShortage() {
        revealCylon();

        assertEquals(all(lose(FOOD, 1), discard(PRESIDENT, DISCARD_EXACTLY_2)), followup(FOOD_SHORTAGE, BOTTOM));
    }

    @Test
    void shouldNotMakeARevealedCylonDiscardOnWaterShortage() {
        revealCylon();

        assertEquals(single(discard(PRESIDENT, DISCARD_EXACTLY_2)), followup(WATER_SHORTAGE_RAIDERS, BOTTOM));
    }

    @Test
    void shouldTreatACylonLeaderAsARevealedCylon() {
        setUpPlayers(AARON_DORAL);

        assertEquals(single(new DestroyRaptorEvent()), followup(HIDDEN_EXPLOSIVES, TOP));
    }

    @Test
    void shouldTreatAnInfiltratingCylonLeaderAsHuman() {
        setUpPlayers(AARON_DORAL);
        ops.player(CURRENT).infiltrateGalactica(Location.COMMAND);

        assertEquals(all(new DestroyRaptorEvent(), new SendToSickbayEvent(CURRENT)), followup(HIDDEN_EXPLOSIVES, TOP));
    }

    private Followup followup(CrisisCard card, Section section) {
        return new CrisisCardFollowups(game).followup(card, section);
    }

    private static Followup holderThenCurrentPlayerDiscard(int holder) {
        return all(discard(holder, DISCARD_EXACTLY_2), discard(CURRENT, DISCARD_EXACTLY_3));
    }

    private static Event lose(Resource resource, int amount) {
        return new LoseResourceEvent(resource, amount);
    }

    private static Event discard(int playerNumber, EventConstraint limit) {
        return new PlayerDecisionEvent<>(playerNumber, DiscardSkillCardsEvent.class, limit);
    }

    private static Event treachery(int playerNumber, int count) {
        return new DrawSkillCardsOfColorEvent(playerNumber, TREACHERY, count);
    }

    // "The Admiral must discard all of his skill cards and then choose a character to send to the "Brig."" (rule
    // A2.3.9.4)
    @Test
    void shouldLetTheAdmiralDiscardEverythingThenSendSomeoneToTheBrigOnUnwelcomeFaces() {
        assertEquals(all(new DiscardAllSkillCardsEvent(ADMIRAL), new ResolveCrisisSectionThenEvent(UNWELCOME_FACES, TOP)),
                followup(UNWELCOME_FACES, TOP));
        assertEquals(ChooseCharacterForBrigEventProcessor.offer(game, ADMIRAL),
                new CrisisCardFollowups(game).secondPart(UNWELCOME_FACES, TOP));
    }
}
