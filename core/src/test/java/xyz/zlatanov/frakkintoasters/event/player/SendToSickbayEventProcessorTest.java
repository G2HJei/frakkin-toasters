package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARL_HELO_AGATHON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;

class SendToSickbayEventProcessorTest extends EventTestHarness<SendToSickbayEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(LEE_APOLLO_ADAMA);
    }

    @Test
    void shouldSendTargetPlayerToSickbay() {
        moveTo(COMMAND, LEE_APOLLO_ADAMA);

        execute(new SendToSickbayEvent(2));

        assertEquals(SICKBAY, locate(LEE_APOLLO_ADAMA));
    }

    // "Stranded - ... While not on the game board, you may not move, be moved, or take actions."
    @Test
    void shouldLeaveACharacterOffTheBoardAlone() {
        player(3).character(KARL_HELO_AGATHON);

        execute(new SendToSickbayEvent(3));

        assertTrue(game.locate(KARL_HELO_AGATHON).isEmpty());
    }

    // A fail queued before his reveal names him all the same; a revealed Cylon ignores it (rule 6.1.2.1).
    @Test
    void shouldLeaveARevealedCylonWhereHeIs() {
        moveTo(RESURRECTION_SHIP, KARA_STARBUCK_THRACE);
        revealCylon();

        execute(new SendToSickbayEvent(1));

        assertEquals(RESURRECTION_SHIP, locate(KARA_STARBUCK_THRACE));
    }

    @Test
    void shouldLandPilotedViper() {
        assertLandedInReserves(viperAt(GALACTICA_SPACE_1));
    }

    @Test
    void shouldLandPilotedViperMarkVII() {
        assertLandedInReserves(viperMarkVIIAt(GALACTICA_SPACE_1));
    }

    @Test
    void shouldLandPilotedAssaultRaptor() {
        assertLandedInReserves(assaultRaptorAt(GALACTICA_SPACE_1));
    }

    private void assertLandedInReserves(HumanFighter fighter) {
        ops.player(2).pilot(fighter.id());

        execute(new SendToSickbayEvent(2));

        assertEquals(SICKBAY, locate(LEE_APOLLO_ADAMA));
        assertTrue(galacticaBoard.reserves().contains(fighter));
        assertFalse(galacticaBoard.shipsInSpace().containsKey(fighter));
        assertNull(fighter.pilot());
    }

    // "If a character is in the "Brig", and a card sends him to "Sickbay" he is not moved from the "Brig"" (rule 9.3.2)
    @Test
    void shouldLeaveACharacterInTheBrig() {
        moveTo(BRIG, LEE_APOLLO_ADAMA);

        execute(new SendToSickbayEvent(2));

        assertEquals(BRIG, locate(LEE_APOLLO_ADAMA));
    }

    @Test
    void shouldSendSomeoneWhoIsPlaying() {
        assertInvalid(new SendToSickbayEvent(4));
    }
}
