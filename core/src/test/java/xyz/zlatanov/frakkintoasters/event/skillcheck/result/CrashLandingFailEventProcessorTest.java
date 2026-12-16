package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.CAPRICA;
import static xyz.zlatanov.frakkintoasters.state.board.Location.COMMAND;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FUEL;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

class CrashLandingFailEventProcessorTest extends EventTestHarness<CrashLandingFailEvent> {

    private static final int ADMIRAL = 2;

    @BeforeEach
    void setUp() {
        player(1).character(FELIX_GAETA);
        moveTo(COMMAND, FELIX_GAETA);
        player(ADMIRAL).character(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
    }

    // "The Admiral may spend 1 fuel": the option that names him makes the choice his, not the current player's.
    @Test
    void theAdmiralChoosesBetweenFuelAndMoraleWithSickbay() {
        execute(new CrashLandingFailEvent());

        assertFollowup(one(
                single(new LoseResourceEvent(FUEL, 1)),
                all(new NoOpEvent(ADMIRAL), new LoseResourceEvent(MORALE, 1), new SendToSickbayEvent(1))));
    }

    // A revealed Cylon resolving the card at "Caprica" stays there (rule 6.1.2.1).
    @Test
    void shouldNotSendARevealedCylonToSickbay() {
        moveTo(CAPRICA, FELIX_GAETA);
        revealCylon();

        execute(new CrashLandingFailEvent());

        assertFollowup(one(
                single(new LoseResourceEvent(FUEL, 1)),
                all(new NoOpEvent(ADMIRAL), new LoseResourceEvent(MORALE, 1))));
    }
}
