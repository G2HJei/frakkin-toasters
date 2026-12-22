package xyz.zlatanov.frakkintoasters.event.action.mutiny;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.PEACEFUL_RESISTANCE;

import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class PeacefulResistanceEventProcessorTest extends EventTestHarness<PeacefulResistanceEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(KARA_STARBUCK_THRACE);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        moveTo(ADMIRALS_QUARTERS, WILLIAM_ADAMA);
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        president(LAURA_ROSLIN);
        admiral(WILLIAM_ADAMA);
        cag(KARA_STARBUCK_THRACE);
        player(1).mutinyCards().addOnTop(PEACEFUL_RESISTANCE);
    }

    @Test
    void thePlayerGoesToSickbayThenRolls() {
        execute(new PeacefulResistanceEvent(1));

        assertFollowup(all(single(new SendToSickbayEvent(1)), rollDie(1, PeacefulResistanceResultEventProcessor.ROLL_FOR, new PeacefulResistanceResultEvent()),
                single(new DiscardPlayedMutinyCardEvent(PEACEFUL_RESISTANCE))));
    }

    // ""Peaceful Resistance" can be played by a character in the "Brig" (even the Admiral), but he remains in the
    // "Brig"" (rule A2.3.3.1): SendToSickbayEvent leaves him there.
    @Test
    void theAdmiralInTheBrigMayPlayIt() {
        player(2).mutinyCards().addOnTop(PEACEFUL_RESISTANCE);
        moveTo(BRIG, WILLIAM_ADAMA);

        execute(new PeacefulResistanceEvent(2));

        assertFollowup(all(single(new SendToSickbayEvent(2)), rollDie(2, PeacefulResistanceResultEventProcessor.ROLL_FOR, new PeacefulResistanceResultEvent()),
                single(new DiscardPlayedMutinyCardEvent(PEACEFUL_RESISTANCE))));
    }
}
