package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.HANGAR_DECK;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESEARCH_LAB;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESURRECTION_SHIP;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard.FIGHTING_BLIND;

// "When eliminating a player, first resolve the execution of his character" (rule 15.4.1.1).
class EliminatePlayerEventProcessorTest extends EventTestHarness<EliminatePlayerEvent> {

    private int morale;

    @BeforeEach
    void setUp() {
        player(1).character(GAIUS_BALTAR);
        moveTo(RESEARCH_LAB, GAIUS_BALTAR);
        player(2).character(KARA_STARBUCK_THRACE);
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        morale = galacticaBoard.morale();
    }

    // "Including any loss of morale for executing a human. However, an eliminated human player does not choose a new
    // character."
    @Test
    void aHumanCostsMoraleAndChoosesNoNewCharacter() {
        player(2).loyaltyCards().addOnTop(NOT_CYLON);

        execute(new EliminatePlayerEvent(2));

        assertEquals(morale - 1, galacticaBoard.morale());
        assertOut();
    }

    // "He follows the normal steps for execution, including revealing one "You Are a Cylon" card, but the character is
    // not moved to the Resurrection Ship" (rule 15.3.1).
    @Test
    void anUnrevealedCylonRevealsHisCardAndCostsNoMorale() {
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG);

        execute(new EliminatePlayerEvent(2));

        assertEquals(morale, galacticaBoard.morale());
        assertEquals(List.of(CYLON_SEND_TO_BRIG), player(2).loyaltyCards().revealedCards());
        assertOut();
    }

    // "Eliminated Cylon players do not move their characters to the "Resurrection Ship," but instead return their
    // character sheets and tokens to the game box and discard any Super Crisis Cards they have."
    @Test
    void aRevealedCylonDiscardsHisSuperCrisisCards() {
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
        moveTo(RESURRECTION_SHIP, KARA_STARBUCK_THRACE);
        player(2).superCrisisCards().addOnTop(FIGHTING_BLIND);
        val discarded = game.decks().deck(DeckId.SUPER_CRISIS).discardedCards();
        assertTrue(discarded.isEmpty());

        execute(new EliminatePlayerEvent(2));

        assertEquals(morale, galacticaBoard.morale());
        assertTrue(player(2).superCrisisCards().isEmpty());
        assertEquals(List.of(FIGHTING_BLIND), game.decks().deck(DeckId.SUPER_CRISIS).discardedCards());
        assertOut();
    }

    private void assertOut() {
        assertTrue(player(2).eliminated());
        assertNull(player(2).character());
        assertEquals(Optional.empty(), game.locate(KARA_STARBUCK_THRACE));
        assertTrue(game.removedComponents().contains(KARA_STARBUCK_THRACE));
    }
}
