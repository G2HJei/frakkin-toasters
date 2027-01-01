package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.DrawMotiveCardsEvent;
import xyz.zlatanov.frakkintoasters.engine.FillTraumaPoolEvent;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpEarthEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpGalacticaEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.engine.StackCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.engine.StackDeckEvent;
import xyz.zlatanov.frakkintoasters.engine.StackDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.action.character.BlindJumpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CoupEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CylonDetectorEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DischargeOfAFirearmEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.DiscardNukeTokenEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.board.PlaceCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.KeepCrisisCardInPlayEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveSuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.FinishTrialEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.RollDieEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.WeaponsControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CreateLoyaltyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.NewCapricaPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardAllSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.AddReachedDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.BringGalacticaBackEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.DamageLocationEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveLoyaltyCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PlaceShipEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PutMissionCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.AttackOnTheColonyPassEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Cause;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Ending;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Moment;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.TitleChange;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.LongConsumer;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.engine.TestEngines.ALL_LOYALTY_CARDS;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.projection.GameTallyTest.total;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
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
        val revealed = story(MomentKind.CYLON_REVEALED);
        assertEquals(List.of(KARA_STARBUCK_THRACE), revealed.stream().map(Moment::character).toList());
        assertEquals(List.of(LoyaltyCard.CYLON_DAMAGE_GALACTICA), revealed.stream().map(Moment::loyaltyCard).toList());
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
        assertEquals(2, total(statistics(1).cardsIntoChecks()));
        assertEquals(0, statistics(1).skillCardsDiscarded());
    }

    // Rule 9.8.2: from New Caprica he goes to "Detention".
    @Test
    void theAdmiralsQuartersSendACharacterOnNewCapricaToDetention() {
        val cards = Map.of(1, List.of(new SkillCard(3, EXECUTIVE_ORDER), new SkillCard(5, EXECUTIVE_ORDER)));
        engine = TestEngines.start(3, 42, ObjectiveCard.NEW_CAPRICA, new ScriptEvent(all(
                setUp(GAIUS_BALTAR_ALT, KARA_STARBUCK_THRACE),
                single(new StackDestinyDeckEvent(List.of(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, LAUNCH_SCOUT)))),
                all(cards.get(1).stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(Event[]::new)),
                all(new NewCapricaPhaseEvent(), new MoveCharacterEvent(KARA_STARBUCK_THRACE, RESISTANCE_HQ),
                        new BringGalacticaBackEvent(), new MoveCharacterEvent(GAIUS_BALTAR_ALT, ADMIRALS_QUARTERS)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN)));

        engine.submit(1, new AdmiralsQuartersEvent(1, 3));
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player));
        }
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, cards.getOrDefault(player, List.of())));
        }
        playOut();

        assertEquals(List.of(KARA_STARBUCK_THRACE), story(MomentKind.DETAINED).stream().map(Moment::character).toList());
        assertEquals(List.of(), story(MomentKind.BRIGGED));
        assertEquals(1, statistics(3).brigByVote());
    }

    // Tactics count positive at the "Admiral's Quarters", Engineering negative.
    @Test
    void aCardHelpsOrHurtsACheckWithTheStrengthItCountsWith() {
        val hand = List.of(new SkillCard(3, LAUNCH_SCOUT), new SkillCard(1, LAUNCH_SCOUT), new SkillCard(4, BUILD_NUKE));
        start(all(setUp(GAIUS_BALTAR_ALT, KARA_STARBUCK_THRACE),
                single(new StackDestinyDeckEvent(List.of(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, LAUNCH_SCOUT)))),
                all(hand.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(Event[]::new)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));

        engine.submit(1, new AdmiralsQuartersEvent(1, 3));
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player));
        }
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, player == 1 ? hand : List.of()));
        }
        playOut();

        assertEquals(3, total(statistics(1).cardsIntoChecks()));
        assertEquals(4, statistics(1).strengthForChecks());
        assertEquals(4, statistics(1).strengthAgainstChecks());
        // the Destiny cards are nobody's
        assertEquals(0, statistics(2).strengthForChecks() + statistics(2).strengthAgainstChecks());
    }

    @Test
    void theEndTellsWhatLostTheGame() {
        start(all(setUp(), all(new LoseResourceEvent(Resource.MORALE, 10), new LoseResourceEvent(Resource.FOOD, 10)), CYLONS_WIN));
        assertEquals(Ending.RESOURCES_DEPLETED, end().ending());
        assertEquals(List.of(Resource.FOOD, Resource.MORALE), end().depleted());
        assertNull(end().objective());

        // whatever the resources say
        start(all(setUp(), single(new LoseResourceEvent(Resource.MORALE, 10)),
                all(Stream.of(FTL_CONTROL, WEAPONS_CONTROL, COMMAND, ADMIRALS_QUARTERS, HANGAR_DECK, ARMORY)
                        .map(DamageLocationEvent::new).toArray(Event[]::new))));
        assertEquals(Ending.GALACTICA_DESTROYED, end().ending());
        assertEquals(List.of(), end().depleted());

        start(all(setUp(), single(new PlaceCenturionsEvent(1)), centurionsAdvance(4)));
        assertEquals(Ending.GALACTICA_BOARDED, end().ending());

        // a game the sandbox ends for the Cylons has no reason
        start(all(setUp(), CYLONS_WIN));
        assertNull(end().ending());
    }

    // An unrevealed Personal Goal takes its resource once the Cylons have won, and the last of it lost them nothing.
    @Test
    void aResourceAPersonalGoalEmptiesAfterTheCylonsWonIsNotWhatLostTheGame() {
        val goal = all(new CreateLoyaltyDeckEvent(), new GiveLoyaltyCardToPlayerEvent(2, LoyaltyCard.NOT_CYLON_SELFISH));
        start(all(setUp(), goal, all(new LoseResourceEvent(Resource.FUEL, 7), new LoseResourceEvent(Resource.MORALE, 10)), CYLONS_WIN));
        assertEquals(0, report().resources().getLast().fuel());
        assertEquals(Ending.RESOURCES_DEPLETED, end().ending());
        assertEquals(List.of(Resource.MORALE), end().depleted());

        start(all(setUp(), goal, single(new LoseResourceEvent(Resource.FUEL, 7)), CYLONS_WIN));
        assertEquals(0, report().resources().getLast().fuel());
        assertNull(end().ending());
        assertEquals(7, story(MomentKind.WORST_TURN).getFirst().losses().get(Resource.FUEL));
    }

    // The last of each resource counts, not what is lost of it after.
    @Test
    void theEndNamesTheCardsThatLostTheGame() {
        start(all(setUp(), single(new MakeAdmiralEvent(WILLIAM_ADAMA)), all(new LoseResourceEvent(Resource.FOOD, 7), new LoseResourceEvent(Resource.MORALE, 10)),
                all(new ResolveCrisisCardEvent(CrisisCard.SCOUTING_FOR_WATER),
                        new ResolveCrisisCardEvent(CrisisCard.WATER_SABOTAGED),
                        new ResolveCrisisCardEvent(CrisisCard.HIDDEN_EXPLOSIVES)),
                CYLONS_WIN));

        Stream.of(CrisisCard.SCOUTING_FOR_WATER, CrisisCard.WATER_SABOTAGED, CrisisCard.HIDDEN_EXPLOSIVES).forEach(this::chooseBottom);

        assertEquals(List.of(Resource.FOOD, Resource.MORALE), end().depleted());
        assertEquals(List.of(Cause.of(CrisisCard.SCOUTING_FOR_WATER)), end().causes());
        assertEquals(List.of(Cause.of(CrisisCard.SCOUTING_FOR_WATER), Cause.of(CrisisCard.WATER_SABOTAGED),
                Cause.of(CrisisCard.HIDDEN_EXPLOSIVES)), story(MomentKind.WORST_TURN).getFirst().causes());

        start(all(setUp(), all(new MakeCagEvent(KARA_STARBUCK_THRACE), new PlaceCenturionsEvent(1)), centurionsAdvance(3),
                single(new ResolveCrisisCardEvent(CrisisCard.DETENTE))));
        chooseBottom(CrisisCard.DETENTE);
        playOut();
        assertEquals(Ending.GALACTICA_BOARDED, end().ending());
        assertEquals(List.of(Cause.of(CrisisCard.DETENTE)), end().causes());
        // the script put the centurion there
        assertEquals(List.of(), story(MomentKind.GALACTICA_BOARDED).getFirst().causes());
    }

    @Test
    void anExecutionNamesWhatItCameFrom() {
        start(all(setUp(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE),
                all(new MoveCharacterEvent(CALLANDRA_CALLY_TYROL, ARMORY), new MoveCharacterEvent(KARA_STARBUCK_THRACE, ARMORY)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN));
        engine.submit(1, new DischargeOfAFirearmEvent(1, 3));
        playOut();

        assertEquals(List.of(CharacterAbility.DISCHARGE_OF_A_FIREARM), story(MomentKind.MIRACLE_USED).stream().map(Moment::ability).toList());
        assertEquals(KARA_STARBUCK_THRACE, story(MomentKind.EXECUTED).getFirst().character());
        assertEquals(List.of(Cause.of(CharacterAbility.DISCHARGE_OF_A_FIREARM)), story(MomentKind.EXECUTED).getFirst().causes());

        start(all(setUp(), all(new MakeAdmiralEvent(WILLIAM_ADAMA), new MakePresidentEvent(LAURA_ROSLIN)),
                single(new ResolveCrisisCardEvent(CrisisCard.ASSASSINATION_PLOT)), CYLONS_WIN));
        chooseBottom(CrisisCard.ASSASSINATION_PLOT);
        playOut();

        assertEquals(WILLIAM_ADAMA, story(MomentKind.EXECUTED).getFirst().character());
        assertEquals(List.of(Cause.of(CrisisCard.ASSASSINATION_PLOT)), story(MomentKind.EXECUTED).getFirst().causes());
    }

    // "Cylon Detector" only showed the card.
    @Test
    void theNearestThingThatLedToAnExecutionIsItsCause() {
        start(all(all(new SelectCharacterEvent(1, GAIUS_BALTAR), new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent(),
                        new StackDeckEvent(DeckId.LOYALTY, List.of(LoyaltyCard.FINAL_FIVE_THEY_ARE_EXECUTED)),
                        new GiveLoyaltyCardToPlayerEvent(3, LoyaltyCard.FINAL_FIVE_THEY_ARE_EXECUTED)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN));
        engine.submit(1, new CylonDetectorEvent(1, 3));
        playOut();

        assertEquals(GAIUS_BALTAR, story(MomentKind.EXECUTED).getFirst().character());
        assertEquals(List.of(Cause.of(LoyaltyCard.FINAL_FIVE_THEY_ARE_EXECUTED)), story(MomentKind.EXECUTED).getFirst().causes());

        engine = TestEngines.start(3, 42, ObjectiveCard.IONIAN_NEBULA, new ScriptEvent(all(setUp(),
                // he draws until the disaster comes up
                all(new FillTraumaPoolEvent(9, 9, 1), new DrawTraumaEvent(1, 19)), CYLONS_WIN)));
        playOut();

        assertEquals(List.of(Cause.of(TraumaToken.DISASTER)), story(MomentKind.EXECUTED).getFirst().causes());
    }

    @Test
    void aMiracleAbilityIsToldWithTheCardItIsUsedOn() {
        start(all(setUp(SAMUEL_T_ANDERS, FELIX_GAETA), single(new ResolveCrisisCardEvent(CrisisCard.BOMB_THREAT)),
                single(new PlayerDecisionEvent<>(3, ActionEvent.class)), CYLONS_WIN));
        chooseBottom(CrisisCard.BOMB_THREAT);
        engine.submit(1, new UseRollAbilityEvent(1, CharacterAbility.LONGSHOT, null, 8));
        engine.submit(3, new CoupEvent(3));
        playOut();

        val used = story(MomentKind.MIRACLE_USED);
        assertEquals(List.of(SAMUEL_T_ANDERS, FELIX_GAETA), used.stream().map(Moment::character).toList());
        assertEquals(List.of(CharacterAbility.LONGSHOT, CharacterAbility.COUP), used.stream().map(Moment::ability).toList());
        assertEquals(List.of(List.of(Cause.of(CrisisCard.BOMB_THREAT)), List.of()), used.stream().map(Moment::causes).toList());
    }

    @Test
    void theEndTellsWhatTheHumansReached() {
        // the goal he didn't reveal costs 1 fuel, which no turn cost
        start(all(setUp(), all(new CreateLoyaltyDeckEvent(), new GiveLoyaltyCardToPlayerEvent(2, LoyaltyCard.NOT_CYLON_SELFISH)),
                single(new LoseResourceEvent(Resource.FUEL, 2)), single(new EndGameEvent())));

        assertEquals(Team.HUMANS, end().winner());
        assertEquals(Ending.OBJECTIVE_REACHED, end().ending());
        assertEquals(ObjectiveCard.KOBOL, end().objective());
        assertTrue(story(MomentKind.PERSONAL_GOAL_REVEALED).isEmpty());
        assertTrue(story(MomentKind.WORST_TURN).isEmpty());
    }

    @Test
    void theEndTellsOfTheCylonsHandicap() {
        engine = TestEngines.start(3, Randomness.seeded(42), GameOptions.builder().cylonHandicap(true).build(),
                new ScriptEvent(all(setUp(), single(new StackDeckEvent(DeckId.LOYALTY, List.of(LoyaltyCard.CYLON_SEND_TO_BRIG))),
                        single(new LoseResourceEvent(Resource.FUEL, 7)), single(new EndGameEvent()))));

        assertEquals(Team.CYLONS, end().winner());
        assertEquals(Ending.CYLON_HANDICAP, end().ending());
    }

    @Test
    void theTrialLosesTheGameWhenItLeavesNoHuman() {
        engine = TestEngines.start(3, 42, ObjectiveCard.IONIAN_NEBULA, new ScriptEvent(all(setUp(),
                all(new EliminatePlayerEvent(1), new EliminatePlayerEvent(2), new EliminatePlayerEvent(3)),
                single(new FinishTrialEvent()))));

        assertEquals(Ending.NO_HUMAN_LEFT, end().ending());
    }

    @Test
    void theWorstTurnIsToldBeforeTheEndWithAllItCost() {
        start(all(setUp(),
                all(new LoseResourceEvent(Resource.POPULATION, 2), new LoseResourceEvent(Resource.MORALE, 1),
                        new LoseResourceEvent(Resource.POPULATION, 1)),
                CYLONS_WIN));

        assertEquals(Map.of(Resource.POPULATION, 3, Resource.MORALE, 1), story(MomentKind.WORST_TURN).getFirst().losses());
        assertEquals(List.of(MomentKind.WORST_TURN, MomentKind.GAME_ENDED), report().story().stream().map(Moment::kind).toList());
    }

    // On the first red space the jump costs 3 population unless the roll is a 7 or 8.
    @Test
    void anEarlyJumpIsToldWithWhatItCost() {
        var safe = 0;
        for (long seed = 1; seed <= 12; seed++) {
            start(all(setUp(), all(new MakeAdmiralEvent(LAURA_ROSLIN), new SetJumpPreparationEvent(JumpPreparation.MINUS_3),
                            new MoveCharacterEvent(WILLIAM_ADAMA, FTL_CONTROL)),
                    single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN), seed);
            engine.submit(1, new FTLControlEvent(1));
            val isSafe = engine.view().turn().dieRoll().result() >= 7;
            playOut();

            val jump = story(MomentKind.JUMPED).getFirst();
            assertTrue(jump.early());
            assertEquals(isSafe ? Map.of() : Map.of(Resource.POPULATION, 3), jump.losses(), "seed " + seed);
            assertNull(jump.character());
            safe += isSafe ? 1 : 0;
        }
        assertTrue(safe > 0 && safe < 12, safe + " of 12 rolls");
    }

    @Test
    void aBlindJumpIsToldWithWhoMadeIt() {
        start(all(setUp(HELENA_CAIN, KARA_STARBUCK_THRACE), single(new MakeAdmiralEvent(LAURA_ROSLIN)), single(new BlindJumpEvent(1)),
                CYLONS_WIN));
        playOut();

        val jump = story(MomentKind.JUMPED).getFirst();
        assertTrue(jump.early());
        assertEquals(HELENA_CAIN, jump.character());
        assertEquals(CharacterAbility.BLIND_JUMP, jump.ability());
        assertTrue(story(MomentKind.MIRACLE_USED).isEmpty());
    }

    @Test
    void aJumpFromTheTracksEndIsntEarly() {
        start(all(setUp(),
                all(new MakeAdmiralEvent(LAURA_ROSLIN), new SetJumpPreparationEvent(JumpPreparation.MINUS_1), new IncreaseJumpPreparationEvent()),
                CYLONS_WIN));
        playOut();

        assertEquals(List.of(false), story(MomentKind.JUMPED).stream().map(Moment::early).toList());
    }

    // The nuke's line tells of the basestar, which gets none of its own.
    @Test
    void aNukeIsToldWithWhatItDid() {
        var destroyed = 0;
        for (long seed = 1; seed <= 20; seed++) {
            start(all(setUp(), single(new MakeAdmiralEvent(WILLIAM_ADAMA)),
                    all(new PlaceShipEvent(ShipType.BASESTAR, GALACTICA_SPACE_2), new PlaceShipEvent(ShipType.RAIDER, GALACTICA_SPACE_2)),
                    single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN), seed);
            engine.submit(1, new LaunchNukeEvent(1, GALACTICA_SPACE_2));
            val roll = engine.view().turn().dieRoll().result();
            playOut();

            val nuke = story(MomentKind.NUKE_LAUNCHED).getFirst();
            assertEquals(WILLIAM_ADAMA, nuke.character());
            val expected = new HashMap<ShipType, Integer>();
            // a "Critical Hit" among the two damages of a 1 or 2 destroys it too
            if (engine.view().boards().galactica().shipsInSpace(Basestar.class).isEmpty()) {
                expected.put(ShipType.BASESTAR, 1);
                destroyed++;
            }
            if (roll >= 7) {
                expected.put(ShipType.RAIDER, 1);
            }
            assertEquals(expected, nuke.destroyed(), "a roll of " + roll);
            assertEquals(roll <= 2, nuke.basestarDamaged());
            assertEquals(expected.getOrDefault(ShipType.BASESTAR, 0), statistics(1).cylonShipsDestroyed().getOrDefault(ShipType.BASESTAR, 0));
            assertEquals(roll >= 7 ? 1 : 0, statistics(1).cylonShipsDestroyed().getOrDefault(ShipType.RAIDER, 0));
            assertTrue(story(MomentKind.BASESTAR_DESTROYED).isEmpty());
            assertEquals(1, report().statistics().nukesUsed());
        }
        assertTrue(destroyed > 0 && destroyed < 20, destroyed + " of 20 nukes");
    }

    @Test
    void aNukeACardTakesAwayIsntUsed() {
        start(all(setUp(), single(new DiscardNukeTokenEvent()), CYLONS_WIN));

        assertEquals(0, report().statistics().nukesUsed());
        assertTrue(story(MomentKind.NUKE_LAUNCHED).isEmpty());
    }

    // "Weapons Control" destroys a raider on 3 or more, and whoever fires is who destroys it.
    @Test
    void aShipCountsForWhoShootsItDown() {
        var shotDown = 0;
        for (long seed = 1; seed <= 12; seed++) {
            start(all(setUp(), all(new PlaceShipEvent(ShipType.RAIDER, GALACTICA_SPACE_2), new MoveCharacterEvent(WILLIAM_ADAMA, WEAPONS_CONTROL)),
                    single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN), seed);
            engine.submit(1, new WeaponsControlEvent(1, engine.view().boards().galactica().shipsInSpace(Raider.class).getFirst().id()));
            playOut();

            val left = engine.view().boards().galactica().shipsInSpace(Raider.class).size();
            assertEquals(1 - left, statistics(1).cylonShipsDestroyed().getOrDefault(ShipType.RAIDER, 0));
            shotDown += statistics(1).cylonShipsDestroyed().getOrDefault(ShipType.RAIDER, 0);
            val dice = report().statistics().dice();
            assertEquals(1, dice.rolls());
            assertEquals(engine.view().turn().dieRoll().value(), dice.faces());
            assertEquals(0, dice.viperAttacks() + dice.raiderAttacks()); // Galactica's guns are no viper
        }
        assertTrue(shotDown > 0 && shotDown < 12, shotDown + " of 12 attacks");
    }

    @Test
    void aViperThatDestroysARaiderHits() {
        var hits = 0;
        for (long seed = 1; seed <= 12; seed++) {
            start(all(setUp(KARA_STARBUCK_THRACE, WILLIAM_ADAMA), single(new SetUpGalacticaEvent()),
                    all(new PlaceShipEvent(ShipType.RAIDER, GALACTICA_SPACE_2),
                            new LaunchViperEvent(1, ShipType.VIPER, GALACTICA_SPACE_2, KARA_STARBUCK_THRACE, null)),
                    single(new PlayerDecisionEvent<>(1, ActivateViperEvent.class)), CYLONS_WIN), seed);
            val area = engine.view().boards().galactica().shipsIn(GALACTICA_SPACE_2, Ship.class);
            val viper = area.stream().filter(ship -> ship instanceof Viper piloted && piloted.pilot() != null).mapToInt(Ship::id).findFirst().orElseThrow();
            val raider = area.stream().filter(Raider.class::isInstance).mapToInt(Ship::id).findFirst().orElseThrow();
            engine.submit(1, new ActivateViperEvent(1, ViperActivation.attack(viper, raider)));
            playOut();

            val dice = report().statistics().dice();
            assertEquals(1, dice.viperAttacks());
            assertEquals(statistics(1).cylonShipsDestroyed().getOrDefault(ShipType.RAIDER, 0), dice.viperHits());
            hits += dice.viperHits();
        }
        assertTrue(hits > 0 && hits < 12, hits + " of 12 attacks");
    }

    // A heavy raider whose centurion boards goes back to the supply, as a destroyed one does.
    @Test
    void theBoardingOfGalacticaIsToldOnceWithTheFurthestStep() {
        start(all(setUp(), single(new PlaceCenturionsEvent(1)), centurionsAdvance(2), single(new PlaceCenturionsEvent(1)), CYLONS_WIN));

        assertEquals(List.of(BoardingParty.POSITION_2), story(MomentKind.GALACTICA_BOARDED).stream().map(Moment::furthest).toList());

        start(all(setUp(), single(new PlaceShipEvent(ShipType.HEAVY_RAIDER, GALACTICA_SPACE_2)), centurionsAdvance(1), CYLONS_WIN));
        playOut();

        assertEquals(List.of(BoardingParty.START), story(MomentKind.GALACTICA_BOARDED).stream().map(Moment::furthest).toList());
        assertEquals(0, sum(statistics -> total(statistics.cylonShipsDestroyed())));
    }

    @Test
    void aRevealedPersonalGoalIsTold() {
        start(all(setUp(),
                all(new CreateLoyaltyDeckEvent(), new GiveLoyaltyCardToPlayerEvent(1, LoyaltyCard.NOT_CYLON_SELF_DESTRUCTION),
                        new MoveCharacterEvent(WILLIAM_ADAMA, SICKBAY)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN));
        engine.submit(1, new RevealPersonalGoalEvent(1, LoyaltyCard.NOT_CYLON_SELF_DESTRUCTION, List.of()));
        playOut();

        val goal = story(MomentKind.PERSONAL_GOAL_REVEALED).getFirst();
        assertEquals(WILLIAM_ADAMA, goal.character());
        assertEquals(LoyaltyCard.NOT_CYLON_SELF_DESTRUCTION, goal.loyaltyCard());
        assertEquals(1, statistics(1).personalGoalsRevealed());
    }

    // The end of the game reveals the Motive Cards it can, which tells nothing of the play.
    @Test
    void onlyAMotiveCardRevealedInTheGameIsTold() {
        engine = TestEngines.start(4, Randomness.seeded(42), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, CAPRICA_SIX), new SelectCharacterEvent(2, KARA_STARBUCK_THRACE),
                        new SelectCharacterEvent(3, WILLIAM_ADAMA), new SelectCharacterEvent(4, LAURA_ROSLIN),
                        new StackDeckEvent(DeckId.MOTIVE, List.of(MotiveCard.END_THE_CHASE, MotiveCard.MAKE_AN_ALLY)),
                        new DrawMotiveCardsEvent(1), new DamageLocationEvent(FTL_CONTROL)),
                single(new PlayerDecisionEvent<>(2, ActionEvent.class)), CYLONS_WIN)));
        engine.submit(1, new RevealMotiveCardEvent(1, MotiveCard.END_THE_CHASE));
        playOut();

        assertEquals(List.of(MotiveCard.END_THE_CHASE), story(MomentKind.MOTIVE_CARD_REVEALED).stream().map(Moment::motiveCard).toList());
        assertEquals(1, statistics(1).motiveCardsRevealed());
    }

    @Test
    void theReportTellsSinceWhenAPlayerIsACylon() {
        start(all(setUp(), single(new GiveLoyaltyCardToPlayerEvent(3, LoyaltyCard.CYLON_DAMAGE_GALACTICA)), CYLONS_WIN));

        assertEquals(Arrays.asList(null, null, 0), report().players().stream().map(PlayerReport::cylonSinceTurn).toList());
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

    // "Desolate Moon" leaves the fleet at 3 distance, so the jump crosses the Kobol Objective's 4.
    @Test
    void theSleeperAgentPhaseIsToldAfterTheJumpThatStartsIt() {
        start(all(setUp(), single(new AddReachedDestinationEvent(DestinationCard.DESOLATE_MOON)),
                all(new MakeAdmiralEvent(LAURA_ROSLIN), new SetJumpPreparationEvent(JumpPreparation.MINUS_1), new IncreaseJumpPreparationEvent()),
                CYLONS_WIN));
        playOut();

        val kinds = report().story().stream().map(Moment::kind).toList();
        val jump = story(MomentKind.JUMPED).getLast();
        assertEquals(MomentKind.SLEEPER_AGENT_PHASE, kinds.get(kinds.lastIndexOf(MomentKind.JUMPED) + 1));
        assertEquals(List.of(jump.distance()), story(MomentKind.SLEEPER_AGENT_PHASE).stream().map(Moment::distance).toList());
        assertTrue(jump.distance() >= 4);
    }

    @Test
    void aPassedMissionIsTold() {
        val politics = IntStream.range(0, 5).mapToObj(i -> new SkillCard(5, CONSOLIDATE_POWER)).toList();
        playMission(MissionCard.DIGGING_UP_THE_PAST, politics);

        val completed = story(MomentKind.MISSION_COMPLETED).getFirst();
        assertEquals(MissionCard.DIGGING_UP_THE_PAST, completed.mission());
        assertEquals(1, completed.distance());
        assertEquals(Map.of(MissionOutcome.PASSED, 1), missions());
    }

    @Test
    void aFailedMissionIsntToldButCylonCivilWarIs() {
        playMission(MissionCard.RESCUE_HERA, List.of());
        assertTrue(story(MomentKind.MISSION_COMPLETED).isEmpty());
        assertEquals(Map.of(MissionOutcome.FAILED, 1), missions());

        playMission(MissionCard.CYLON_CIVIL_WAR, List.of());
        assertEquals(List.of(Allegiance.CYLON), story(MomentKind.CYLON_CIVIL_WAR).stream().map(Moment::allegiance).toList());
        assertTrue(story(MomentKind.MISSION_COMPLETED).isEmpty());
    }

    @Test
    void theCylonShipsAPassedMissionRemovesArentLost() {
        start(all(setUp(), single(new SetUpGalacticaEvent()),
                all(new AttackOnTheColonyPassEvent(), new DrawAndDestroyCivilianShipsEvent(1)), CYLONS_WIN));

        assertEquals(1, engine.view().removedComponents().items().stream().filter(Basestar.class::isInstance).count());
        assertEquals(Map.of(ShipType.CIVILIAN, 1), report().statistics().shipsLost());
    }

    // At the start of the track there is nothing to lose.
    @Test
    void onlyASuccessfulStepBackLosesJumpPreparation() {
        start(all(setUp(),
                all(new DecreaseJumpPreparationEvent(), new IncreaseJumpPreparationEvent(), new DecreaseJumpPreparationEvent()),
                CYLONS_WIN));

        assertEquals(1, report().statistics().jumpPreparationLost());
    }

    // "Riots" comes with the jump icon and without it.
    @Test
    void anEngineRoomActivationGivesAJumpIconOnlyToACardWithoutOne() {
        activateEngineRoomFor(CrisisCard.RIOTS_NO_JUMP);
        assertEquals(1, report().statistics().engineRoomActivations());
        assertEquals(1, report().statistics().jumpIconsGiven());

        activateEngineRoomFor(CrisisCard.RIOTS_JUMP);
        assertEquals(1, report().statistics().engineRoomActivations());
        assertEquals(0, report().statistics().jumpIconsGiven());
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
        assertEquals(0, total(statistics(2).skillCardsPlayed()));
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
        assertARerollCounts(UseRollAbilityEvent.use(1, CharacterAbility.ECO_OFFICER), seed -> start(all(
                setUp(KARL_HELO_AGATHON, KARA_STARBUCK_THRACE), single(new KeepTabsOnVisitorFailEvent()), CYLONS_WIN), seed));
    }

    // His attack on the occupation forces destroys one on a 5 or more.
    @Test
    void maximumFirepowerChangesARollAsARerollDoes() {
        val firepower = new SkillCard(3, MAXIMUM_FIREPOWER);
        assertARerollCounts(PlayInterruptCardEvent.play(1, firepower), seed ->
                engine = TestEngines.start(3, seed, ObjectiveCard.NEW_CAPRICA, new ScriptEvent(all(setUp(),
                        all(new SetUpGalacticaEvent(), new SetUpNewCapricaEvent(), new NewCapricaPhaseEvent()),
                        all(new SetOccupationForcesEvent(SHIPYARD, 1), new MoveCharacterEvent(WILLIAM_ADAMA, SHIPYARD),
                                new GiveSkillCardEvent(1, firepower)),
                        single(new AttackOccupationForcesEvent(1)), CYLONS_WIN))));
    }

    // player 1 rerolls a roll that comes to the same up to a 4, and from a 5
    private void assertARerollCounts(Event reroll, LongConsumer start) {
        var changed = 0;
        for (long seed = 1; seed <= 20; seed++) {
            start.accept(seed);
            val first = engine.view().turn().dieRoll().value();
            engine.submit(1, reroll);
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

    // Gaeta rerolls, and Anders chooses the result of the new roll: his choice counts once, the reroll by the first face.
    // The +2 of the "Strategic Planning" on the first roll changes nothing, as nothing modifies the 8.
    @Test
    void aFaceChosenInsteadOfARerollCountsOnce() {
        for (long seed = 1; seed <= 8; seed++) {
            val planning = new SkillCard(1, STRATEGIC_PLANNING);
            start(all(setUp(SAMUEL_T_ANDERS, FELIX_GAETA), single(new GiveSkillCardEvent(2, planning)),
                    all(new OpenInterruptWindowEvent(new BeforeDieRoll(new RollFor(RollKind.OTHER, List.of(7), null), 1)),
                            new RollDieEvent(), new OpenInterruptWindowEvent(new AfterFtlControlRoll())),
                    CYLONS_WIN), seed);
            engine.submit(2, PlayInterruptCardEvent.play(2, planning));
            engine.submit(1, UseRollAbilityEvent.pass(1)); // beside the card, and again once it has resolved
            engine.submit(1, UseRollAbilityEvent.pass(1));
            val first = engine.view().turn().dieRoll().result();
            engine.submit(3, UseRollAbilityEvent.use(3, CharacterAbility.FTL_OPERATOR));
            engine.submit(1, new UseRollAbilityEvent(1, CharacterAbility.LONGSHOT, null, 8));

            assertEquals(1, statistics(1).rollsChanged());
            assertEquals(0, statistics(2).rollsChanged());
            assertEquals(first < 7 ? 1 : 0, statistics(3).rollsChanged(), "a first result of " + first);
        }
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

    // William Adama (Admiral) acts on the "Engine Room", and the Crisis step draws the card.
    private void activateEngineRoomFor(CrisisCard card) {
        val second = new SkillCard(2, CALCULATIONS);
        start(all(setUp(),
                all(new MakeAdmiralEvent(WILLIAM_ADAMA), new MoveCharacterEvent(WILLIAM_ADAMA, ENGINE_ROOM),
                        new GiveSkillCardEvent(1, CALCULATIONS_1), new GiveSkillCardEvent(1, second)),
                single(new StackCrisisCardEvent(card)),
                single(new ActionStepEvent()), single(new CrisisStepEvent()), single(new PrepareForJumpStepEvent()),
                CYLONS_WIN));
        engine.choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class)));
        engine.submit(1, new EngineRoomEvent(1, CALCULATIONS_1, second));
        playOut();
    }

    private void chooseBottom(CrisisCard card) {
        assertInstanceOf(AwaitingChoice.class, engine.pendingInput().orElseThrow());
        val chooser = ((AwaitingChoice) engine.pendingInput().orElseThrow()).player();
        engine.choose(chooser, single(new ChooseCrisisSectionEvent(chooser, card, Section.BOTTOM)));
    }

    private static Followup centurionsAdvance(int steps) {
        return all(Stream.generate(ActivateHeavyRaidersAndCenturionsEvent::new).limit(steps).toArray(Event[]::new));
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
        engine = TestEngines.start(3, Randomness.seeded(seed), ALL_LOYALTY_CARDS, new ScriptEvent(script));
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

    private Map<MissionOutcome, Integer> missions() {
        return GameTally.of(engine.journal().entries(), SeatHolders.UNKNOWN).orElseThrow().site().missions();
    }

    private int sum(ToIntFunction<PlayerStatistics> statistic) {
        return report().players().stream().map(PlayerReport::statistics).mapToInt(statistic).sum();
    }

    private Moment end() {
        return story(MomentKind.GAME_ENDED).getFirst();
    }

    private List<Moment> story(MomentKind kind) {
        return report().story().stream().filter(moment -> moment.kind() == kind).toList();
    }

    private List<Event> scopesOpened() {
        return GameReportTest.scopesOpened(engine);
    }
}
