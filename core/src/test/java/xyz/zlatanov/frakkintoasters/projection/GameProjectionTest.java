package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.ChooseADifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForLoveEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.HumanDelusionEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReligiousVisionsEvent;
import xyz.zlatanov.frakkintoasters.event.character.SecretDestinyEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardKind;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TotalSkillCheckStrengthEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseChiefOfStaffEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.event.player.PickDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.*;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PicksAtOnce;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerPick;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCardInPlay;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.MAY_DRAW_2;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;
import static xyz.zlatanov.frakkintoasters.state.board.Location.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.FTL_CONTROL;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESEARCH_LAB;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FOOD;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RIOTS_NO_JUMP;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.WATER_SABOTAGED;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

// One test per row of the visibility table: what the holder, another player and an observer see.
class GameProjectionTest extends TestHarness {

    private static final SkillCard CONSOLIDATE = new SkillCard(1, CONSOLIDATE_POWER);
    private static final SkillCard EXECUTIVE   = new SkillCard(2, EXECUTIVE_ORDER);
    private static final SkillCard PLANNING    = new SkillCard(3, STRATEGIC_PLANNING);

    private static final Viewer HOLDER   = Viewer.player(1);
    private static final Viewer OTHER    = Viewer.player(2);
    private static final Viewer OBSERVER = Viewer.observer();

    @BeforeEach
    void characters() {
        ops.player(1).selectCharacter(LAURA_ROSLIN);
        ops.player(2).selectCharacter(WILLIAM_ADAMA);
        ops.player(3).selectCharacter(KARA_STARBUCK_THRACE);
    }

    @Test
    void skillCardsShowToTheHolderAndOnlyHowManyToEveryoneElse() {
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        ops.player(1).receiveSkillCard(EXECUTIVE);
        ops.player(1).receiveSkillCard(new SkillCard(4, EXECUTIVE_ORDER));

        assertEquals(java.util.Set.of(CONSOLIDATE, EXECUTIVE, new SkillCard(4, EXECUTIVE_ORDER)),
                java.util.Set.copyOf(player(HOLDER, 1).skillCards().cards()));
        for (val viewer : List.of(OTHER, OBSERVER)) {
            val hand = player(viewer, 1).skillCards();
            assertNull(hand.cards());
            assertEquals(3, hand.count());
        }
    }

    @Test
    void loyaltyMutinySuperCrisisAndMotiveCardsShowToTheHolderAndTheRevealedOnesToEveryone() {
        loyaltyDeck.nextCard(NOT_CYLON, NOT_CYLON_SELFISH);
        ops.player(1).drawLoyaltyCards(2);
        ops.player(1).revealLoyaltyCard(NOT_CYLON_SELFISH);
        mutinyDeck.nextCard(MutinyCard.values()[0]);
        ops.player(1).drawMutinyCard();
        superCrisisDeck.nextCard(SuperCrisisCard.values()[0]);
        ops.player(1).drawSuperCrisisCard();

        val holder = player(HOLDER, 1);
        assertEquals(new HiddenCards<>(1, List.of(NOT_CYLON_SELFISH), List.of(NOT_CYLON)), holder.loyaltyCards());
        assertEquals(List.of(MutinyCard.values()[0]), holder.mutinyCards().cards());
        assertEquals(List.of(SuperCrisisCard.values()[0]), holder.superCrisisCards().cards());
        for (val viewer : List.of(OTHER, OBSERVER)) {
            val other = player(viewer, 1);
            assertEquals(new HiddenCards<>(1, List.of(NOT_CYLON_SELFISH), null), other.loyaltyCards());
            assertEquals(new HiddenCards<>(1, List.of(), null), other.mutinyCards());
            assertEquals(new HiddenCards<>(1, List.of(), null), other.superCrisisCards());
            assertEquals(new HiddenCards<MotiveCard>(0, List.of(), null), other.motiveCards());
        }
    }

    @Test
    void theMutineerCardIsFaceupOnceSomeoneHoldsIt() {
        loyaltyDeck.nextCard(NOT_CYLON, MUTINEER);
        ops.player(2).drawLoyaltyCards(2);

        for (val viewer : List.of(HOLDER, OBSERVER)) {
            val mutineer = player(viewer, 2);
            assertTrue(mutineer.mutineer());
            assertEquals(new HiddenCards<>(1, List.of(MUTINEER), null), mutineer.loyaltyCards());
        }
    }

    @Test
    void thePresidentsQuorumCardsShowToThePresident() {
        ops.titles().assignPresident(LAURA_ROSLIN);
        quorumDeck.nextCard(QuorumCard.values()[0]);
        ops.titles().drawQuorumCard();

        assertEquals(new HiddenCards<>(1, List.of(), List.of(QuorumCard.values()[0])), projection(HOLDER).presidentHand());
        assertEquals(new HiddenCards<QuorumCard>(1, List.of(), null), projection(OTHER).presidentHand());
        assertEquals(new HiddenCards<QuorumCard>(1, List.of(), null), projection(OBSERVER).presidentHand());
    }

    @Test
    void theQuorumCardsInPlayShowToEveryone() {
        ops.titles().putInPlay(QuorumCard.PROBATION, 2);

        assertEquals(List.of(new QuorumCardInPlay(QuorumCard.PROBATION, 2)), projection(OBSERVER).quorumCardsInPlay());
    }

    @Test
    void theLoyaltyCardsAPlayerLookedAtShowOnlyToHim() {
        loyaltyDeck.nextCard(NOT_CYLON);
        ops.player(2).drawLoyaltyCards(1);
        ops.player(1).lookAtLoyaltyCard(2);

        assertEquals(1, player(HOLDER, 1).seenLoyaltyCards().size());
        assertNull(player(OTHER, 1).seenLoyaltyCards());
        assertNull(player(OBSERVER, 1).seenLoyaltyCards());
    }

    @Test
    void decksShowTheirCountsAndTheTopCardOfAFaceupDiscardPile() {
        val committee = new SkillCard(4, INVESTIGATIVE_COMMITTEE);
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        ops.player(1).receiveSkillCard(committee);
        ops.player(1).discard(CONSOLIDATE);
        ops.player(1).discard(committee);

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            val politics = deck(viewer, DeckId.POLITICS);
            assertEquals(committee, politics.discardTop());
            assertTrue(politics.discarded());
            assertNull(politics.discardSize()); // "players are not allowed to count the number of cards in it" (FAQ)
            assertNull(politics.drawPile());
            assertNull(deck(viewer, DeckId.LOYALTY).discardTop());
            assertNull(deck(viewer, DeckId.LEADERSHIP).discardTop());
            assertEquals(game.decks().deck(DeckId.CRISIS).size(), deck(viewer, DeckId.CRISIS).size());
        }
        // the sandbox sees the draw piles in order, and of a discard pile its top and its count
        assertEquals(committee, deck(Viewer.sandbox(), DeckId.POLITICS).discardTop());
        assertEquals(2, deck(Viewer.sandbox(), DeckId.POLITICS).discardSize());
    }

    @Test
    void cardsPlayedBeforeASkillCheckShowAsACountPerPlayerUntilTheyAreRevealed() {
        ops.skillCheck().start(SkillCheckType.values()[0]);
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        ops.skillCheck().playBeforeSkillCheck(1, List.of(CONSOLIDATE));

        assertEquals(List.of(new PlayedBefore(1, new SkillHand(1, List.of(CONSOLIDATE)))),
                projection(HOLDER).skillCheck().playedBefore());
        for (val viewer : List.of(OTHER, OBSERVER)) {
            assertEquals(List.of(new PlayedBefore(1, new SkillHand(1, null))),
                    projection(viewer).skillCheck().playedBefore());
        }

        ops.skillCheck().revealPlayedBefore();

        assertEquals(List.of(CONSOLIDATE), projection(OBSERVER).skillCheck().playedBefore().getFirst().cards().cards());
    }

    @Test
    void anInvestigativeCommitteePlayedBeforeASkillCheckShowsOnceRevealed() {
        val committee = new SkillCard(4, INVESTIGATIVE_COMMITTEE);
        ops.skillCheck().start(SkillCheckType.values()[0]);
        ops.player(1).receiveSkillCard(committee);
        ops.skillCheck().playBeforeSkillCheck(1, List.of(committee));

        assertFalse(projection(HOLDER).skillCheck().investigated());

        ops.skillCheck().revealPlayedBefore();

        assertTrue(projection(OBSERVER).skillCheck().investigated());
    }

    // The divided cards lie face up: everyone sees their strength as the total will count it, before it does.
    @Test
    void theStrengthOfASkillCheckShowsToEveryoneOnceItsCardsAreDivided() {
        ops.skillCheck().start(SkillCheckType.ADMIRALS_QUARTERS); // leadership and tactics
        ops.player(1).receiveSkillCard(EXECUTIVE);
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        ops.skillCheck().playCards(1, EXECUTIVE, CONSOLIDATE);

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            assertNull(projection(viewer).skillCheck().strength());
        }

        ops.skillCheck().shuffleAndDivideCards();

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            assertEquals(2 - 1, projection(viewer).skillCheck().strength());
            assertNull(projection(viewer).skillCheck().totalStrength());
        }

        // "Assign Chief of Staff": what changes the total changes the strength before it
        ops.skillCheck().makePoliticsCountPositive();
        assertEquals(2 + 1, projection(OBSERVER).skillCheck().strength());

        ops.skillCheck().totalStrength(TotalSkillCheckStrengthEventProcessor.strength(game));
        assertEquals(3, projection(OBSERVER).skillCheck().strength());
        assertEquals(3, projection(OBSERVER).skillCheck().totalStrength());
    }

    // "Investigative Committee": the cards put in face up aren't among the face-down ones, and everyone sees what they
    // add up to before the shuffle, while the Destiny cards still lie face down.
    @Test
    void theCardsPutIntoASkillCheckFaceUpCountTheirStrengthBeforeTheShuffle() {
        ops.skillCheck().start(SkillCheckType.ELECTIONS_LOOM); // 8, partial pass 5, politics and leadership
        playAll(CONSOLIDATE); // face down, as a Destiny card

        assertNull(projection(OBSERVER).skillCheck().strength());

        playAll(EXECUTIVE, PLANNING);
        ops.skillCheck().show(1, List.of(EXECUTIVE, PLANNING));

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            val check = projection(viewer).skillCheck();
            assertEquals(1, check.cards().count());
            // Executive Order 2 will match, Strategic Planning 3 won't
            assertEquals(2 - 3, check.strength());
            assertEquals(SkillCheckResult.FAIL, check.standing());
            assertNull(check.totalStrength());
        }
        assertEquals(List.of(CONSOLIDATE), projection(Viewer.sandbox()).skillCheck().cards().cards());

        ops.skillCheck().shuffleAndDivideCards();

        assertEquals(0, projection(OBSERVER).skillCheck().cards().count());
        assertEquals(2 + 1 - 3, projection(OBSERVER).skillCheck().strength());
    }

    // The table draws the strength against the difficulty and the partial pass, in the color of the result it gets.
    @Test
    void aSkillCheckShowsItsColorsItsPartialPassAndTheResultItsStrengthGetsSoFar() {
        ops.skillCheck().start(SkillCheckType.ELECTIONS_LOOM); // 8, partial pass 5, politics and leadership
        playAll(EXECUTIVE, CONSOLIDATE, PLANNING);

        val beforeShuffle = projection(OBSERVER).skillCheck();
        assertEquals(List.of(SkillCardColor.POLITICS, SkillCardColor.LEADERSHIP), beforeShuffle.colors());
        assertEquals(8, beforeShuffle.difficulty());
        assertEquals(5, beforeShuffle.partialPass());
        assertNull(beforeShuffle.standing());

        ops.skillCheck().shuffleAndDivideCards();

        // Executive Order 2 and Consolidate Power 1 match, Strategic Planning 3 doesn't
        assertEquals(2 + 1 - 3, projection(OBSERVER).skillCheck().strength());
        assertEquals(SkillCheckResult.FAIL, projection(OBSERVER).skillCheck().standing());
    }

    @Test
    void theResultASkillCheckGetsSoFarFollowsItsDifficultyAndAPartialPassItCameDownToGoes() {
        ops.skillCheck().start(SkillCheckType.PRISONER_REVOLT); // 11, partial pass 6, politics, leadership and tactics
        playAll(EXECUTIVE, CONSOLIDATE, PLANNING);
        ops.skillCheck().shuffleAndDivideCards();

        assertEquals(6, projection(OBSERVER).skillCheck().strength());
        assertEquals(SkillCheckResult.PARTIAL_PASS, projection(OBSERVER).skillCheck().standing());

        ops.skillCheck().adjustDifficulty(-5);

        val check = projection(OBSERVER).skillCheck();
        assertEquals(6, check.difficulty());
        assertNull(check.partialPass());
        assertEquals(SkillCheckResult.PASS, check.standing());
    }

    // What the cards played before a check do shows to everyone once they are revealed, not before.
    @Test
    void aSkillCheckNamesWhatTheCardsPlayedBeforeItChangeOnceTheyAreRevealed() {
        ops.skillCheck().start(SkillCheckType.HANGAR_ACCIDENT); // 10
        val before = List.of(new SkillCard(4, SCIENTIFIC_RESEARCH), new SkillCard(3, AT_ANY_COST), new SkillCard(3, RESTORE_ORDER),
                new SkillCard(5, A_SECOND_CHANCE));
        before.forEach(ops.player(1)::receiveSkillCard);
        ops.skillCheck().playBeforeSkillCheck(1, before);

        assertEquals(List.of(), projection(OBSERVER).skillCheck().effects());
        assertNull(projection(OBSERVER).skillCheck().miracleFrom());

        ops.skillCheck().revealPlayedBefore();

        val check = projection(OBSERVER).skillCheck();
        assertEquals(List.of(SkillCheckEffect.ENGINEERING_COUNTS_POSITIVE, SkillCheckEffect.TREACHERY_COUNTS_POSITIVE, SkillCheckEffect.RECKLESS,
                SkillCheckEffect.NO_SKILL_CHECK_ABILITIES), check.effects());
        // 4 over the printed difficulty
        assertEquals(10 + 4, check.miracleFrom());
    }

    // A difficulty that dropped while the others still decide would tell them that a "Jury Rigged" lies face down.
    @Test
    void aJuryRiggedPlayedBeforeASkillCheckLowersTheDifficultyOnceRevealed() {
        ops.skillCheck().start(SkillCheckType.ELECTIONS_LOOM); // 8, partial pass 5
        val juryRigged = new SkillCard(1, JURY_RIGGED);
        ops.player(1).receiveSkillCard(juryRigged);
        ops.skillCheck().playBeforeSkillCheck(1, List.of(juryRigged));

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            val check = projection(viewer).skillCheck();
            assertEquals(8, check.difficulty());
            assertEquals(5, check.partialPass());
        }
        assertEquals(8 - 4, projection(Viewer.sandbox()).skillCheck().difficulty());

        ops.skillCheck().revealPlayedBefore();

        val check = projection(OTHER).skillCheck();
        assertEquals(8 - 4, check.difficulty());
        // the difficulty came down under the partial pass number
        assertNull(check.partialPass());
    }

    @Test
    void aSkillCheckMarksIronWillAndNamesTheAbilitiesThatChangeHowItsCardsCountOnceTheyResolve() {
        ops.skillCheck().start(SkillCheckType.ADMIRALS_QUARTERS); // 7

        assertNull(projection(OBSERVER).skillCheck().failPreventedFrom());
        assertNull(projection(OBSERVER).skillCheck().moraleLostAtOrBelow());

        ops.skillCheck().resolveAbility(IRON_WILL);
        ops.skillCheck().resolveAbility(ALL_HANDS_ON_DECK);
        ops.skillCheck().resolveAbility(ESTABLISH_NETWORK);

        val check = projection(OBSERVER).skillCheck();
        // no fail from 4 under the difficulty, 1 morale lost at 0 or less
        assertEquals(7 - 4, check.failPreventedFrom());
        assertEquals(0, check.moraleLostAtOrBelow());
        assertEquals(List.of(SkillCheckEffect.ZERO_STRENGTH_ADDS_ONE, SkillCheckEffect.ENGINEERING_DOUBLED), check.effects());
    }

    @Test
    void everyoneSeesWhatThePlayersWhoDrawAtOncePickedAndWhomTheGameWaitsFor() {
        ops.pickDraw(2, List.of(SkillCardColor.TACTICS, SkillCardColor.TACTICS));
        ops.pickDraw(3, List.of());
        val set = new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(1, PickDrawEvent.class, MAY_DRAW_2)));

        val picks = new PicksAtOnce(PickDrawEvent.class, List.of(
                new PlayerPick(1, false, null, null),
                new PlayerPick(2, true, List.of(SkillCardColor.TACTICS, SkillCardColor.TACTICS), null),
                new PlayerPick(3, true, List.of(), null)));
        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            assertEquals(picks, projection(viewer, set).picks());
        }
        assertInstanceOf(Decide.class, projection(HOLDER, set).input());
        assertEquals(new WaitingFor(List.of(1), PickDrawEvent.class, List.of(), null), projection(OTHER, set).input());
    }

    @Test
    void everyoneSeesWhatThePlayersWhoDiscardAtOncePicked() {
        ops.pickDiscard(2, List.of(CONSOLIDATE));
        val set = new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(1, PickDiscardEvent.class),
                new PlayerDecisionEvent<>(3, PickDiscardEvent.class)));

        val projection = projection(OBSERVER, set);

        assertEquals(new PicksAtOnce(PickDiscardEvent.class, List.of(
                new PlayerPick(1, false, null, null),
                new PlayerPick(2, true, null, List.of(CONSOLIDATE)),
                new PlayerPick(3, false, null, null))), projection.picks());
        assertEquals(new WaitingFor(List.of(1, 3), PickDiscardEvent.class, List.of(), null), projection.input());
    }

    // a set of secret decisions names nobody
    @Test
    void aSecretSetShowsNoPicks() {
        val set = new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class),
                new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class)));

        assertNull(projection(HOLDER, set).picks());
    }

    // "Inspirational Leader" shows from the start of the check of a Crisis Card William Adama drew.
    @Test
    void aSkillCheckNamesThe1sThatCountPositiveOnACrisisCardWilliamAdamaDrew() {
        game.turn().currentPlayerNumber(2); // William Adama
        ops.skillCheck().start(SkillCheckType.HANGAR_ACCIDENT);

        assertEquals(List.of(SkillCheckEffect.ONE_STRENGTH_COUNTS_POSITIVE), projection(OBSERVER).skillCheck().effects());
    }

    private void playAll(SkillCard... cards) {
        for (val card : cards) {
            ops.player(1).receiveSkillCard(card);
        }
        ops.skillCheck().playCards(1, cards);
    }

    @Test
    void cardsInAnOpenInterruptWindowShowToThePlayerWhoPlayedThemAndStayInHisHandForTheOthers() {
        ops.player(1).receiveSkillCard(PLANNING);
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        ops.interrupts().openWindow(new BeforeDieRoll());
        val played = new PlayedInterruptCard(1, PLANNING, null);
        ops.interrupts().play(played);

        assertEquals(List.of(played), projection(HOLDER).turn().windowCards());
        assertEquals(List.of(CONSOLIDATE), player(HOLDER, 1).skillCards().cards());
        for (val viewer : List.of(OTHER, OBSERVER)) {
            assertEquals(List.of(), projection(viewer).turn().windowCards());
            assertEquals(new SkillHand(2, null), player(viewer, 1).skillCards());
        }
    }

    @Test
    void theLossReductionsOfTheTurnShowToEveryoneUntilTheLossTheyReduce() {
        ops.reduceNextLoss(FOOD);
        ops.reduceNextLoss(MORALE);

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            assertEquals(Map.of(FOOD, 1, MORALE, 1), projection(viewer).turn().lossReductions());
        }

        ops.galactica().decreaseResource(FOOD, 2);

        assertEquals(Map.of(MORALE, 1), projection(OBSERVER).turn().lossReductions());
    }

    @Test
    void aLostResourceTokenShowsOutOfTheGameToEveryone() {
        ops.galactica().resolveDamage(GalacticaDamage.FUEL);

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            assertEquals(List.of(GalacticaDamage.FUEL), projection(viewer).removedDamage());
        }
    }

    // what a roll is for, where its outcome changes and whether one more or less changes it show to everyone
    @Test
    void theRollShowsWhatItDecidesToEveryone() {
        ops.startDieRoll(new RollFor(RAIDER_ATTACK, List.of(8), null), 1);
        nextRoll(7);
        ops.rollDie();

        for (val viewer : List.of(HOLDER, OTHER, OBSERVER)) {
            val roll = projection(viewer).turn().dieRoll();
            assertEquals(RAIDER_ATTACK, roll.kind());
            assertEquals(List.of(8), roll.steps());
            assertEquals(0, roll.outcome());
            assertEquals(true, roll.changedByOne());
        }
    }

    @Test
    void theCargoOfACivilianShipShowsToThePlayersWhoLookedAtIt() {
        civilianShips.nextCard(new CivilianShip(2001, 1, 0, 2));
        ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        ops.player(1).lookAtShip(2001);

        assertEquals(new Cargo(1, 0, 2), civilianShip(HOLDER).cargo());
        assertEquals(List.of(2001), player(HOLDER, 1).knownCivilianShips());
        for (val viewer : List.of(OTHER, OBSERVER)) {
            assertNull(civilianShip(viewer).cargo());
            assertEquals(2001, civilianShip(viewer).id());
        }
    }

    @Test
    void thePendingInputGoesToThePlayerWhoAnswersIt() {
        val decision = new AwaitingDecision(new PlayerDecisionEvent<>(1, MoveEvent.class));

        val moves = LegalAnswers.of(game, decision.decision());
        assertEquals(new Decide(1, MoveEvent.class, List.of(), moves, null, List.of(), null), projection(HOLDER, decision).input());
        assertEquals(new WaitingFor(List.of(1), MoveEvent.class, List.of(), null), projection(OTHER, decision).input());
        assertEquals(new WaitingFor(List.of(1), MoveEvent.class, List.of(), null), projection(OBSERVER, decision).input());

        // the second option asks for the move: its answers come with it
        val options = new LinkedHashSet<Followup>(List.of(single(new NoOpEvent(1)), single(new PlayerDecisionEvent<>(1, MoveEvent.class))));
        assertEquals(new Choose(1, List.copyOf(options), List.of(new OptionAnswers(1, moves)), null, List.of(), null),
                projection(HOLDER, new AwaitingChoice(1, options)).input());
        // the others learn that he chooses, not between what
        assertEquals(new WaitingFor(List.of(1), null, List.of(), null), projection(OTHER, new AwaitingChoice(1, options)).input());
    }

    @Test
    void aChoiceNamesTheAbilitiesAndTheQuorumCardsInPlayItOffers() {
        // "Secret Destiny", and the Crisis Card resolves without it
        assertEquals(List.of(new PublicOffer(SecretDestinyEvent.class, true)),
                offers(new SecretDestinyEvent(1, RIOTS_NO_JUMP), new ResolveCrisisCardEvent(RIOTS_NO_JUMP)));
        // beside the sections of a card, which stay his
        assertEquals(List.of(new PublicOffer(ChooseADifferentPathEvent.class, true)),
                offers(new ChooseCrisisSectionEvent(1, RIOTS_NO_JUMP, TOP), new ChooseCrisisSectionEvent(1, RIOTS_NO_JUMP, BOTTOM),
                        new ChooseADifferentPathEvent(1, RIOTS_NO_JUMP)));
        // no miracle, and asked as a decision
        assertEquals(List.of(new PublicOffer(HumanDelusionEvent.class, true)),
                offers(new PlayerDecisionEvent<>(1, HumanDelusionEvent.class), new NoOpEvent(1)));
        // she always uses it: she only picks the card
        assertEquals(List.of(new PublicOffer(ReligiousVisionsEvent.class, false)),
                offers(new ReligiousVisionsEvent(1, RIOTS_NO_JUMP, WATER_SABOTAGED),
                        new ReligiousVisionsEvent(1, WATER_SABOTAGED, RIOTS_NO_JUMP)));
        assertEquals(List.of(new PublicOffer(UseChiefOfStaffEvent.class, true)),
                offers(new UseChiefOfStaffEvent(1), new NoOpEvent(1)));
        assertEquals(List.of(new PublicOffer(ForLoveEvent.class, true)),
                offers(new ForLoveEvent(1, 2, DiscardKind.CHOSEN, 3), new ForcedDiscardEvent(2, DiscardKind.CHOSEN, 3, true)));
        // whoever chooses a discard that "For Love" may make smaller doesn't use it himself
        assertEquals(List.of(), offers(new DrawTraumaEvent(1, 2), new ForcedDiscardEvent(1, DiscardKind.CHOSEN, 3, false)));
    }

    private List<PublicOffer> offers(Event... options) {
        val choice = new AwaitingChoice(1, new LinkedHashSet<>(Arrays.stream(options).map(Followup::single).toList()));
        return ((WaitingFor) projection(OTHER, choice).input()).offers();
    }

    @Test
    void anInputNamesTheEventThatQueuedItAsTheLogShowsIt() {
        val decision = new AwaitingDecision(new PlayerDecisionEvent<>(1, MoveEvent.class));
        val pass = new ScopeOpened(7, 0, new NoOpEvent(2), 2);

        val topic = new Topic(NoOpEvent.class, new NoOpEvent(2));
        assertEquals(topic, ((Decide) projection(HOLDER, decision, pass).input()).topic());
        assertEquals(new WaitingFor(List.of(1), MoveEvent.class, List.of(), topic), projection(OBSERVER, decision, pass).input());

        // a secret scope shows only to its actor, and to a sandbox
        val secret = new ScopeOpened(8, 0, PlayInterruptCardEvent.pass(2), 2);
        assertNull(((Decide) projection(HOLDER, decision, secret).input()).topic());
        assertNull(((WaitingFor) projection(OBSERVER, decision, secret).input()).topic());
        assertEquals(new Topic(PlayInterruptCardEvent.class, null),
                ((WaitingFor) projection(OTHER, decision, secret).input()).topic());
        assertEquals(PlayInterruptCardEvent.pass(2),
                ((Decide) projection(Viewer.sandbox(), decision, secret).input()).topic().details());
    }

    @Test
    void theAnswersOfADecisionAreTheGamesOwn() {
        moveTo(ADMIRALS_QUARTERS, LAURA_ROSLIN);
        val decision = new AwaitingDecision(new PlayerDecisionEvent<>(1, MoveEvent.class));

        val answers = ((Decide) projection(HOLDER, decision).input()).answers();

        assertTrue(answers.events().contains(new MoveEvent(1, RESEARCH_LAB, null)));
        assertFalse(answers.isEmpty());
    }

    @Test
    void whatAPlayerMayDoAtAnyTimeShowsOnlyToHim() {
        // the cards decide what he may reveal: "End the Chase" is met, "Keep Them Docile" waits for the end
        player(1).motiveCards().addOnTop(MotiveCard.END_THE_CHASE, MotiveCard.KEEP_THEM_DOCILE);
        galacticaBoard.damage(FTL_CONTROL);
        val reveal = List.<Event>of(new RevealMotiveCardEvent(1, MotiveCard.END_THE_CHASE));

        assertEquals(reveal, reveals(projection(HOLDER), 1));
        assertEquals(reveal, reveals(projection(Viewer.sandbox()), 1));
        for (val viewer : List.of(OTHER, OBSERVER)) {
            assertTrue(projection(viewer).anytime().stream().noneMatch(answers -> answers.player() == 1));
        }
        ops.endGame(Team.CYLONS, List.of(1));
        assertEquals(List.of(), projection(HOLDER).anytime());
    }

    @Test
    void nobodyElseLearnsWhoAnswersASecretInput() {
        val secret = new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class));

        assertEquals(new Decide(1, PlayInterruptCardEvent.class, List.of(), LegalAnswers.of(game, secret.decision()), null, List.of(), null),
                projection(HOLDER, secret).input());
        assertEquals(new Waiting(null), projection(OTHER, secret).input());
        assertEquals(new Waiting(null), projection(OBSERVER, secret).input());

        // the window asks each of its players, so it names none of them
        val window = new OpenInterruptWindowEvent(new BeforeDieRoll());
        val opened = new ScopeOpened(9, 0, window, 0);
        val topic = new Topic(OpenInterruptWindowEvent.class, window);
        assertEquals(new Waiting(topic), projection(OTHER, secret, opened).input());
        assertEquals(new Waiting(topic), projection(OBSERVER, secret, opened).input());
    }

    // The hint under the answers: the toggles that would pass the window for its holder, his card's last (AutoPass).
    @Test
    void anInputTheTogglesCanPassNamesThem() {
        ops.player(1).receiveSkillCard(PLANNING);
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.interrupts().openWindow(new BeforeDieRoll());
        val window = new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class));

        val decide = (Decide) projection(HOLDER, window).input();
        val toggles = decide.passToggles();

        assertEquals(1, toggles.size());
        assertEquals(PassToggles.card(PLANNING.type()), toggles.getFirst().getLast());
        // the answer that plays no card, which the toggles would send
        assertEquals(new PlayInterruptCardEvent(1, List.of(), null), decide.pass());
    }

    // Each player of the set sees his own decision, and nobody learns who else it asks: a sandbox answers it in order.
    @Test
    void aSetOfDecisionsShowsEachOfItsPlayersOnlyHisOwn() {
        val holders = new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class);
        val others = new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class);
        val set = new AwaitingDecisions(List.of(others, holders));
        val window = new OpenInterruptWindowEvent(new BeforeDieRoll());
        val opened = new ScopeOpened(9, 0, window, 0);
        val topic = new Topic(OpenInterruptWindowEvent.class, window);

        assertEquals(new Decide(1, PlayInterruptCardEvent.class, List.of(), LegalAnswers.of(game, holders), topic, List.of(), null),
                projection(HOLDER, set, opened).input());
        assertEquals(new Decide(2, PlayInterruptCardEvent.class, List.of(), LegalAnswers.of(game, others), topic, List.of(), null),
                projection(OTHER, set, opened).input());
        assertEquals(new Waiting(topic), projection(Viewer.player(3), set, opened).input());
        assertEquals(new Waiting(topic), projection(OBSERVER, set, opened).input());
        assertEquals(2, ((Decide) projection(Viewer.sandbox(), set, opened).input()).player());
    }

    @Test
    void everythingShowsToEveryoneOnceTheGameHasEnded() {
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        loyaltyDeck.nextCard(NOT_CYLON);
        ops.player(1).drawLoyaltyCards(1);
        ops.endGame(Team.HUMANS, List.of(1, 2, 3));

        val observed = projection(OBSERVER);
        assertEquals(new Outcome(Team.HUMANS, List.of(1, 2, 3)), observed.outcome());
        assertNull(observed.input());
        assertEquals(List.of(CONSOLIDATE), observed.players().getFirst().skillCards().cards());
        assertEquals(List.of(NOT_CYLON), observed.players().getFirst().loyaltyCards().cards());
    }

    // The sandbox's one user plays every seat: every hidden item of the table shows, the draw piles too.
    @Test
    void theSandboxSeesEverythingHidden() {
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        loyaltyDeck.nextCard(NOT_CYLON, NOT_CYLON_SELFISH);
        ops.player(2).drawLoyaltyCards(1);
        ops.player(3).lookAtLoyaltyCard(2);
        ops.titles().assignPresident(LAURA_ROSLIN);
        quorumDeck.nextCard(QuorumCard.values()[0]);
        ops.titles().drawQuorumCard();
        civilianShips.nextCard(new CivilianShip(2001, 1, 0, 2));
        ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        ops.player(2).receiveSkillCard(PLANNING);
        ops.interrupts().openWindow(new BeforeDieRoll());
        val played = new PlayedInterruptCard(2, PLANNING, null);
        ops.interrupts().play(played);
        val secret = new AwaitingDecision(new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class));

        val sandbox = projection(Viewer.sandbox(), secret);

        assertEquals(List.of(CONSOLIDATE), sandbox.players().get(0).skillCards().cards());
        assertEquals(List.of(NOT_CYLON), sandbox.players().get(1).loyaltyCards().cards());
        assertEquals(1, sandbox.players().get(2).seenLoyaltyCards().size());
        assertEquals(List.of(QuorumCard.values()[0]), sandbox.presidentHand().cards());
        assertEquals(new Cargo(1, 0, 2), civilianShip(Viewer.sandbox()).cargo());
        assertEquals(List.of(played), sandbox.turn().windowCards());
        // a secret input in full
        assertEquals(new Decide(3, PlayInterruptCardEvent.class, List.of(), LegalAnswers.of(game, secret.decision()), null, List.of(), null),
                sandbox.input());
        assertEquals(game.decks().deck(DeckId.CRISIS).cards(), sandbox.decks().stream()
                .filter(deck -> deck.deck() == DeckId.CRISIS).findFirst().orElseThrow().drawPile());
    }

    // Anyone else at a sandbox sees what its user sees, and is asked nothing: he waits for whom the user answers.
    @Test
    void aSandboxsObserverSeesWhatItsUserSeesAndAnswersNothing() {
        ops.player(1).receiveSkillCard(CONSOLIDATE);
        loyaltyDeck.nextCard(NOT_CYLON, NOT_CYLON_SELFISH);
        ops.player(2).drawLoyaltyCards(1);
        ops.titles().assignPresident(LAURA_ROSLIN);
        quorumDeck.nextCard(QuorumCard.values()[0]);
        ops.titles().drawQuorumCard();
        civilianShips.nextCard(new CivilianShip(2001, 1, 0, 2));
        ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        ops.player(2).receiveSkillCard(PLANNING);
        ops.interrupts().openWindow(new BeforeDieRoll());
        ops.interrupts().play(new PlayedInterruptCard(2, PLANNING, null));
        player(1).motiveCards().addOnTop(MotiveCard.END_THE_CHASE);
        galacticaBoard.damage(FTL_CONTROL);
        val secret = new AwaitingDecision(new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class));
        val pass = new ScopeOpened(8, 0, PlayInterruptCardEvent.pass(2), 2);
        val observer = Viewer.sandboxObserver();

        val sandbox = projection(Viewer.sandbox(), secret, pass);
        val watched = projection(observer, secret, pass);

        assertEquals(sandbox.players(), watched.players());
        assertEquals(sandbox.presidentHand(), watched.presidentHand());
        assertEquals(sandbox.decks(), watched.decks());
        assertEquals(sandbox.turn(), watched.turn());
        assertEquals(civilianShip(Viewer.sandbox()).cargo(), civilianShip(observer).cargo());
        // a secret input names its player to him, with the scope that queued it in full
        assertEquals(new WaitingFor(List.of(3), PlayInterruptCardEvent.class, List.of(), new Topic(PlayInterruptCardEvent.class, PlayInterruptCardEvent.pass(2))),
                watched.input());
        assertFalse(sandbox.anytime().isEmpty());
        assertEquals(List.of(), watched.anytime());
        // a set: the one its user answers first
        val set = new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class),
                new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class)));
        assertEquals(new WaitingFor(List.of(2), PlayInterruptCardEvent.class, List.of(), null), projection(observer, set).input());
    }

    private GameProjection projection(Viewer viewer) {
        return GameProjection.of(game, Optional.empty(), viewer);
    }

    private GameProjection projection(Viewer viewer, PendingInput input, ScopeOpened asking) {
        return GameProjection.of(game, Optional.of(input), Optional.of(asking), viewer);
    }

    private GameProjection projection(Viewer viewer, PendingInput input) {
        return GameProjection.of(game, Optional.of(input), viewer);
    }

    // The test fixtures add an anytime event of their own.
    private static List<Event> reveals(GameProjection projection, int player) {
        return projection.anytime().stream()
                .filter(answers -> answers.player() == player)
                .flatMap(answers -> answers.answers().events().stream())
                .filter(RevealMotiveCardEvent.class::isInstance)
                .toList();
    }

    private PlayerProjection player(Viewer viewer, int number) {
        return projection(viewer).players().get(number - 1);
    }

    private DeckProjection deck(Viewer viewer, DeckId id) {
        return projection(viewer).decks().stream().filter(deck -> deck.deck() == id).findFirst().orElseThrow();
    }

    private ShipProjection civilianShip(Viewer viewer) {
        return projection(viewer).galactica().ships().stream()
                .filter(ship -> ship.type() == xyz.zlatanov.frakkintoasters.state.ship.ShipType.CIVILIAN)
                .findFirst()
                .orElseThrow();
    }
}
