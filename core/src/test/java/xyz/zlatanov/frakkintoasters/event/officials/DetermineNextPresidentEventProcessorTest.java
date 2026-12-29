package xyz.zlatanov.frakkintoasters.event.officials;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;

class DetermineNextPresidentEventProcessorTest extends EventTestHarness<DetermineNextPresidentEvent> {


    @BeforeEach
    void setUp() {
        setUpGame(2);
        player(1).character(GAIUS_BALTAR);
        player(2).character(LAURA_ROSLIN);
    }

    @Test
    void shouldRespectLineOfSuccession() {
        execute(new DetermineNextPresidentEvent());
        assertEquals(LAURA_ROSLIN, president());
    }

    @Test
    void shouldDistributeQuorumCard() {
        execute(new DetermineNextPresidentEvent());
        assertEquals(1, presidentHand.size());
    }

    @Test
    void shouldIgnoreExcludedPlayer() {
        execute(new DetermineNextPresidentEvent(2));
        assertEquals(GAIUS_BALTAR, president());
    }

    // The others eliminated or revealed: with nobody to give it to, the last human keeps the title.
    @Test
    void theLastHumanKeepsTheTitle() {
        president(LAURA_ROSLIN);
        revealCylon();

        execute(new DetermineNextPresidentEvent(2));

        assertEquals(LAURA_ROSLIN, president());
    }

    // Every other human left behind on New Caprica and executed (rule 14.6), and the President a revealed Cylon: the title
    // stays vacant.
    @Test
    void theTitleStaysVacantWithNoHumanLeft() {
        president(LAURA_ROSLIN);
        ops.player(1).removeCharacter();
        player(2).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE).reveal(CYLON_REDUCE_MORALE);

        execute(new DetermineNextPresidentEvent(2));

        assertNull(president());
    }
}