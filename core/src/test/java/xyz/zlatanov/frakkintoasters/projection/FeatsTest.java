package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.CylonDetectorEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.FinishTrialEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DestroyStackedShipEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.GalacticaReturnsEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.NewCapricaPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveLoyaltyCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PlaceShipEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.engine.TestEngines.ALL_LOYALTY_CARDS;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.projection.Feat.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.AIRLOCK;
import static xyz.zlatanov.frakkintoasters.state.board.Location.COMMAND;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DAMAGE_GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.FINAL_FIVE_THEY_ARE_EXECUTED;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.LAUNCH_SCOUT;

/**
 * Scripted games of 3 players, where player 1 is the current player and player 2 Laura Roslin. The Cylons win each.
 */
class FeatsTest {

    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());
    private static final Followup ACT        = single(new PlayerDecisionEvent<>(1, ActionEvent.class));

    private GameEngine engine;

    @Test
    void aNukeOfAnEightTakesTheHumanShipsAndEveryRaider() {
        var eights = 0;
        for (long seed = 1; seed <= 20; seed++) {
            start(all(setUp(WILLIAM_ADAMA), single(new MakeAdmiralEvent(WILLIAM_ADAMA)),
                    all(Stream.concat(Stream.generate(() -> new PlaceShipEvent(ShipType.RAIDER, GALACTICA_SPACE_2)).limit(5),
                            Stream.of(new PlaceShipEvent(ShipType.CIVILIAN, GALACTICA_SPACE_2))).toArray(Event[]::new)),
                    ACT, CYLONS_WIN), seed);
            engine.submit(1, new LaunchNukeEvent(1, GALACTICA_SPACE_2));
            val eight = engine.view().turn().dieRoll().result() == 8;
            playOut();

            assertEquals(eight ? Set.of(LAUNCHED_A_NUKE, NUKED_HUMAN_SHIPS, DESTROYED_FIVE_RAIDERS_IN_ONE_ATTACK) : Set.of(LAUNCHED_A_NUKE),
                    feats(1), "seed " + seed);
            assertEquals(Set.of(), feats(2));
            eights += eight ? 1 : 0;
        }
        assertTrue(eights > 0 && eights < 20, eights + " of 20");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void theAirlockExecutesAHumanOrAHiddenCylonForWhoActivatedIt(boolean cylon) {
        val cards = List.of(new SkillCard(5, LAUNCH_SCOUT), new SkillCard(4, LAUNCH_SCOUT), new SkillCard(3, LAUNCH_SCOUT));
        start(all(setUp(GAIUS_BALTAR_ALT),
                single(new StackDestinyDeckEvent(List.of(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, LAUNCH_SCOUT)))),
                all(cards.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(Event[]::new)),
                cylon ? single(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)) : NONE,
                single(new MoveCharacterEvent(GAIUS_BALTAR_ALT, AIRLOCK)), ACT, CYLONS_WIN));
        engine.submit(1, new AirlockEvent(1, 3));
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player));
        }
        for (val player : List.of(2, 3, 1)) {
            engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, player == 1 ? cards : List.of()));
        }
        playOut();

        assertEquals(Set.of(cylon ? AIRLOCKED_A_HIDDEN_CYLON : AIRLOCKED_A_HUMAN), feats(1));
        assertEquals(cylon ? Set.of() : Set.of(EXECUTED_AS_A_HUMAN), feats(3));
    }

    @Test
    void whoLooksAtTheFinalFiveCardIsExecutedByIt() {
        start(all(all(new SelectCharacterEvent(1, GAIUS_BALTAR), new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent(),
                        new StackDeckEvent(DeckId.LOYALTY, List.of(FINAL_FIVE_THEY_ARE_EXECUTED)),
                        new GiveLoyaltyCardToPlayerEvent(3, FINAL_FIVE_THEY_ARE_EXECUTED)),
                ACT, CYLONS_WIN));
        engine.submit(1, new CylonDetectorEvent(1, 3));
        playOut();

        assertEquals(Set.of(EXECUTED_AS_A_HUMAN, EXECUTED_BY_A_FINAL_FIVE_CARD_HE_LOOKED_AT), feats(1));
    }

    @Test
    void bothTitlesAtOnceAreAFeatButNotABorrowedOne() {
        start(all(setUp(WILLIAM_ADAMA), all(new MakePresidentEvent(LAURA_ROSLIN), new MakeAdmiralEvent(WILLIAM_ADAMA)), CYLONS_WIN));
        assertEquals(Set.of(), feats(1));
        assertEquals(Set.of(PRESIDENT_AT_THE_END), feats(2));

        start(all(setUp(WILLIAM_ADAMA), all(new MakePresidentEvent(LAURA_ROSLIN), new MakeAdmiralEvent(LAURA_ROSLIN),
                new MakePresidentEvent(WILLIAM_ADAMA)), CYLONS_WIN));
        assertEquals(Set.of(PRESIDENT_AT_THE_END), feats(1));
        assertEquals(Set.of(WAS_ADMIRAL_AND_PRESIDENT), feats(2));

        start(all(all(new SelectCharacterEvent(1, ELLEN_TIGH), new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)),
                all(new MakePresidentEvent(ELLEN_TIGH), new MakeAdmiralEvent(KARA_STARBUCK_THRACE),
                        new MoveCharacterEvent(ELLEN_TIGH, COMMAND), new MoveCharacterEvent(KARA_STARBUCK_THRACE, COMMAND)),
                single(new ManipulativeEvent(1, Title.ADMIRAL)), CYLONS_WIN));
        assertEquals(ELLEN_TIGH, engine.view().admiral());
        assertEquals(Set.of(PRESIDENT_AT_THE_END), feats(1));
    }

    @Test
    void everyCylonIsCaughtWhenTheyWereJailedOrExecutedHidden() {
        val cylons = all(new GiveLoyaltyCardToPlayerEvent(1, CYLON_REDUCE_MORALE), new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA));
        start(all(setUp(WILLIAM_ADAMA), cylons, all(new SendToBrigEvent(1), new ExecuteEvent(3)), CYLONS_WIN));
        playOut();
        for (int player = 1; player <= 3; player++) {
            assertEquals(Set.of(CAUGHT_EVERY_CYLON_HIDDEN), feats(player));
        }

        start(all(setUp(WILLIAM_ADAMA), cylons, single(new SendToBrigEvent(1)),
                single(new RevealCylonEvent(3, CYLON_DAMAGE_GALACTICA)), CYLONS_WIN));
        playOut();
        assertEquals(Set.of(), feats(2), "the other one revealed himself");

        start(all(setUp(WILLIAM_ADAMA), single(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)),
                single(new SendToBrigEvent(3)), CYLONS_WIN));
        assertEquals(Set.of(), feats(2), "there was only one");
    }

    @Test
    void aHiddenCylonSurvivesTheTrialUnlessItEliminatesHim() {
        for (val eliminated : List.of(1, 3)) {
            engine = TestEngines.start(3, 42, ObjectiveCard.IONIAN_NEBULA, new ScriptEvent(all(setUp(WILLIAM_ADAMA),
                    single(new GiveLoyaltyCardToPlayerEvent(3, CYLON_DAMAGE_GALACTICA)),
                    all(new EliminatePlayerEvent(eliminated), new FinishTrialEvent()), CYLONS_WIN)));
            playOut();

            assertEquals(eliminated == 3 ? Set.of() : Set.of(SURVIVED_THE_TRIAL_AS_A_HIDDEN_CYLON), feats(3));
            assertEquals(Set.of(), feats(2));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void theAdmiralLeavesNewCapricaWithEveryShipOrNot(boolean everyShip) {
        engine = TestEngines.start(3, 42, ObjectiveCard.NEW_CAPRICA, new ScriptEvent(all(setUp(WILLIAM_ADAMA),
                all(new MakePresidentEvent(LAURA_ROSLIN), new MakeAdmiralEvent(WILLIAM_ADAMA)),
                all(new SetUpGalacticaEvent(), new SetUpNewCapricaEvent()), single(new NewCapricaPhaseEvent()),
                single(new PlayerDecisionEvent<>(1, RunEvent.class)))));
        run(single(new GalacticaReturnsEvent()));
        while (engine.pendingInput().orElseThrow() instanceof AwaitingChoice(var player, var options)) {
            engine.choose(player, options.iterator().next());
        }
        val board = engine.view().boards().newCaprica();
        while (everyShip && board.lockedShips().size() + board.preparedShips().size() > 0) {
            run(single(new DestroyStackedShipEvent()));
        }
        run(all(single(new MoveCharacterEvent(WILLIAM_ADAMA, COMMAND)), ACT));
        engine.submit(1, new OrderGalacticaToLeaveEvent(1));
        playOut();

        assertEquals(everyShip, feats(1).contains(LEFT_NEW_CAPRICA_WITH_EVERY_SHIP));
        assertTrue(feats(2).stream().noneMatch(LEFT_NEW_CAPRICA_WITH_EVERY_SHIP::equals));
    }

    // Ann launches the nuke, then Bob takes her seat over.
    @Test
    void aFeatIsWhoseHeldTheSeatThen() {
        start(all(setUp(WILLIAM_ADAMA), single(new MakeAdmiralEvent(WILLIAM_ADAMA)), ACT,
                Followup.one(new NoOpEvent(1), new SendToBrigEvent(1)), CYLONS_WIN));
        engine.submit(1, new LaunchNukeEvent(1, GALACTICA_SPACE_2));
        while (!(engine.pendingInput().orElseThrow() instanceof AwaitingChoice)) {
            GameReportTest.answerNext(engine, new Random(1));
        }
        val handedOver = engine.journal().entries().size();
        engine.choose(1, single(new NoOpEvent(1)));

        val tally = GameTally.of(engine.journal().entries(), (player, entry) -> player != 1 ? null : entry < handedOver ? 7L : 8L)
                .orElseThrow();

        assertEquals(Set.of(7L), tally.feats().keySet());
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

    private void run(Followup followup) {
        engine.submit(1, new RunEvent(1, followup));
    }

    // Whatever is still asked is answered at random, to the script's end.
    private void playOut() {
        val random = new Random(1);
        while (engine.view().outcome().isEmpty()) {
            GameReportTest.answerNext(engine, random);
        }
    }

    // each player holds his own seat
    private Set<Feat> feats(int player) {
        return GameTally.of(engine.journal().entries(), (seat, entry) -> (long) seat).orElseThrow()
                .feats().getOrDefault((long) player, Set.of());
    }
}
