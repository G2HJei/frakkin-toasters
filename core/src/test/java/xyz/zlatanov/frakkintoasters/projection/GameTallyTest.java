package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.RunEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpGalacticaEvent;
import xyz.zlatanov.frakkintoasters.engine.SetUpNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.engine.StackDeckEvent;
import xyz.zlatanov.frakkintoasters.engine.StackDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.MissionFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.TraumaFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.DamageHumanFighterEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DischargeOfAFirearmEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.EndInfiltrationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.LaunchScoutEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PresidentsOfficeEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetInfiltrateEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CreateLoyaltyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DestroyOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DestroyStackedShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.GalacticaReturnsEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.LeaveNewCapricaEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.NewCapricaPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PrepareCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.ChangeResourceEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveLoyaltyCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.event.turn.StartTurnEvent;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Ending;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.projection.GameTally.Side;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.CylonOrigin;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.ExecutionMeans;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.Reveal;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingInt;
import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.engine.TestEngines.ALL_LOYALTY_CARDS;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DAMAGE_GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;

/**
 * What a finished game adds to the statistics: scripted games of 3 players, where player 1 is the current player and player
 * 2 Laura Roslin, then random ones against their journals.
 */
public class GameTallyTest {

    private static final Followup  CYLONS_WIN = single(new CylonsWinEvent());
    private static final Followup  END_GAME   = single(new EndGameEvent());
    private static final SkillCard ORDER      = new SkillCard(3, EXECUTIVE_ORDER);
    private static final SkillCard SCOUT      = new SkillCard(1, LAUNCH_SCOUT);
    private static final SkillCard RESEARCH   = new SkillCard(3, SCIENTIFIC_RESEARCH);
    private static final Followup  ACT        = single(new PlayerDecisionEvent<>(1, ActionEvent.class));
    private static final Followup  TITLES     = all(new MakePresidentEvent(LAURA_ROSLIN), new MakeAdmiralEvent(KARA_STARBUCK_THRACE),
            new MakeCagEvent(KARA_STARBUCK_THRACE));
    private static final int       INPUT_CAP  = 5_000;

    private GameEngine engine;

    // Ann draws, then Bob takes her seat over, draws and goes to "Sickbay": the seat did it all.
    @Test
    void whatASeatDoesCountsForWhoeverHoldsItThen() {
        val ann = 7L;
        val bob = 8L;
        start(all(setUp(WILLIAM_ADAMA), single(new DrawSkillCardsOfColorEvent(1, LEADERSHIP, 2)),
                Followup.one(new NoOpEvent(1), new SendToSickbayEvent(1)),
                all(new DrawSkillCardsOfColorEvent(1, TACTICS, 1), new SendToSickbayEvent(1)), CYLONS_WIN));
        val handedOver = engine.journal().entries().size();
        engine.choose(1, single(new NoOpEvent(1)));

        val tally = GameTally.of(engine.journal().entries(), (player, entry) -> player != 1 ? null : entry < handedOver ? ann : bob)
                .orElseThrow();

        assertEquals(Set.of(ann, bob), tally.play().keySet());
        val anns = tally.play().get(ann);
        val bobs = tally.play().get(bob);
        assertEquals(Map.of(LEADERSHIP, 2), anns.skillCardsDrawn());
        assertEquals(0, anns.sentToSickbay());
        assertEquals(Map.of(CharacterType.MILITARY_LEADER, 1), anns.startingTypes());
        assertEquals(Map.of(TACTICS, 1), bobs.skillCardsDrawn());
        assertEquals(1, bobs.sentToSickbay());
        // he chose no character, but plays the one he took over
        assertEquals(Map.of(), bobs.startingTypes());
        assertEquals(Map.of(WILLIAM_ADAMA, 1), anns.characters());
        assertEquals(Map.of(WILLIAM_ADAMA, 1), bobs.characters());
        val seat = tally.report().players().getFirst().statistics();
        assertEquals(Map.of(LEADERSHIP, 2, TACTICS, 1), seat.skillCardsDrawn());
        assertEquals(1, seat.sentToSickbay());
        assertEquals(Map.of(WILLIAM_ADAMA, 1), seat.characters());
    }

    @Test
    void aCardPlayedForItsTextCountsWhereverItIsPlayed() {
        val planning = new SkillCard(1, STRATEGIC_PLANNING);
        start(all(setUp(GAIUS_BALTAR_ALT),
                single(new StackDestinyDeckEvent(List.of(new SkillCard(1, CONSOLIDATE_POWER), SCOUT))),
                all(new GiveSkillCardEvent(1, ORDER), new GiveSkillCardEvent(2, RESEARCH), new GiveSkillCardEvent(3, planning)),
                all(single(new KeepTabsOnVisitorFailEvent()), ACT), CYLONS_WIN));

        engine.submit(3, PlayInterruptCardEvent.play(3, planning)); // on the die roll
        engine.submit(1, new AdmiralsQuartersEvent(1, 3));
        engine.submit(2, new PlayCardsBeforeSkillCheckEvent(2, List.of(RESEARCH)));
        engine.submit(3, new PlayCardsBeforeSkillCheckEvent(3));
        engine.submit(1, new PlayCardsBeforeSkillCheckEvent(1));
        engine.submit(2, new PlayCardsIntoSkillCheckEvent(2, List.of()));
        engine.submit(3, new PlayCardsIntoSkillCheckEvent(3, List.of()));
        engine.submit(1, new PlayCardsIntoSkillCheckEvent(1, List.of(ORDER)));
        playOut();

        assertEquals(Map.of(STRATEGIC_PLANNING, 1), play(3).skillCardsPlayed());
        assertEquals(Map.of(SCIENTIFIC_RESEARCH, 1), play(2).skillCardsPlayed());
        assertEquals(Map.of(ENGINEERING, 1), play(2).cardsBeforeChecks());
        assertEquals(Map.of(), play(2).cardsIntoChecks());
        assertEquals(Map.of(), play(1).skillCardsPlayed());
        assertEquals(Map.of(LEADERSHIP, 1), play(1).cardsIntoChecks());
        val face = engine.journal().facts().stream().filter(GameFact.DieRolled.class::isInstance)
                .map(GameFact.DieRolled.class::cast).findFirst().orElseThrow().value();
        assertEquals(Map.of(face, 1), play(1).dieRolls());
        assertEquals(Map.of(ADMIRALS_QUARTERS, 1), play(1).locationsActivated());
        assertEquals(Map.of(), play(1).locationChecksPassed()); // 3 + 1 - 1 of 7
        assertEquals(1, tally().site().destinyForChecks());
        assertEquals(1, tally().site().destinyAgainstChecks());
        assertEquals(Map.of(SkillCheckResult.FAIL, 1), tally().game().skillChecks());
        assertEquals(Map.of(), tally().site().condemned());
    }

    @Test
    void aPassedCheckCountsForWhoActivatedTheLocation() {
        val cards = List.of(new SkillCard(4, EXECUTIVE_ORDER), new SkillCard(5, EXECUTIVE_ORDER));
        start(all(setUp(GAIUS_BALTAR_ALT),
                single(new StackDestinyDeckEvent(List.of(new SkillCard(1, CONSOLIDATE_POWER), SCOUT))),
                all(cards.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(Event[]::new)),
                single(new SendToBrigEvent(2)), ACT, CYLONS_WIN));

        engine.submit(1, new AdmiralsQuartersEvent(1, 3));
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player));
        }
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, player == 1 ? cards : List.of()));
        }
        playOut();

        assertEquals(Map.of(ADMIRALS_QUARTERS, 1), play(1).locationChecksPassed());
        assertEquals(1, play(3).brigByVote());
        assertEquals(0, play(3).brigOtherwise());
        assertEquals(0, play(2).brigByVote());
        assertEquals(1, play(2).brigOtherwise());
    }

    @Test
    void thePlayersSentToTheBrigByAVoteCountAsCylonsOrNot() {
        val cards = List.of(new SkillCard(4, EXECUTIVE_ORDER), new SkillCard(5, EXECUTIVE_ORDER));
        for (val cylon : List.of(true, false)) {
            start(all(setUp(GAIUS_BALTAR_ALT),
                    single(new StackDestinyDeckEvent(List.of(new SkillCard(1, CONSOLIDATE_POWER), SCOUT))),
                    all(cards.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(Event[]::new)),
                    cylon ? single(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)) : Followup.NONE, ACT, CYLONS_WIN));
            engine.submit(1, new AdmiralsQuartersEvent(1, 3));
            for (val player : List.of(2, 3, 1)) {
                engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player));
            }
            for (val player : List.of(2, 3, 1)) {
                engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, player == 1 ? cards : List.of()));
            }
            playOut();

            assertEquals(Map.of(SkillCheckResult.PASS, 1), tally().game().skillChecks());
            assertEquals(Map.of(ADMIRALS_QUARTERS, 1), tally().site().condemned());
            assertEquals(cylon ? Map.of(ADMIRALS_QUARTERS, 1) : Map.of(), tally().site().condemnedCylons());
        }
    }

    // A viper with nobody in it is only damaged, and so is one its pilot landed before.
    @Test
    void onlyAPilotInHisFighterIsShotDown() {
        start(all(setUp(WILLIAM_ADAMA), single(new SetUpGalacticaEvent()),
                all(new LaunchViperEvent(3, ShipType.VIPER, GALACTICA_SPACE_2, KARA_STARBUCK_THRACE, null),
                        new LaunchViperEvent(1, ShipType.VIPER, GALACTICA_SPACE_4)),
                single(new PlayerDecisionEvent<>(1, RunEvent.class))));
        val vipers = engine.view().boards().galactica().shipsInSpace(HumanFighterView.class);
        val piloted = vipers.stream().filter(viper -> viper.pilot() != null).findFirst().orElseThrow();
        vipers.stream().filter(viper -> viper.pilot() == null).forEach(viper -> run(new DamageHumanFighterEvent(viper.id())));
        run(new DamageHumanFighterEvent(piloted.id()));
        run(new LaunchViperEvent(3, ShipType.VIPER, GALACTICA_SPACE_2, KARA_STARBUCK_THRACE, null));
        run(new SendToBrigEvent(3));
        run(new CylonsWinEvent());

        assertEquals(1, play(3).shotDown());
        assertEquals(0, play(1).shotDown());
        assertEquals(vipers.size(), tally().site().vipersDamaged());
    }

    // The only turn that starts: with a resource at 0 the Cylons win as it ends.
    @Test
    void aTurnCountsForWhoHoldsATitleAsItStarts() {
        start(all(setUp(WILLIAM_ADAMA), TITLES,
                all(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA), new ChangeResourceEvent(Resource.FUEL, -8)),
                single(new StartTurnEvent())));
        playOut();

        assertEquals(1, tally().report().turns());
        assertEquals(Map.of(Title.ADMIRAL, 1, Title.CAG, 1), play(3).turnsWithTitle());
        assertEquals(play(3).turnsWithTitle(), play(3).turnsWithTitleHidden());
        assertEquals(Map.of(Title.PRESIDENT, 1), play(2).turnsWithTitle());
        assertEquals(Map.of(), play(2).turnsWithTitleHidden());
    }

    @Test
    void theEndTellsHowTheHumansLostAndHowManyPlayed() {
        start(all(setUp(WILLIAM_ADAMA), all(new LoseResourceEvent(Resource.MORALE, 10), new LoseResourceEvent(Resource.FOOD, 10)), CYLONS_WIN));
        assertEquals(Map.of(Ending.RESOURCES_DEPLETED, 1), tally().game().humansLostBy());
        assertEquals(Map.of(Resource.FOOD, 1, Resource.MORALE, 1), tally().game().ranOut());
        assertEquals(Map.of(3, 1), tally().game().playerCounts());
        assertEquals(Map.of(), tally().game().humanWinsByPlayerCount());

        start(all(setUp(WILLIAM_ADAMA), END_GAME));
        assertEquals(Map.of(), tally().game().humansLostBy());
        assertEquals(Map.of(), tally().game().ranOut());
        assertEquals(Map.of(3, 1), tally().game().humanWinsByPlayerCount());
    }

    @Test
    void theTrialCountsWhomItEliminatesByTheirSide() {
        engine = TestEngines.start(4, Randomness.seeded(42), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new SelectCharacterEvent(4, SHARON_ATHENA_AGATHON)),
                single(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)),
                all(new EliminatePlayerEvent(2), new EliminatePlayerEvent(3), new EliminatePlayerEvent(4)), CYLONS_WIN)));
        playOut();

        assertEquals(Map.of(Side.HUMAN, 1, Side.CYLON, 1, Side.CYLON_LEADER, 1), tally().site().eliminated());
        assertEquals(1, play(3).eliminated());
        assertEquals(Map.of(), tally().seats().get(1).eliminated());
        assertEquals(Map.of(Side.HUMAN, 1), tally().seats().get(2).eliminated());
        assertEquals(Map.of(Side.CYLON, 1), tally().seats().get(3).eliminated());
        assertEquals(Map.of(Side.CYLON_LEADER, 1), tally().seats().get(4).eliminated());
    }

    // The "Medical Center" is the "Resurrection Ship" too while Galactica is away (rule 9.8.3).
    @Test
    void theMedicalCenterCountsAsSickbayButForACylonWhoResurrects() {
        engine = onNewCaprica(4, all(setUp(CAPRICA_SIX),
                        all(new SelectCharacterEvent(4, SAUL_TIGH), new MoveCharacterEvent(CAPRICA_SIX, HUMAN_FLEET), new HumanFleetInfiltrateEvent(1, COMMAND),
                                new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA))),
                // a second time changes nothing, as she is there already
                all(new SendToSickbayEvent(2), new SendToSickbayEvent(2), new EndInfiltrationEvent(1)),
                single(new RevealCylonEvent(3, CYLON_DAMAGE_GALACTICA)),
                CYLONS_WIN);
        playOut();

        val board = engine.view();
        List.of(CAPRICA_SIX, LAURA_ROSLIN, KARA_STARBUCK_THRACE)
                .forEach(character -> assertEquals(Optional.of(MEDICAL_CENTER), board.locate(character)));
        assertEquals(List.of(0, 1, 0, 0), Stream.of(1, 2, 3, 4).map(player -> play(player).sentToSickbay()).toList());
    }

    @Test
    void aTurnBegunInDetentionOrTheMedicalCenterIsNotCounted() {
        for (val send : List.of(new SendToBrigEvent(1), new SendToSickbayEvent(1))) {
            // the only turn: with a resource at 0 the Cylons win as it ends
            engine = onNewCaprica(3, all(setUp(WILLIAM_ADAMA), TITLES), all(send, new ChangeResourceEvent(Resource.FUEL, -8)),
                    single(new StartTurnEvent()));
            playOut();

            assertEquals(1, tally().report().turns());
            assertEquals(0, play(1).turnsStartedInBrig() + play(1).turnsStartedInSickbay());
            assertTrue((send instanceof SendToBrigEvent ? play(1).brigOtherwise() : play(1).sentToSickbay()) > 0);
        }
    }

    private static GameEngine onNewCaprica(int players, Followup setUp, Followup... then) {
        val script = new ArrayList<Followup>(List.of(setUp, all(new SetUpGalacticaEvent(), new SetUpNewCapricaEvent()),
                single(new NewCapricaPhaseEvent())));
        script.addAll(List.of(then));
        return TestEngines.start(players, 42, ObjectiveCard.NEW_CAPRICA, new ScriptEvent(all(script.toArray(Followup[]::new))));
    }

    // Galactica's leaving destroys what is left on both stacks.
    @Test
    void newCapricaCountsItsShipsAndTheOccupationForcesDestroyed() {
        engine = TestEngines.start(3, 42, ObjectiveCard.NEW_CAPRICA, new ScriptEvent(all(setUp(WILLIAM_ADAMA), TITLES,
                all(new SetUpGalacticaEvent(), new SetUpNewCapricaEvent()),
                single(new DrawAndDestroyCivilianShipsEvent(1)),
                single(new NewCapricaPhaseEvent()),
                all(new PrepareCivilianShipEvent(1), new PrepareCivilianShipEvent(1), new DestroyStackedShipEvent(),
                        new SetOccupationForcesEvent(SHIPYARD, 1), new DestroyOccupationForceEvent(1, SHIPYARD)),
                single(new PlayerDecisionEvent<>(1, RunEvent.class)))));
        assertEquals(ObjectiveCard.NEW_CAPRICA, engine.view().objective());
        run(new GalacticaReturnsEvent());
        while (engine.pendingInput().orElseThrow() instanceof AwaitingChoice(var player, var options)) {
            engine.choose(player, options.iterator().next());
        }
        val board = engine.view().boards().newCaprica();
        val left = board.lockedShips().size() + board.preparedShips().size();
        run(new LeaveNewCapricaEvent());
        playOut();

        val site = tally().site();
        assertEquals(2, site.shipsPrepared());
        assertEquals(1 + left, site.shipsLostOnNewCaprica());
        assertEquals(2 + left, site.shipsLost().get(ShipType.CIVILIAN));
        assertEquals(1, site.occupationForcesDestroyed());
    }

    // "Terminal Illness" makes the location's event run twice, for its cost and for its action.
    @Test
    void anActionWithACostIsOneActivation() {
        val cards = List.of(SCOUT, new SkillCard(2, LAUNCH_SCOUT));
        start(all(all(new SelectCharacterEvent(1, LAURA_ROSLIN), new SelectCharacterEvent(2, SAUL_TIGH),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)),
                all(cards.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(Event[]::new)),
                single(new MoveCharacterEvent(LAURA_ROSLIN, PRESIDENTS_OFFICE)), ACT, CYLONS_WIN));
        engine.submit(1, new PresidentsOfficeEvent(1));
        engine.submit(1, new DiscardSkillCardsEvent(1, cards));
        playOut();

        assertEquals(Map.of(PRESIDENTS_OFFICE, 1), play(1).locationsActivated());
        assertEquals(1, play(1).abilitiesUsed().get(CharacterAbility.TERMINAL_ILLNESS));
        assertEquals(2, play(1).skillCardsDiscarded());
    }

    @Test
    void aNegativeAbilityCountsWhenItTakesEffect() {
        // Saul Tigh's only card as a turn starts, the only turn: with a resource at 0 the Cylons win as it ends
        start(all(setUp(SAUL_TIGH), TITLES, all(new GiveSkillCardEvent(1, SCOUT), new ChangeResourceEvent(Resource.FUEL, -8)),
                single(new StartTurnEvent())));
        while (engine.view().player(1).skillCards().cards().contains(SCOUT)) {
            GameReportTest.answerNext(engine, new Random(1));
        }
        playOut();
        assertEquals(1, play(1).abilitiesUsed().get(CharacterAbility.ALCOHOLIC));

        // Dee, as the morale comes down to 2
        start(all(setUp(ANASTASIA_DEE_DUALLA), single(new LoseResourceEvent(Resource.MORALE, 8)), CYLONS_WIN));
        playOut();
        assertEquals(1, play(1).abilitiesUsed().get(CharacterAbility.EMOTIONALLY_FRAGILE));
        assertEquals(Map.of(ExecutionMeans.EMOTIONALLY_FRAGILE, 1), play(1).executions());

        start(all(all(new SelectCharacterEvent(1, GAIUS_BALTAR), new SelectCharacterEvent(2, WILLIAM_ADAMA),
                new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateLoyaltyDeckEvent()), CYLONS_WIN));
        playOut();
        assertEquals(1, play(1).abilitiesUsed().get(CharacterAbility.COWARD));

        // his Mutiny Card comes through his own "Necessary Steps"
        start(all(all(new SelectCharacterEvent(1, TOM_ZAREK_ALT), new SelectCharacterEvent(2, LAURA_ROSLIN),
                new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)), CYLONS_WIN));
        playOut();
        assertEquals(1, play(1).abilitiesUsed().get(CharacterAbility.DISREPUTABLE));

        // the first card says "random" itself, for the second "Headstrong" does
        start(all(all(new SelectCharacterEvent(1, LEE_APOLLO_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, WILLIAM_ADAMA)),
                all(new GiveSkillCardEvent(1, SCOUT), new GiveSkillCardEvent(1, new SkillCard(2, LAUNCH_SCOUT)),
                        new DiscardRandomSkillCardsEvent(1, 1), new DiscardRandomSkillCardsEvent(1, 1, true)), CYLONS_WIN));
        playOut();
        assertEquals(1, play(1).abilitiesUsed().get(CharacterAbility.HEADSTRONG));
    }

    @Test
    void anExecutionNamesItsMeans() {
        start(all(setUp(CALLANDRA_CALLY_TYROL), ACT, CYLONS_WIN));
        engine.submit(1, new DischargeOfAFirearmEvent(1, 3));
        playOut();
        assertEquals(Map.of(ExecutionMeans.DISCHARGE_OF_A_FIREARM, 1), play(3).executions());
        assertEquals(Map.of(), play(1).executions());
        // his next character is one more he played, and only the first is his start's
        assertEquals(2, total(play(3).characters()));
        assertEquals(1, total(play(3).startingTypes()));

        start(all(setUp(WILLIAM_ADAMA), TITLES,
                single(new ResolveCrisisCardEvent(CrisisCard.ASSASSINATION_PLOT)), CYLONS_WIN));
        playOut();
        assertTrue(total(play(3).executions()) == play(3).executions().getOrDefault(ExecutionMeans.CRISIS, 0));
    }

    @Test
    void aCylonRevealsInTheBrigOrOutside() {
        for (val inBrig : List.of(true, false)) {
            start(all(setUp(WILLIAM_ADAMA), single(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)),
                    inBrig ? single(new SendToBrigEvent(3)) : Followup.NONE, single(new RevealCylonEvent(3, CYLON_DAMAGE_GALACTICA)),
                    CYLONS_WIN));
            playOut();

            assertEquals(Map.of(inBrig ? Reveal.IN_BRIG : Reveal.OUTSIDE_BRIG, 1), play(3).revealed());
            assertEquals(Map.of(CylonOrigin.DEALT_LATER, 1), play(3).becameCylon());
            assertEquals(0, tally().seats().get(3).wonUnrevealed());
        }

        start(all(setUp(WILLIAM_ADAMA), single(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)), CYLONS_WIN));
        assertEquals(Map.of(), play(3).revealed());
        assertEquals(1, tally().seats().get(3).wonUnrevealed());
        assertEquals(Map.of(Side.CYLON, 1), tally().seats().get(3).won());
        assertEquals(Map.of(KARA_STARBUCK_THRACE, 1), tally().seats().get(3).wonWith());
        assertEquals(Map.of(Side.HUMAN, 1), tally().seats().get(1).lost());
    }

    @Test
    void aTitleCountsAsItChangesHands() {
        start(all(setUp(WILLIAM_ADAMA), all(new MakeAdmiralEvent(WILLIAM_ADAMA), new MakeAdmiralEvent(KARA_STARBUCK_THRACE),
                new MakePresidentEvent(LAURA_ROSLIN)), CYLONS_WIN));

        assertEquals(Map.of(Title.ADMIRAL, 1), play(1).titlesGained());
        assertEquals(Map.of(Title.ADMIRAL, 1), play(1).titlesLost());
        assertEquals(Map.of(Title.ADMIRAL, 1), play(3).titlesGained());
        assertEquals(Map.of(), play(3).titlesLost());
        assertEquals(Map.of(Title.PRESIDENT, 1), play(2).titlesGained());
    }

    // "Manipulative" gives the title to Ellen Tigh for her turn, and nobody lost it.
    @Test
    void aBorrowedTitleStaysItsHolders() {
        start(all(all(new SelectCharacterEvent(1, ELLEN_TIGH), new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)),
                all(new MakeAdmiralEvent(KARA_STARBUCK_THRACE), new MoveCharacterEvent(ELLEN_TIGH, COMMAND),
                        new MoveCharacterEvent(KARA_STARBUCK_THRACE, COMMAND)),
                single(new ManipulativeEvent(1, Title.ADMIRAL)), CYLONS_WIN));
        assertEquals(ELLEN_TIGH, engine.view().admiral());

        assertEquals(1, play(1).abilitiesUsed().get(CharacterAbility.MANIPULATIVE));
        assertEquals(Map.of(), play(1).titlesGained());
        assertEquals(Map.of(), play(3).titlesLost());
    }

    @Test
    void anEarlyJumpCostsWhoActivatesFtlControl() {
        var early = 0;
        for (long seed = 1; seed <= 8; seed++) {
            start(all(setUp(WILLIAM_ADAMA), single(new SetUpGalacticaEvent()),
                    all(new SetJumpPreparationEvent(JumpPreparation.MINUS_3), new MoveCharacterEvent(WILLIAM_ADAMA, FTL_CONTROL),
                            new MakeAdmiralEvent(WILLIAM_ADAMA)), ACT, CYLONS_WIN), seed);
            engine.submit(1, new FTLControlEvent(1));
            playOut();

            // the destination can roll another one
            val roll = engine.journal().facts().stream().filter(GameFact.DieRolled.class::isInstance)
                    .map(GameFact.DieRolled.class::cast).findFirst().orElseThrow();
            val lost = roll.value() < 7 ? 3 : 0;
            assertEquals(lost, play(1).populationLostToJumps());
            assertEquals(0, play(2).populationLostToJumps());
            early += lost;
        }
        assertTrue(early > 0 && early < 24);
    }

    @Test
    void aRaptorLostScoutingCountsForWhoLaunchedIt() {
        var lost = 0;
        for (long seed = 1; seed <= 8; seed++) {
            start(all(setUp(WILLIAM_ADAMA), single(new SetUpGalacticaEvent()), single(new GiveSkillCardEvent(1, SCOUT)), ACT, CYLONS_WIN), seed);
            val before = raptors();
            engine.submit(1, new LaunchScoutEvent(1, SCOUT));
            playOut();

            assertEquals(before - raptors(), play(1).raptorsLostScouting());
            lost += play(1).raptorsLostScouting();
        }
        assertTrue(lost > 0 && lost < 8);
    }

    // The humans win with a resource that was at 0, or lose to a Personal Goal nobody revealed.
    @Test
    void theEndTellsAComebackAndALossToThePersonalGoals() {
        start(all(setUp(WILLIAM_ADAMA), all(new LoseResourceEvent(Resource.FOOD, 8), new ChangeResourceEvent(Resource.FOOD, 2)), END_GAME));
        assertEquals(1, tally().game().humanWins());
        assertEquals(1, tally().game().comebacks());
        assertEquals(1, tally().seats().get(1).comebacks());
        assertEquals(0, tally().game().lostOnGoals());

        val goal = Arrays.stream(LoyaltyCard.values()).filter(card -> card.personalGoalResource() != null).findFirst().orElseThrow();
        val resource = goal.personalGoalResource();
        val deal = all(new StackDeckEvent(DeckId.LOYALTY, List.of(goal)), new GiveLoyaltyCardToPlayerEvent(1, goal));
        start(all(setUp(WILLIAM_ADAMA), deal, single(new LoseResourceEvent(resource, resource.startingLevel() - 1)), END_GAME));
        assertEquals(0, tally().game().humanWins());
        assertEquals(0, tally().game().comebacks());
        assertEquals(1, tally().game().lostOnGoals());
        assertEquals(1, tally().seats().get(3).lostOnGoals());

        // a resource that was gone before isn't the Personal Goals' doing
        start(all(setUp(WILLIAM_ADAMA), deal, single(new LoseResourceEvent(resource, resource.startingLevel())), END_GAME));
        assertEquals(0, tally().game().lostOnGoals());
    }

    // The counts of random games against their journals, however the seats changed hands.
    @ParameterizedTest
    @EnumSource(ObjectiveCard.class)
    void theCountsAgreeWithTheJournal(ObjectiveCard objective) {
        var finished = 0;
        var reveals = 0;
        for (long seed = 1; seed <= 8; seed++) {
            engine = GameEngine.start(5, seed, objective);
            val random = new Random(seed);
            for (int i = 0; i < INPUT_CAP && engine.view().outcome().isEmpty(); i++) {
                GameReportTest.answerNext(engine, random);
            }
            if (engine.view().outcome().isEmpty()) {
                continue;
            }
            finished++;
            val journal = engine.journal();
            val middle = journal.entries().size() / 2;
            val tally = GameTally.of(journal.entries(), (player, entry) -> entry < middle ? player : player + 10L).orElseThrow();
            val name = objective + " " + seed;

            for (val player : tally.report().players()) {
                val seat = player.statistics();
                val holders = Totals.sum(tally.play().getOrDefault((long) player.number(), PlayerStatistics.NONE),
                        tally.play().getOrDefault(player.number() + 10L, PlayerStatistics.NONE));
                assertEquals(withoutCharacters(seat), withoutCharacters(holders), name);
                val result = tally.seats().get(player.number());
                assertEquals(1, total(result.won()) + total(result.lost()), name);
                assertEquals(tally.report().winners().contains(player.number()), total(result.won()) == 1, name);
                assertEquals(1, total(seat.startingTypes()), name);
                assertTrue(total(seat.revealed()) <= total(seat.becameCylon()), name);
                assertTrue(total(seat.locationChecksPassed()) <= total(seat.locationsActivated()), name);
                for (val title : Title.values()) {
                    val held = seat.titlesGained().getOrDefault(title, 0) - seat.titlesLost().getOrDefault(title, 0);
                    assertTrue(held == 0 || held == 1, name);
                }
            }
            val all = tally.report().players().stream().map(PlayerReport::statistics).reduce(PlayerStatistics.NONE, Totals::sum);
            val facts = journal.facts();
            assertEquals(facts.stream().filter(GameFact.DieRolled.class::isInstance)
                    .collect(groupingBy(fact -> ((GameFact.DieRolled) fact).value(), summingInt(fact -> 1))), all.dieRolls(), name);
            assertEquals(facts.stream().filter(TraumaFact.TokenDrawn.class::isInstance).count(), total(all.traumaDrawn()), name);
            assertEquals(facts.stream().filter(AllyFact.AllyEncountered.class::isInstance).count(), all.alliesMet(), name);
            assertEquals(tally.report().players().stream().filter(PlayerReport::eliminated).count(), all.eliminated(), name);
            assertEquals(tally.report().story().stream().filter(moment -> moment.kind() == MomentKind.EXECUTED).count(),
                    total(all.executions()), name);
            assertEquals(0, all.executions().getOrDefault(ExecutionMeans.OTHER, 0), name);
            assertEquals(tally.report().story().stream().filter(moment -> moment.kind() == MomentKind.BRIGGED
                            || moment.kind() == MomentKind.DETAINED).count(),
                    all.brigByVote(), name);
            assertEquals(1, tally.game().games(), name);
            assertEquals(tally.report().winner() == Team.HUMANS ? 1 : 0, tally.game().humanWins(), name);
            assertEquals(Map.of(5, 1), tally.game().playerCounts(), name);
            assertEquals(1, tally.game().humanWins() + total(tally.game().humansLostBy()), name);
            assertEquals(facts.stream().filter(SkillCheckFact.ResultDetermined.class::isInstance).count(),
                    total(tally.game().skillChecks()), name);
            assertEquals(moments(tally, MomentKind.PERSONAL_GOAL_REVEALED), all.personalGoalsRevealed(), name);
            assertEquals(moments(tally, MomentKind.MOTIVE_CARD_REVEALED), all.motiveCardsRevealed(), name);
            assertEquals(all.eliminated(), total(tally.site().eliminated()), name);
            assertEquals(facts.stream().filter(MissionFact.Resolved.class::isInstance).count(), total(tally.site().missions()), name);
            assertEquals(facts.stream().filter(NewCapricaFact.ShipPrepared.class::isInstance).count(), tally.site().shipsPrepared(), name);
            assertTheStrengthsAddUp(tally, all, facts, name);
            for (val player : tally.report().players()) {
                val seat = player.statistics();
                if (total(seat.revealed()) == 1) {
                    reveals++;
                    assertEquals(player.revealedOnTurn(), seat.revealTurns(), name);
                    assertEquals(player.revealedOnTurn() - player.cylonSinceTurn(), seat.turnsHidden(), name);
                }
                seat.turnsWithTitle().forEach((title, turns) -> assertTrue(turns <= tally.report().turns()
                        && seat.turnsWithTitleHidden().getOrDefault(title, 0) <= turns, name));
            }
        }
        assertTrue(finished > 0);
        assertTrue(reveals > 0);
    }

    // The players' cards and the Destiny deck's make up every total, but for what "All Hands on Deck" adds to it.
    private static void assertTheStrengthsAddUp(GameTally tally, PlayerStatistics all, List<Fact> facts, String name) {
        if (facts.stream().anyMatch(fact -> fact instanceof SkillCheckFact.AbilityResolved(var type) && type == ALL_HANDS_ON_DECK)) {
            return;
        }
        val totals = facts.stream().filter(SkillCheckFact.TotalStrengthDetermined.class::isInstance)
                .mapToInt(fact -> ((SkillCheckFact.TotalStrengthDetermined) fact).totalStrength()).sum();
        assertEquals(totals, all.strengthForChecks() - all.strengthAgainstChecks()
                + tally.site().destinyForChecks() - tally.site().destinyAgainstChecks(), name);
    }

    private static long moments(GameTally tally, MomentKind kind) {
        return tally.report().story().stream().filter(moment -> moment.kind() == kind).count();
    }

    // Four players have one "You Are a Cylon" card, five have two, or one beside a Cylon Leader.
    @ParameterizedTest
    @ValueSource(ints = {4, 5})
    void aLoneCylonNeedsTwoCylonCardsInTheDeckAtTheStart(int players) {
        var lone = 0;
        for (long seed = 36; seed <= 49; seed++) {
            engine = GameEngine.start(players, seed);
            val random = new Random(seed);
            for (int i = 0; i < INPUT_CAP && engine.view().outcome().isEmpty(); i++) {
                GameReportTest.answerNext(engine, random);
            }
            if (engine.view().outcome().isEmpty()) {
                continue;
            }
            val shuffled = engine.journal().facts().stream()
                    .filter(DeckFact.DeckShuffled.class::isInstance)
                    .map(DeckFact.DeckShuffled.class::cast)
                    .filter(deck -> deck.deck() == DeckId.LOYALTY)
                    .findFirst().orElseThrow().drawOrder().stream()
                    .filter(card -> ((LoyaltyCard) card).isCylon()).count();
            val dealt = tally().report().players().stream().flatMap(player -> player.loyaltyCards().stream())
                    .filter(LoyaltyCard::isCylon).count();

            assertEquals(shuffled == 2 && dealt == 1 ? 1 : 0, tally().game().loneCylonGames(), "seed " + seed);
            lone += tally().game().loneCylonGames();
        }
        assertEquals(players == 5, lone > 0);
    }

    @Test
    void totalsAddUpWhateverARecordCounts() {
        val one = PlayerStatistics.builder().shotDown(2).skillCardsDrawn(Map.of(LEADERSHIP, 1, TACTICS, 2)).build();
        val other = PlayerStatistics.builder().shotDown(3).skillCardsDrawn(Map.of(TACTICS, 1)).executions(Map.of(ExecutionMeans.AIRLOCK, 1)).build();

        assertEquals(PlayerStatistics.builder().shotDown(5).skillCardsDrawn(Map.of(LEADERSHIP, 1, TACTICS, 3))
                .executions(Map.of(ExecutionMeans.AIRLOCK, 1)).build(), Totals.sum(one, other));
        assertEquals(one, Totals.sum(one, PlayerStatistics.NONE));
    }

    // both holders of a seat play its character
    private static PlayerStatistics withoutCharacters(PlayerStatistics statistics) {
        return statistics.toBuilder().characters(Map.of()).build();
    }

    private long raptors() {
        return engine.view().boards().galactica().reserves().stream().filter(Raptor.class::isInstance).count();
    }

    private static Followup setUp(Character first) {
        return all(new SelectCharacterEvent(1, first), new SelectCharacterEvent(2, LAURA_ROSLIN),
                new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent());
    }

    private void start(Followup script) {
        start(script, 42);
    }

    private void start(Followup script, long seed) {
        engine = TestEngines.start(3, Randomness.seeded(seed), ALL_LOYALTY_CARDS, new ScriptEvent(script));
    }

    private void run(Event event) {
        engine.submit(1, new RunEvent(1, single(event)));
    }

    // Whatever is still asked is answered at random, to the script's end.
    private void playOut() {
        val random = new Random(1);
        while (engine.view().outcome().isEmpty()) {
            GameReportTest.answerNext(engine, random);
        }
    }

    private GameTally tally() {
        return GameTally.of(engine.journal().entries(), SeatHolders.UNKNOWN).orElseThrow();
    }

    private PlayerStatistics play(int player) {
        return tally().report().players().get(player - 1).statistics();
    }

    public static int total(Map<?, Integer> counts) {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }
}
