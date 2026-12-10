package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;

class AccusePolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int APOLLO = 4;

    private final AccusePolicy policy = new AccusePolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // William Adama may not use the "Admiral's Quarters" ("Emotionally Attached"): Gaeta does.
    @Test
    void aHumanAtTheAdmiralsQuartersAccusesTheCylonHeSaw() {
        moveTo(Location.ADMIRALS_QUARTERS, FELIX_GAETA);
        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);

        assertEquals(new BotMove.Submit(new AdmiralsQuartersEvent(GAETA, APOLLO)), move(decide(GAETA, ActionEvent.class)));
    }

    @Test
    void aHumanMovesToTheAdmiralsQuartersToAccuse() {
        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);

        assertEquals(new BotMove.Submit(new MoveEvent(GAETA, Location.ADMIRALS_QUARTERS, null)),
                move(decide(GAETA, MoveEvent.class)));
    }

    @Test
    void aHumanWithoutASuspectAccusesNobody() {
        moveTo(Location.ADMIRALS_QUARTERS, FELIX_GAETA);

        assertTrue(policy.propose(decide(GAETA, ActionEvent.class)).isEmpty());
        assertTrue(policy.propose(decide(GAETA, MoveEvent.class)).isEmpty());
    }
}
