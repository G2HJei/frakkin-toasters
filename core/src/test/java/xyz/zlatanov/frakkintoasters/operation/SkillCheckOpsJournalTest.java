package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsDiscarded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.CardsLost;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.*;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.ALL_HANDS_ON_DECK;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BAIT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.RED_TAPE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.BRIG;

class SkillCheckOpsJournalTest extends TestHarness {

    SkillCheckType type  = SkillCheckType.values()[0];
    SkillCard      card  = new SkillCard(3, CONSOLIDATE_POWER);
    SkillCheckPile pile = type.skillCheckColors().contains(POLITICS) ? SkillCheckPile.MATCHING : SkillCheckPile.NON_MATCHING;

    // Face down, even onto an empty pile: "Guts and Initiative" skips the Destiny cards.
    @Test
    void playedCardsLeaveTheHandAndLandFaceDown() {
        game.player(1).gainSkillCards(card);

        ops.skillCheck().start(type, 2);
        ops.skillCheck().playCards(1, card);

        assertEquals(List.of(
                new SkillCheckStarted(type),
                new TargetChosen(2),
                new CardsLost(1, PlayerPile.SKILL, List.of(card)),
                new CardsPlaced(SkillCheckPile.CARDS, List.of(card), true)), journal.facts());
        assertNoSkillCards(1);
        assertEquals(List.of(card), game.activeSkillCheck().cards().cards());
        assertEquals(List.of(), game.activeSkillCheck().pile(pile).cards());
    }

    // After the division, e.g. "Force Their Hand": face up on its pile.
    @Test
    void cardsPlayedAfterTheDivisionLandFaceUpOnTheirPile() {
        game.player(1).gainSkillCards(card);
        ops.skillCheck().start(type);
        ops.skillCheck().shuffleAndDivideCards();

        ops.skillCheck().playCards(1, card);

        assertEquals(List.of(card), game.activeSkillCheck().pile(pile).cards());
        assertEquals(List.of(), game.activeSkillCheck().cards().cards());
    }

    @Test
    void discardingFromTheCheckLogsTheRemovalAndTheDiscard() {
        game.player(1).gainSkillCards(card);
        ops.skillCheck().start(type);
        ops.skillCheck().playCards(1, card);
        ops.skillCheck().shuffleAndDivideCards();
        val before = journal.facts().size();

        ops.skillCheck().discard(card);

        assertEquals(List.of(new CardRemoved(card, null), new CardsDiscarded(DeckId.POLITICS, List.of(card))),
                journal.facts().subList(before, journal.facts().size()));
        assertEquals(List.of(card), politicsDeck.discardedCards());
    }

    @Test
    void dividingTheCardsLogsWhatWasDrawnAndWhereItWent() {
        val second = new SkillCard(1, CONSOLIDATE_POWER);
        destinyDeck.addOnTop(card, second);
        ops.skillCheck().start(type);
        ops.skillCheck().playFromDestinyDeck(2);
        val before = journal.facts().size();

        ops.skillCheck().shuffleAndDivideCards();

        assertEquals(List.of(
                new CardsDrawn(SkillCheckPile.CARDS, List.of(card, second)),
                new CardsPlaced(pile, List.of(card, second), false),
                new CardsDivided()),
                journal.facts().subList(before, journal.facts().size()));
        assertTrue(game.activeSkillCheck().cardsDivided());
        assertEquals(List.of(card, second), game.activeSkillCheck().pile(pile).cards());
    }

    // The first card ends on top: "Probation" looks at the cards its holder just put in, the top of the pile.
    @Test
    void cardsPlayedTogetherLeaveTheHandAndLandFaceDownInOneMove() {
        val second = new SkillCard(1, CONSOLIDATE_POWER);
        game.player(1).gainSkillCards(card, second);
        ops.skillCheck().start(type);
        val before = journal.facts().size();

        ops.skillCheck().playCards(1, card, second);

        assertEquals(List.of(
                new CardsLost(1, PlayerPile.SKILL, List.of(card, second)),
                new CardsPlaced(SkillCheckPile.CARDS, List.of(card, second), true)),
                journal.facts().subList(before, journal.facts().size()));
        assertEquals(List.of(card, second), game.activeSkillCheck().cards().cards());
    }

    // The report and the log pair the cards that leave the hand with the pile they go on.
    @Test
    void cardsPlayedAfterTheDivisionLeaveTheHandOnePileAtATime() {
        val bait = new SkillCard(2, BAIT);
        val second = new SkillCard(1, CONSOLIDATE_POWER);
        game.player(1).gainSkillCards(card, bait, second);
        ops.skillCheck().start(BRIG);
        ops.skillCheck().shuffleAndDivideCards();
        val before = journal.facts().size();

        ops.skillCheck().playCards(1, card, bait, second);

        assertEquals(List.of(
                new CardsLost(1, PlayerPile.SKILL, List.of(card, second)),
                new CardsPlaced(SkillCheckPile.MATCHING, List.of(card, second), true),
                new CardsLost(1, PlayerPile.SKILL, List.of(bait)),
                new CardsPlaced(SkillCheckPile.NON_MATCHING, List.of(bait), true)),
                journal.facts().subList(before, journal.facts().size()));
    }

    @Test
    void theEndTakesEachPileAtOnceAndDiscardsOneDeckAtATime() {
        val bait = new SkillCard(2, BAIT);
        val second = new SkillCard(1, CONSOLIDATE_POWER);
        game.player(1).gainSkillCards(card, bait, second);
        ops.skillCheck().start(BRIG);
        ops.skillCheck().playCards(1, card, bait, second);
        ops.skillCheck().shuffleAndDivideCards();
        val before = journal.facts().size();

        ops.skillCheck().end();

        assertEquals(List.of(
                new CardsDrawn(SkillCheckPile.MATCHING, List.of(card, second)),
                new CardsDrawn(SkillCheckPile.NON_MATCHING, List.of(bait)),
                new CardsDiscarded(DeckId.POLITICS, List.of(card, second)),
                new CardsDiscarded(DeckId.TREACHERY, List.of(bait)),
                new SkillCheckEnded()),
                journal.facts().subList(before, journal.facts().size()));
        assertEquals(List.of(card, second), politicsDeck.discardedCards());
        assertEquals(List.of(bait), treacheryDeck.discardedCards());
    }

    // A card of strength 0 put in after All Hands on Deck adds 1 too, e.g. one "Force Their Hand" adds.
    @Test
    void aCardOfStrength0PutInAfterAllHandsOnDeckGoesOnTheMatchingPile() {
        val zero = new SkillCard(0, RED_TAPE);
        game.player(1).gainSkillCards(card, zero);
        ops.skillCheck().start(SkillCheckType.ADMIRALS_QUARTERS); // leadership and tactics
        ops.skillCheck().shuffleAndDivideCards();
        ops.skillCheck().resolveAbility(ALL_HANDS_ON_DECK);

        ops.skillCheck().playCards(1, card, zero);

        assertEquals(List.of(zero), game.activeSkillCheck().matchingPile().cards());
        assertEquals(List.of(card), game.activeSkillCheck().nonMatchingPile().cards());
    }
}
