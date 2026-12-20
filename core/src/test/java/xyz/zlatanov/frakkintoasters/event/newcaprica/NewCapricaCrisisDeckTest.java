package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.deck.PlaceCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.jump.GasCloudEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.DeckProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CRISIS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.NEW_CAPRICA_CRISIS;

/**
 * The New Caprica Crisis deck (new-caprica-plan.md's decisions 10 and 11): set aside at the start (rule A3.6.1), the
 * Crisis deck from the phase's setup on (rule 14.2 step 6), and the deck "Gas Cloud" looks at when its jump begins the
 * phase (rule A2.3.14.1).
 * <p>
 * Kara "Starbuck" Thrace is player 1, the current player and the Admiral, in "Command"; Laura Roslin, player 2, is the
 * President, in the "President's Office"; Gaius Baltar, player 3, is in the "Research Lab".
 */
class NewCapricaCrisisDeckTest extends NewCapricaHarness {

    @BeforeEach
    void setUp() {
        newGame(3);
        ops.setUpNewCaprica();
        seat(1, KARA_STARBUCK_THRACE, COMMAND);
        seat(2, LAURA_ROSLIN, PRESIDENTS_OFFICE);
        seat(3, GAIUS_BALTAR, RESEARCH_LAB);
        admiral(KARA_STARBUCK_THRACE);
        president(LAURA_ROSLIN);
    }

    // The 30 cards shuffled and set aside; the Crisis deck is Kobol's.
    @Test
    void theStartSetsTheNewCapricaDeckAside() {
        assertEquals(Set.copyOf(CrisisCard.NEW_CAPRICA), Set.copyOf(deck(NEW_CAPRICA_CRISIS).cards()));
        assertEquals(30, deck(NEW_CAPRICA_CRISIS).size());
        assertEquals(Game.builder(3).build().decks().crisis().size(), deck(CRISIS).size());
        assertTrue(deck(CRISIS).cards().stream().noneMatch(CrisisCard.NEW_CAPRICA::contains));
    }

    // The draw and discard piles leave the game, the set-aside deck becomes the draw pile in its order, and the card in
    // play stays until the turn ends, when it leaves the game too (decision 10).
    @Test
    void thePhaseMakesItTheCrisisDeck() {
        val setAside = deck(NEW_CAPRICA_CRISIS).cards();
        val discarded = playAndDiscard();
        val inPlay = ops.player(1).drawCrisisCard();
        ops.playCrisisCard(inPlay);

        play(new NewCapricaPhaseEvent());

        assertEquals(setAside, deck(CRISIS).cards());
        assertEquals(List.of(), deck(CRISIS).discardedCards());
        assertEquals(0, deck(NEW_CAPRICA_CRISIS).size());
        assertTrue(game.removedComponents().contains(discarded));
        assertEquals(List.of(inPlay), game.turn().crisisCards());

        ops.discardCrisisCards();

        assertTrue(game.removedComponents().contains(inPlay));
        assertEquals(List.of(), deck(CRISIS).discardedCards());
        val drawn = playAndDiscard();
        assertEquals(List.of(drawn), deck(CRISIS).discardedCards());
    }

    // Every effect on the Crisis deck then reaches the New Caprica one, its reshuffle too (rules 8.5.4, 13.4).
    @Test
    void anEmptiedDeckReshufflesItsNewCapricaCards() {
        play(new NewCapricaPhaseEvent());
        val drawn = new ArrayList<CrisisCard>();
        for (int i = 0; i < 30; i++) {
            drawn.add(playAndDiscard());
        }

        val first = ops.player(1).drawCrisisCard();

        assertEquals(Set.copyOf(CrisisCard.NEW_CAPRICA), Set.copyOf(drawn));
        assertTrue(CrisisCard.NEW_CAPRICA.contains(first));
        assertEquals(29, deck(CRISIS).size() + deck(CRISIS).discardedCards().size());
        assertTrue(deck(CRISIS).cards().stream().allMatch(CrisisCard.NEW_CAPRICA::contains));
        assertTrue(deck(CRISIS).discardedCards().stream().allMatch(CrisisCard.NEW_CAPRICA::contains));
    }

    // "Gas Cloud" at the jump that reaches 7 distance looks at the set-aside deck, and the cards go back on it, the
    // phase being yet to begin (decision 11).
    @Test
    void gasCloudLooksAtTheSetAsideDeckAtThePhasesJump() {
        reach(DESOLATE_MOON, ASTEROID_FIELD, GAS_CLOUD);
        val top = List.copyOf(deck(NEW_CAPRICA_CRISIS).cards().subList(0, 3));
        val crisis = deck(CRISIS).size();

        run(new GasCloudEvent(1));

        assertEquals(27, deck(NEW_CAPRICA_CRISIS).size());
        assertEquals(crisis, deck(CRISIS).size());
        play(new PlaceCrisisCardsEvent(1, List.of(top.get(2), top.get(1)), List.of(top.get(0))));
        assertEquals(List.of(top.get(2), top.get(1)), deck(NEW_CAPRICA_CRISIS).cards().subList(0, 2));
        assertEquals(top.get(0), deck(NEW_CAPRICA_CRISIS).cards().getLast());
    }

    @Test
    void gasCloudLooksAtTheCrisisDeckBeforeThat() {
        reach(DESOLATE_MOON, ASTEROID_FIELD);
        val crisis = deck(CRISIS).size();

        run(new GasCloudEvent(1));

        assertEquals(crisis - 3, deck(CRISIS).size());
        assertEquals(30, deck(NEW_CAPRICA_CRISIS).size());
    }

    // A Kobol game has no set-aside deck: "Gas Cloud" looks at the Crisis deck at any distance.
    @Test
    void gasCloudInAKobolGame() {
        setUpGame(3);
        seat(1, KARA_STARBUCK_THRACE, COMMAND);
        admiral(KARA_STARBUCK_THRACE);
        reach(DESOLATE_MOON, ASTEROID_FIELD, GAS_CLOUD);
        val crisis = deck(CRISIS).size();

        run(new GasCloudEvent(1));

        assertEquals(crisis - 3, deck(CRISIS).size());
    }

    // The set-aside deck shows its size in a New Caprica game alone, so a Kobol game's projection stays as it was.
    @Test
    void theDecksShowTheSetAsideDeckUnderNewCapricaAlone() {
        assertEquals(Optional.of(30), deckSize(NEW_CAPRICA_CRISIS));

        setUpGame(3);

        assertEquals(Optional.empty(), deckSize(NEW_CAPRICA_CRISIS));
        assertTrue(deckSize(CRISIS).isPresent());
    }

    private Deck<CrisisCard> deck(DeckId id) {
        return game.decks().deck(id);
    }

    private CrisisCard playAndDiscard() {
        val card = ops.player(1).drawCrisisCard();
        ops.playCrisisCard(card);
        ops.discardCrisisCards();
        return card;
    }

    private void reach(DestinationCard... cards) {
        for (val card : cards) {
            ops.galactica().reachDestination(card);
        }
    }

    private Optional<Integer> deckSize(DeckId id) {
        return GameProjection.of(game, Optional.empty(), Viewer.player(1)).decks().stream()
                .filter(deck -> deck.deck() == id)
                .map(DeckProjection::size)
                .findFirst();
    }
}
