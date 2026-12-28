package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.projection.Viewer.PlayerViewer;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShownCards;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Topic;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Waiting;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.WaitingFor;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.InterruptFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.AutoPassed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.pass.CardsAhead;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.CloseInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TiebreakInterruptCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CreateLoyaltyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.*;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.*;
import xyz.zlatanov.frakkintoasters.event.turn.StartTurnEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterSkillCheckPassed;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.skill.PlayedCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DESTINATION_GALACTICA;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RIOTS_NO_JUMP;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_5;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;

/**
 * The skill checks that game board locations start (rule 10.3.3), each run from the action to the end of the check.
 */
class LocationSkillCheckTest {

    // Only the end of the game empties the agenda, so the script ends it after the action.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    // The top of the Destiny deck: 2 cards for the check, and 2 more for "Trust Instincts". None has an ability.
    private static final List<SkillCard> DESTINY = List.of(
            new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, LAUNCH_SCOUT),
            new SkillCard(2, CONSOLIDATE_POWER), new SkillCard(1, LAUNCH_SCOUT));

    private static final PassModes KEEP_FIRST = new PassModes(Map.of(PassToggles.TIEBREAK_POLICY, PassMode.KEEP_FIRST));

    private static final SkillCard GUTS_1          = new SkillCard(1, GUTS_AND_INITIATIVE);
    private static final SkillCard GUTS_2          = new SkillCard(2, GUTS_AND_INITIATIVE);
    private static final SkillCard JURY_RIGGED_1   = new SkillCard(1, JURY_RIGGED);
    private static final SkillCard RESTORE_ORDER_3 = new SkillCard(3, RESTORE_ORDER);
    private static final SkillCard COMMITTEE_3     = new SkillCard(3, INVESTIGATIVE_COMMITTEE);
    private static final SkillCard COMMITTEE_4     = new SkillCard(4, INVESTIGATIVE_COMMITTEE);

    // "Action: Choose a character, then pass this skill check to send him to the "Brig.""
    @Test
    void admiralsQuarters() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        start(all(
                setUp(),
                give(cards),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));

        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        assertEquals(SkillCheckType.ADMIRALS_QUARTERS, engine.view().activeSkillCheck().type());

        passPoliticalProwess();
        playNothingBefore();
        playInto(cards);
        // Leadership and tactics count: 3 + 2 + 3, and the Destiny cards -1 + 1.
        finishTheCheck(8);

        assertEquals(Optional.of(BRIG), engine.view().locate(KARA_STARBUCK_THRACE));
        assertSkillCheckEnded();
    }

    // "Action: Pass this skill check to move to any location", on Galactica (rule 9.2.4). In the "Brig" the character
    // adds only 1 card.
    @Test
    void brig() {
        val cards = Map.of(
                1, List.of(new SkillCard(1, RED_TAPE)), // 1 card only, from the "Brig"
                2, List.of(new SkillCard(3, CONSOLIDATE_POWER), new SkillCard(1, TRUST_INSTINCTS)),
                3, List.of(new SkillCard(5, LAUNCH_SCOUT)));
        start(all(
                setUp(),
                give(cards),
                single(new SendToBrigEvent(1)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));

        play(engine -> engine.submit(1, new BrigEvent(1)));
        assertEquals(1, engine.view().activeSkillCheck().targetPlayerNumber());

        passPoliticalProwess();
        playNothingBefore();
        playInto(cards);
        resolveRedTapeFirst();
        // Politics and tactics count: 1 + 3 + 1, the 5 that "Red Tape" discards doesn't, the Destiny cards 1 + 1, and the
        // 2 that "Trust Instincts" adds 2 + 1.
        finishTheCheck(10);

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, LeaveBrigEvent.class, DESTINATION_GALACTICA)));
        play(engine -> engine.submit(1, new LeaveBrigEvent(1, COMMAND)));

        assertEquals(Optional.of(COMMAND), engine.view().locate(GAIUS_BALTAR_ALT));
        assertSkillCheckEnded();
    }

    // "Action: Choose a character and pass this skill check to execute him." The executed human's player chooses a new
    // character, of any type now that the game is under way, and gets a new Loyalty Card (rule 7.1). The action is
    // taken in a turn, which goes on to the next player's: after the Crisis step, "Riots", that the Admiral resolves.
    @Test
    void airlock() {
        // Helena Cain gets 1 card before the game and plays only that one: the 5 she draws in her turn stay in her hand.
        val cards = Map.of(
                1, List.of(new SkillCard(2, RED_TAPE)),
                2, List.of(new SkillCard(4, CONSOLIDATE_POWER), new SkillCard(1, TRUST_INSTINCTS)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT), new SkillCard(5, LAUNCH_SCOUT)));
        start(all(
                all(new SelectCharacterEvent(1, HELENA_CAIN),
                        new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new SetUpGalacticaEvent(),
                        new StackCrisisCardEvent(RIOTS_NO_JUMP),
                        new CreateDestinyDeckEvent(),
                        new StackDestinyDeckEvent(DESTINY),
                        new CreateLoyaltyDeckEvent()),
                give(cards),
                single(new StartTurnEvent())));
        play(engine -> engine.choose(1, single(new PlaceInSetupLocationEvent(1, PEGASUS_CIC))));
        // The seed deals the Cylon card to one of the players, so the target is a human.
        val target = IntStream.of(2, 3)
                .filter(p -> engine.view().player(p).loyaltyCards().cards().stream().noneMatch(LoyaltyCard::isCylon))
                .findFirst()
                .orElseThrow();
        val targetCharacter = engine.view().player(target).character();

        // Helena Cain's turn: she draws, moves to the "Airlock" on Pegasus and uses it.
        play(engine -> engine.submit(1, new DrawSkillCardsEvent(1, Map.of(LEADERSHIP, 2, TACTICS, 3))));
        play(engine -> engine.choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class))));
        play(engine -> engine.submit(1, new MoveEvent(1, AIRLOCK, null)));
        play(engine -> engine.choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class))));
        play(engine -> engine.submit(1, new AirlockEvent(1, target)));

        passPoliticalProwess();
        playNothingBefore();
        playInto(cards);
        val morale = engine.view().boards().galactica().morale();
        resolveRedTapeFirst();
        // Politics, tactics and treachery count: 2 + 4 + 1 + 3, the 5 that "Red Tape" discards doesn't, the Destiny cards
        // 1 + 1, and the 2 that "Trust Instincts" adds 2 + 1.
        finishTheCheck(15);

        // "Lose 1 morale", and the character leaves the game.
        assertEquals(morale - 1, engine.view().boards().galactica().morale());
        discardForFinalFiveCards();
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(target, SelectCharacterEvent.class)));
        assertNull(engine.view().player(target).character());
        assertTrue(engine.view().removedComponents().contains(targetCharacter));
        play(engine -> engine.submit(target, new SelectCharacterEvent(target, SAUL_TIGH)));

        assertEquals(Optional.of(COMMAND), engine.view().locate(SAUL_TIGH));
        assertEquals(1, engine.view().player(target).loyaltyCards().size());
        assertNull(engine.view().activeSkillCheck());
        assertTrue(scopesOpened().stream().anyMatch(event -> event instanceof EndSkillCheckEvent));
        // Kara "Starbuck" Thrace, unless she was the one executed, lets the revealed Crisis Card resolve ("Secret Destiny").
        if (engine.view().players().stream().anyMatch(player -> player.character() == KARA_STARBUCK_THRACE)) {
            val starbuck = engine.view().playerNumber(KARA_STARBUCK_THRACE);
            play(engine -> engine.choose(starbuck, single(new ResolveCrisisCardEvent(RIOTS_NO_JUMP))));
        }
        // Helena Cain's turn goes on: she is the Admiral, so she chooses the top of the Crisis Card, which costs 1 food and
        // 1 morale on top of the execution's.
        assertWaitingFor(new AwaitingChoice(1, Set.of(single(new ChooseCrisisSectionEvent(1, RIOTS_NO_JUMP, TOP)),
                single(new ChooseCrisisSectionEvent(1, RIOTS_NO_JUMP, BOTTOM)))));
        play(engine -> engine.choose(1, single(new ChooseCrisisSectionEvent(1, RIOTS_NO_JUMP, TOP))));
        assertEquals(7, engine.view().boards().galactica().food());
        assertEquals(morale - 2, engine.view().boards().galactica().morale());
        // Her turn went on to its end, and Laura Roslin's begins.
        assertEquals(2, engine.view().turn().currentPlayerNumber());
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, DrawSkillCardsEvent.class, DRAW_EXACTLY_5)));
    }

    // An "Investigative Committee" played before the check: everyone sees who put which cards into it, while the
    // Destiny cards stay face down.
    @Test
    void investigativeCommittee() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        val committee = new SkillCard(3, INVESTIGATIVE_COMMITTEE);
        // "Change of Plans" keeps the check waiting for player 3 after the pass, with its cards still in it
        start(all(
                setUp(),
                give(cards),
                single(new GiveSkillCardEvent(2, committee)),
                single(new GiveSkillCardEvent(3, new SkillCard(5, CHANGE_OF_PLANS))),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));

        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        passPoliticalProwess();
        for (val player : List.of(2, 3, 1)) {
            val before = player == 2
                    ? new PlayCardsBeforeSkillCheckEvent(2, committee)
                    : new PlayCardsBeforeSkillCheckEvent(player);
            play(engine -> engine.submit(player, before));
        }
        playInto(cards);

        val seenByPlayer3 = GameProjection.of(engine.view(), engine.pendingInput(), new PlayerViewer(3)).skillCheck();
        assertEquals(List.of(new ShownCards(1, cards.get(1)), new ShownCards(2, cards.get(2)), new ShownCards(3, cards.get(3))),
                seenByPlayer3.shownCards());
        finishTheCheck(8);
        assertSkillCheckEnded();
    }

    // The engine passes for a player without a card to play before the check, so being asked would show that he holds
    // one: the others wait for someone, and learn who played which card at the reveal.
    @Test
    void nobodyElseLearnsWhoIsAskedToPlayCardsBeforeTheCheck() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        val committee = new SkillCard(3, INVESTIGATIVE_COMMITTEE);
        start(all(
                setUp(),
                give(cards),
                single(new GiveSkillCardEvent(3, committee)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));
        engine.takeOnlyAnswers();

        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        passPoliticalProwess();

        // players 1 and 2 hold no such card, so they passed at once without being asked
        val third = new PlayerDecisionEvent<>(3, PlayCardsBeforeSkillCheckEvent.class);
        assertEquals(Optional.of(new AwaitingDecisions(List.of(third))), engine.pendingInput());
        assertWaitingFor(new AwaitingDecision(third));
        assertEquals(EngineStatus.waiting(), engine.status(1));
        assertEquals(EngineStatus.waiting(), engine.status(2));
        val waiting = new Waiting(new Topic(MakeSkillCheckEvent.class, new MakeSkillCheckEvent()));
        for (val viewer : List.of(Viewer.player(1), Viewer.player(2), Viewer.observer())) {
            assertEquals(waiting, GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), viewer).input());
        }

        play(engine -> engine.submit(3, new PlayCardsBeforeSkillCheckEvent(3, committee)));

        // the cards are revealed
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class)));
        val revealed = new Shown(new SkillCheckFact.PlayedBeforeRevealed(), List.of(new ShownCards(3, List.of(committee))));
        for (val viewer : List.of(Viewer.player(1), Viewer.player(2), Viewer.player(3), Viewer.observer())) {
            val log = LiveUpdateProjection.of(engine.journal().entries(), viewer).entries().stream()
                    .filter(ScopeLog.class::isInstance)
                    .map(ScopeLog.class::cast)
                    .toList();
            assertTrue(log.stream()
                    .filter(scope -> scope.event() == PlayCardsBeforeSkillCheckEvent.class)
                    .allMatch(scope -> viewer.is(scope.actor())), viewer.toString());
            assertTrue(log.stream().anyMatch(scope -> scope.facts().contains(revealed)), viewer.toString());
        }
    }

    // Players 1 and 2 hold no such card, and player 3's toggle passes his: the check goes on as if nobody played one.
    @Test
    void theTogglesPassTheCardsBeforeTheCheck() {
        val committee = new SkillCard(3, INVESTIGATIVE_COMMITTEE);
        start(all(
                setUp(),
                give(Map.of(1, List.of(new SkillCard(3, EXECUTIVE_ORDER)), 2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                        3, List.of(new SkillCard(3, LAUNCH_SCOUT)))),
                single(new GiveSkillCardEvent(3, committee)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));
        engine.takeOnlyAnswers()
                .withPassModes(3, new PassModes(Map.of(PassToggles.card(INVESTIGATIVE_COMMITTEE), PassMode.PASS)));

        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class)));
        val entries = engine.journal().entries();
        val pass = (ScopeOpened) entries.get(entries.indexOf(entries.stream()
                .filter(AutoPassed.class::isInstance)
                .findFirst()
                .orElseThrow()) + 1);
        assertEquals(new PlayCardsBeforeSkillCheckEvent(3, List.of()), pass.event());
        assertTrue(engine.view().player(3).skillCards().cards().contains(committee));
    }

    // Player 2 put nothing into this check ("Don't play cards into this skill check"): he is passed, and asked again at
    // the next one.
    @Test
    void aPassOnceOfTheCardsIntoTheCheckPassesThemOnce() {
        val order = new SkillCard(2, EXECUTIVE_ORDER);
        start(all(
                setUp(),
                give(Map.of(1, List.of(new SkillCard(3, EXECUTIVE_ORDER)), 2, List.of(order),
                        3, List.of(new SkillCard(3, LAUNCH_SCOUT)))),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));
        engine.withPassModes(2, new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE)));

        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        passPoliticalProwess();
        playNothingBefore();

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(3, PlayCardsIntoSkillCheckEvent.class)));
        val entries = engine.journal().entries();
        val pass = (ScopeOpened) entries.get(entries.indexOf(entries.stream()
                .filter(AutoPassed.class::isInstance)
                .findFirst()
                .orElseThrow()) + 1);
        assertEquals(new PlayCardsIntoSkillCheckEvent(2, List.of()), pass.event());
        assertTrue(engine.view().player(2).skillCards().cards().contains(order));
        assertEquals(PassModes.NONE, engine.passModes(2));
    }

    // Set once he put his cards in, it passes nothing in this check, and isn't left for the next one.
    @Test
    void aPassOnceOfTheCardsIntoTheCheckEndsWithTheCheck() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        start(all(
                setUp(),
                give(cards),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));
        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        passPoliticalProwess();
        playNothingBefore();
        play(engine -> engine.submit(2, new PlayCardsIntoSkillCheckEvent(2, cards.get(2))));

        engine.changePassModes(2, new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE)));
        assertEquals(PassMode.PASS_ONCE, engine.passModes(2).modeOf(PassToggles.CARDS_INTO_CHECK));
        for (val player : List.of(3, 1)) {
            play(engine -> engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, cards.get(player))));
        }
        finishTheCheck(8);

        assertSkillCheckEnded();
        assertEquals(PassModes.NONE, engine.passModes(2));
    }

    // Player 3 chooses his card while player 2 decides: the engine puts it in as it reaches him, as his own answer, and
    // player 1 is asked next.
    @Test
    void cardsChosenAheadGoInWhenThePlayerIsAsked() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        startTheCardsInto(cards);

        engine.chooseCardsAhead(3, cards.get(3));

        val asked = new PlayerDecisionEvent<>(3, PlayCardsIntoSkillCheckEvent.class);
        assertEquals(Optional.of(new CardsAhead(asked, cards.get(3))), engine.cardsAhead(3));
        val ahead = projection(Viewer.player(3)).cardsAhead();
        assertEquals(cards.get(3), ahead.cards());
        assertTrue(ahead.answers().covers(new PlayCardsIntoSkillCheckEvent(3, cards.get(3))));
        // player 1 waits too, with nothing chosen; player 2 is asked now, and an observer chooses nothing
        assertEquals(List.of(), projection(Viewer.player(1)).cardsAhead().cards());
        assertNull(projection(Viewer.player(2)).cardsAhead());
        assertNull(projection(Viewer.observer()).cardsAhead());

        play(engine -> engine.submit(2, new PlayCardsIntoSkillCheckEvent(2, cards.get(2))));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayCardsIntoSkillCheckEvent.class)));
        assertEquals(new PlayCardsIntoSkillCheckEvent(3, cards.get(3)), autoAnswered().event());
        assertEquals(List.of(), engine.view().player(3).skillCards().cards());
        assertEquals(Optional.empty(), engine.cardsAhead(3));
        play(engine -> engine.submit(1, new PlayCardsIntoSkillCheckEvent(1, cards.get(1))));
        finishTheCheck(8);
        assertSkillCheckEnded();
    }

    // Only a player whose decision comes later chooses ahead, and only cards he could put in now.
    @Test
    void cardsAheadAreJudgedAsHisAnswer() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        start(all(setUp(), give(cards), single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN));
        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        passPoliticalProwess();

        // before the check nobody is asked for the cards into it yet
        assertThrows(InvalidActionException.class, () -> engine.chooseCardsAhead(3, cards.get(3)));
        playNothingBefore();
        // player 2 answers now, and player 3 holds no such card
        assertThrows(InvalidActionException.class, () -> engine.chooseCardsAhead(2, cards.get(2)));
        assertThrows(InvalidActionException.class, () -> engine.chooseCardsAhead(3, cards.get(1)));

        assertEquals(Optional.of(new CardsAhead(new PlayerDecisionEvent<>(3, PlayCardsIntoSkillCheckEvent.class), List.of())),
                engine.cardsAhead(3));
        assertEquals(Optional.empty(), engine.cardsAhead(2));
    }

    // Player 3 holds no card: he has none to choose ahead, as his only answer will be none.
    @Test
    void whoHasNoCardToPutInChoosesNothingAhead() {
        startTheCardsInto(Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of()));

        assertEquals(Optional.empty(), engine.cardsAhead(3));
        assertNull(projection(Viewer.player(3)).cardsAhead());
        assertTrue(engine.cardsAhead(1).isPresent());
    }

    // "Don't play cards into this skill check" and the cards chosen ahead exclude each other: the later one stays.
    @Test
    void cardsAheadAndAPassOnceOfTheCardsIntoTheCheckExcludeEachOther() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        startTheCardsInto(cards);
        val passOnce = new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE));

        engine.changePassModes(3, passOnce);
        engine.chooseCardsAhead(3, cards.get(3));
        assertEquals(PassModes.NONE, engine.passModes(3));

        engine.changePassModes(3, passOnce);
        assertEquals(List.of(), engine.cardsAhead(3).orElseThrow().cards());

        play(engine -> engine.submit(2, new PlayCardsIntoSkillCheckEvent(2, cards.get(2))));
        assertEquals(new PlayCardsIntoSkillCheckEvent(3, List.of()), autoAnswered().event());
    }

    // Taking them back, or an undo, leaves him to answer himself.
    @Test
    void cardsAheadAreTakenBackAndUndone() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        startTheCardsInto(cards);

        engine.chooseCardsAhead(3, cards.get(3));
        engine.chooseCardsAhead(3, List.of());
        assertEquals(List.of(), engine.cardsAhead(3).orElseThrow().cards());

        engine.chooseCardsAhead(3, cards.get(3));
        // the secret pauses before the check are undone too, back to the action
        engine.undo();
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, ActionEvent.class)));
        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        passPoliticalProwess();
        playNothingBefore();
        assertEquals(List.of(), engine.cardsAhead(3).orElseThrow().cards());
        play(engine -> engine.submit(2, new PlayCardsIntoSkillCheckEvent(2, cards.get(2))));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(3, PlayCardsIntoSkillCheckEvent.class)));
    }

    // Player 1 sends Kara Thrace to the "Brig", and player 2 is asked for the cards into the check.
    private void startTheCardsInto(Map<Integer, List<SkillCard>> cards) {
        start(all(setUp(), give(cards), single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN));
        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        passPoliticalProwess();
        playNothingBefore();
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class)));
    }

    private GameProjection projection(Viewer viewer) {
        return GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), viewer, engine::cardsAhead);
    }

    // the scope of the engine's first answer for a player
    private ScopeOpened autoAnswered() {
        val entries = engine.journal().entries();
        return (ScopeOpened) entries.get(entries.indexOf(entries.stream()
                .filter(AutoPassed.class::isInstance)
                .findFirst()
                .orElseThrow()) + 1);
    }

    // The current player's "Keep first" settles the ties between copies of a card played before the check too, in a game
    // that doesn't wait for interrupt cards as well: of each the one of the closest other player in turn order stays,
    // his own last, and the others go back to their hands (rule 13.3).
    @Test
    void theTiebreakPolicyKeepsTheClosestCopyOfEachCardBeforeTheCheck() {
        playBefore(Map.of(1, KEEP_FIRST),
                Map.of(1, List.of(GUTS_1), 2, List.of(COMMITTEE_3), 3, List.of(COMMITTEE_4, GUTS_2)));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class)));
        val kept = assertInstanceOf(TiebreakCardsBeforeSkillCheckEvent.class, autoAnswered().event()).keptCards();
        assertEquals(Set.of(new PlayedCard(2, COMMITTEE_3), new PlayedCard(3, GUTS_2)), Set.copyOf(kept));
        assertEquals(List.of(GUTS_1), engine.view().player(1).skillCards().cards());
        assertFalse(engine.view().player(2).skillCards().cards().contains(COMMITTEE_3));
        assertEquals(List.of(COMMITTEE_4), engine.view().player(3).skillCards().cards());
    }

    // A Reckless card against "Restore Order" or another Reckless one is a choice between two effects, which the policy
    // leaves to the current player. One answer settles every conflict, so he is asked about the tied copies beside it too.
    @Test
    void theTiebreakPolicyAsksWhichOfDifferentCardsStays() {
        val asked = new AwaitingDecision(new PlayerDecisionEvent<>(1, TiebreakCardsBeforeSkillCheckEvent.class));

        playBefore(Map.of(1, KEEP_FIRST), Map.of(1, List.of(), 2, List.of(GUTS_1), 3, List.of(RESTORE_ORDER_3)));
        assertWaitingFor(asked);
        playBefore(Map.of(1, KEEP_FIRST), Map.of(1, List.of(), 2, List.of(GUTS_1), 3, List.of(JURY_RIGGED_1)));
        assertWaitingFor(asked);
        playBefore(Map.of(1, KEEP_FIRST),
                Map.of(1, List.of(), 2, List.of(GUTS_1, COMMITTEE_3), 3, List.of(RESTORE_ORDER_3, COMMITTEE_4)));
        assertWaitingFor(asked);
    }

    // Only the current player's policy counts, and one he sets while he is asked settles the tie at once.
    @Test
    void theTiebreakPolicyBeforeTheCheckIsTheCurrentPlayers() {
        playBefore(Map.of(2, KEEP_FIRST, 3, KEEP_FIRST),
                Map.of(1, List.of(), 2, List.of(COMMITTEE_3), 3, List.of(COMMITTEE_4)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, TiebreakCardsBeforeSkillCheckEvent.class)));

        play(engine -> engine.changePassModes(1, KEEP_FIRST));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class)));
        assertEquals(KEEP_FIRST, engine.passModes(1)); // it isn't used up
    }

    // Each plays his cards before the check in player 1's turn.
    private void playBefore(Map<Integer, PassModes> modes, Map<Integer, List<SkillCard>> cards) {
        start(all(
                setUp(),
                give(cards),
                single(new GiveSkillCardEvent(2, new SkillCard(2, EXECUTIVE_ORDER))),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));
        modes.forEach(engine::withPassModes);
        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        for (val player : List.of(1, 2, 3)) {
            play(engine -> engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player, cards.get(player))));
        }
    }

    // The players play before the check at once, so the check is the same whoever answers first.
    @Test
    void theCardsBeforeTheCheckGiveTheSameCheckInAnyOrder() {
        val juryRigged = new SkillCard(1, JURY_RIGGED);
        val committee = new SkillCard(3, INVESTIGATIVE_COMMITTEE);
        val script = all(
                setUp(),
                all(new GiveSkillCardEvent(2, juryRigged), new GiveSkillCardEvent(3, committee)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN);
        val inOrder = new GameEngine(3, Randomness.seeded(42), new ScriptEvent(script));
        start(script);
        for (val game : List.of(inOrder, engine)) {
            game.submit(1, new AdmiralsQuartersEvent(1, 3));
        }

        inOrder.submit(2, new PlayCardsBeforeSkillCheckEvent(2, juryRigged));
        inOrder.submit(3, new PlayCardsBeforeSkillCheckEvent(3, committee));
        inOrder.submit(1, new PlayCardsBeforeSkillCheckEvent(1));
        play(engine -> engine.submit(1, new PlayCardsBeforeSkillCheckEvent(1)));
        play(engine -> engine.submit(3, new PlayCardsBeforeSkillCheckEvent(3, committee)));
        play(engine -> engine.submit(2, new PlayCardsBeforeSkillCheckEvent(2, juryRigged)));

        assertEquals(List.of(juryRigged, committee), engine.view().activeSkillCheck().playedBeforeSkillCheck());
        assertEquals(GameSnapshot.of((Game) inOrder.view()), GameSnapshot.of((Game) engine.view()));
        assertEquals(IntStream.rangeClosed(1, 3).mapToObj(inOrder::status).toList(),
                IntStream.rangeClosed(1, 3).mapToObj(engine::status).toList());
    }

    // "Change of Plans" opens an interrupt window, which asks its holders at once and in secret: the others learn what
    // for, not who, and a pass never shows.
    @Test
    void onlyTheHoldersAreAskedInSecretToPlayChangeOfPlans() {
        val cards = Map.of(
                1, List.of(new SkillCard(3, EXECUTIVE_ORDER)),
                2, List.of(new SkillCard(2, EXECUTIVE_ORDER)),
                3, List.of(new SkillCard(3, LAUNCH_SCOUT)));
        val changeOfPlans = new SkillCard(5, CHANGE_OF_PLANS);
        start(all(
                setUp(),
                give(cards),
                single(new GiveSkillCardEvent(2, changeOfPlans)),
                single(new GiveSkillCardEvent(3, changeOfPlans)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));

        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));
        playNothingBefore();
        playInto(cards);

        // 8 passes against 7, and player 1 holds no "Change of Plans"
        assertEquals(Optional.of(new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class),
                new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class)))), engine.pendingInput());
        val window = new OpenInterruptWindowEvent(new AfterSkillCheckPassed());
        val waiting = new Waiting(new Topic(OpenInterruptWindowEvent.class, window));
        for (val viewer : List.of(Viewer.player(1), Viewer.observer())) {
            assertEquals(waiting, GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), viewer).input());
        }

        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, changeOfPlans)));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.pass(2)));

        val resolved = new Shown(new InterruptFact.InterruptCardResolved(new PlayedInterruptCard(3, changeOfPlans, null)));
        for (val viewer : List.of(Viewer.player(1), Viewer.observer())) {
            val log = LiveUpdateProjection.of(engine.journal().entries(), viewer).entries().stream()
                    .filter(ScopeLog.class::isInstance)
                    .map(ScopeLog.class::cast)
                    .toList();
            assertTrue(log.stream().noneMatch(scope -> scope.event() == PlayInterruptCardEvent.class), viewer.toString());
            assertTrue(log.stream().anyMatch(scope -> scope.facts().contains(resolved)), viewer.toString());
        }
        // "Instead of resolving the "pass" result, each human player draws 2 Skill Cards."
        assertTrue(engine.view().activeSkillCheck().passResultReplaced());
        assertEquals(new WaitingFor(List.of(1, 2, 3), PickDrawEvent.class, List.of(), new Topic(CloseInterruptWindowEvent.class, new CloseInterruptWindowEvent())),
                GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), Viewer.observer()).input());
    }

    // "Political Prowess": both holders are asked at once and both play it. The current player decides which one stands
    // (rule 13.3): its player chooses the result, and the other card goes back to its owner's hand.
    @Test
    void twoPoliticalProwessCardsGoToTheCurrentPlayer() {
        val second = new SkillCard(6, POLITICAL_PROWESS);
        val third = new SkillCard(7, POLITICAL_PROWESS);
        start(GameOptions.builder().waitForInterrupts(true).build(), all(
                setUp(),
                all(new GiveSkillCardEvent(2, second), new GiveSkillCardEvent(3, third)),
                single(new PlayerDecisionEvent<>(1, ActionEvent.class)),
                CYLONS_WIN));
        play(engine -> engine.submit(1, new AdmiralsQuartersEvent(1, 3)));

        assertEquals(Optional.of(new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class),
                new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class)))), engine.pendingInput());
        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, third)));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, second)));
        val kept3 = single(new TiebreakInterruptCardsEvent(new PlayedInterruptCard(3, third, null)));
        assertWaitingFor(new AwaitingChoice(1, Set.of(
                single(new TiebreakInterruptCardsEvent(new PlayedInterruptCard(2, second, null))), kept3)));
        play(engine -> engine.choose(1, kept3));
        assertWaitingFor(new AwaitingChoice(3, Set.of(
                single(new PoliticalProwessEvent(3, true)), single(new PoliticalProwessEvent(3, false)))));
        play(engine -> engine.choose(3, single(new PoliticalProwessEvent(3, false))));

        assertEquals(List.of(new SkillCheckFact.ResultDetermined(FAIL)), facts(SkillCheckFact.ResultDetermined.class));
        assertEquals(List.of(second), engine.view().player(2).skillCards().cards());
        assertEquals(List.of(), engine.view().player(3).skillCards().cards());
        assertEquals(List.of(new InterruptFact.InterruptCardResolved(new PlayedInterruptCard(3, third, null))),
                facts(InterruptFact.InterruptCardResolved.class));
    }

    // Before a skill check triggered by a location, a player who holds "Political Prowess" may play it. Nobody here
    // does, so nobody is asked: the cards before the check come next.
    private void passPoliticalProwess() {
        assertTrue(engine.pendingInput().orElseThrow() instanceof AwaitingDecisions(var decisions)
                && decisions.stream().allMatch(decision -> decision.action() == PlayCardsBeforeSkillCheckEvent.class));
    }

    // Every player is asked at once, from the player to the left of the current player, and they answer in any order.
    private void playNothingBefore() {
        assertEquals(Optional.of(new AwaitingDecisions(Stream.of(2, 3, 1)
                        .<PlayerDecisionEvent<?>>map(player -> new PlayerDecisionEvent<>(player, PlayCardsBeforeSkillCheckEvent.class))
                        .toList())),
                engine.pendingInput());
        for (val player : List.of(1, 3, 2)) {
            play(engine -> engine.submit(player, new PlayCardsBeforeSkillCheckEvent(player)));
        }
    }

    // Each player adds the cards the test gave him, from the player to the left of the current player (rule 10.3.1).
    private void playInto(Map<Integer, List<SkillCard>> cards) {
        for (val player : List.of(2, 3, 1)) {
            assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(player, PlayCardsIntoSkillCheckEvent.class)));
            play(engine -> engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, cards.get(player))));
        }
    }

    // The current player resolves the abilities in the order of his choosing (rule 10.4.2). "Red Tape" goes first, so it
    // discards before "Trust Instincts" adds its cards, and "Trust Instincts" is then the only one left.
    private void resolveRedTapeFirst() {
        assertWaitingFor(new AwaitingChoice(1, Set.of(
                single(new ResolveSkillCheckAbilityEvent(RED_TAPE)), single(new ResolveSkillCheckAbilityEvent(TRUST_INSTINCTS)))));
        play(engine -> engine.choose(1, single(new ResolveSkillCheckAbilityEvent(RED_TAPE))));
    }

    // The strength reaches the difficulty, so nobody is asked to "Declare Emergency", and a player who holds "Change of
    // Plans" doesn't play it on the pass.
    private void finishTheCheck(int totalStrength) {
        assertEquals(List.of(new SkillCheckFact.TotalStrengthDetermined(totalStrength)), facts(SkillCheckFact.TotalStrengthDetermined.class));
        assertEquals(List.of(new SkillCheckFact.ResultDetermined(PASS)), facts(SkillCheckFact.ResultDetermined.class));
        while (engine.pendingInput().flatMap(input -> input.players().stream().findFirst()).orElse(null) instanceof Integer player
                && engine.pendingInput(player).orElseThrow() instanceof AwaitingDecision(var decision)
                && decision.action() == PlayInterruptCardEvent.class) {
            play(engine -> engine.submit(player, PlayInterruptCardEvent.pass(player)));
        }
    }

    private <T> List<T> facts(Class<T> type) {
        return engine.journal().entries().stream()
                .filter(FactRecorded.class::isInstance)
                .map(entry -> ((FactRecorded) entry).fact())
                .filter(type::isInstance)
                .map(type::cast)
                .toList();
    }

    // Gaius Baltar (alt.) at the "Admiral's Quarters", Laura Roslin at the "President's Office", Kara Thrace on the "Hangar
    // Deck". Player 1 is the current player.
    private static Followup setUp() {
        return all(
                new SelectCharacterEvent(1, GAIUS_BALTAR_ALT),
                new SelectCharacterEvent(2, LAURA_ROSLIN),
                new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                new CreateDestinyDeckEvent(),
                new StackDestinyDeckEvent(DESTINY));
    }

    // The cards a check is decided by are dealt, not drawn, so the seed only decides what the checks don't depend on.
    private static Followup give(Map<Integer, List<SkillCard>> cards) {
        return all(IntStream.rangeClosed(1, 3).boxed()
                .flatMap(player -> cards.get(player).stream().map(card -> new GiveSkillCardEvent(player, card)))
                .toArray(Event[]::new));
    }

    private void start(Followup script) {
        start(GameOptions.DEFAULT, script);
    }

    private void start(GameOptions options, Followup script) {
        engine = TestEngines.start(3, Randomness.seeded(42), options, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void assertSkillCheckEnded() {
        assertNull(engine.view().activeSkillCheck());
        assertTrue(scopesOpened().stream().anyMatch(event -> event instanceof EndSkillCheckEvent));
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(snapshot(engine), snapshot(restored));
        assertEquals(statuses(engine), statuses(restored));
    }

    private List<Event> scopesOpened() {
        return engine.journal().entries().stream()
                .filter(ScopeOpened.class::isInstance)
                .map(entry -> ((ScopeOpened) entry).event())
                .toList();
    }

    // The view is the game itself.
    private static GameSnapshot snapshot(GameEngine engine) {
        return GameSnapshot.of((Game) engine.view());
    }

    private static List<EngineStatus> statuses(GameEngine engine) {
        return IntStream.rangeClosed(1, 3).mapToObj(engine::status).toList();
    }

    // A Final Five card the seed dealt to the executed player makes the other humans discard 2 Skill Cards (rule
    // 5.4.1.2).
    private void discardForFinalFiveCards() {
        while (engine.pendingInput().orElseThrow() instanceof AwaitingDecision(var decision)
                && decision.action() == DiscardSkillCardsEvent.class) {
            val player = decision.playerNumber();
            val hand = engine.view().player(player).skillCards().cards();
            play(engine -> engine.submit(player, new DiscardSkillCardsEvent(player, hand.subList(0, Math.min(2, hand.size())))));
        }
    }
}
