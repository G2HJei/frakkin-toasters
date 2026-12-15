package xyz.zlatanov.frakkintoasters.event.character;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.discard;
import static xyz.zlatanov.frakkintoasters.state.board.Location.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.COMMAND;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.ABANDON_GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RIOTS_NO_JUMP;

class ResolveDifferentPathEventProcessorTest extends EventTestHarness<ResolveDifferentPathEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(SAUL_TIGH);
        moveTo(COMMAND, SAUL_TIGH);
        player(2).character(LEE_ADAMA);
        moveTo(ADMIRALS_QUARTERS, LEE_ADAMA);
        ops.playCrisisCard(RIOTS_NO_JUMP);
    }

    // "Moral Compass" didn't change it: the current player discards 5 Skill Cards.
    @Test
    void theCurrentPlayerDiscardsFive() {
        execute(new ResolveDifferentPathEvent(RIOTS_NO_JUMP));

        assertFollowup(discard(1, 5));
    }

    @Test
    void onlyOnTheCardBeingResolved() {
        assertInvalid(new ResolveDifferentPathEvent(ABANDON_GALACTICA));
    }
}
