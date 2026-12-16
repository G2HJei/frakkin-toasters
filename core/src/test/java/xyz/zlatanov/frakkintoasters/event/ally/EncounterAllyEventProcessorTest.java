package xyz.zlatanov.frakkintoasters.event.ally;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.Game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.BILLY_KEIKEYA;
import static xyz.zlatanov.frakkintoasters.state.board.Location.ADMINISTRATION;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

// Who encounters an ally (rules 8.3.6, 6.2.1.4). AllyTest plays the encounter's outcomes.
class EncounterAllyEventProcessorTest extends EventTestHarness<EncounterAllyEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(CAPRICA_SIX);
        player(2).character(LAURA_ROSLIN);
        moveTo(ADMINISTRATION, CAPRICA_SIX);
        moveTo(ADMINISTRATION, LAURA_ROSLIN);
        ops.allies().place(BILLY_KEIKEYA, null); // no token on it, so no result before the draw
    }

    // "... may encounter Ally Cards exactly the same as any human player." (rule 6.2.1.4)
    @Test
    void anInfiltratingCylonLeaderEncounters() {
        player(1).infiltrateGalactica();
        assertEquals(single(new EncounterAllyEvent(1, BILLY_KEIKEYA)), offer(1));

        execute(new EncounterAllyEvent(1, BILLY_KEIKEYA));

        assertFollowup(new DrawAllyEvent(1, true));
        assertTrue(game.allies().inPlay().isEmpty());
    }

    @Test
    void aCylonLeaderWhoDoesNotInfiltrateEncountersNone() {
        assertEquals(NONE, offer(1));

        assertInvalid(new EncounterAllyEvent(1, BILLY_KEIKEYA));
    }

    @Test
    void aRevealedCylonEncountersNone() {
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
        assertEquals(NONE, offer(2));

        assertInvalid(new EncounterAllyEvent(2, BILLY_KEIKEYA));
    }

    private Followup offer(int playerNumber) {
        return EncounterAllyEventProcessor.offer(game, player(playerNumber));
    }
}
