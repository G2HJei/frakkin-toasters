package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

class AccusePolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ADAMA  = 3;
    private static final int APOLLO = 4;

    private final AccusePolicy policy = new AccusePolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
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

    // "Emotionally Attached": the move there would be for nothing.
    @Test
    void williamAdamaDoesntGoToTheAdmiralsQuarters() {
        moveTo(Location.COMMAND, WILLIAM_ADAMA);
        hiddenCylon(APOLLO);
        looksAt(ADAMA, APOLLO);
        game.turn().currentPlayerNumber(ADAMA);

        assertTrue(policy.propose(decide(ADAMA, MoveEvent.class)).isEmpty());
    }

    @Test
    void nobodyGoesToADamagedAdmiralsQuarters() {
        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);
        galacticaBoard.damage(Location.ADMIRALS_QUARTERS);

        assertTrue(policy.propose(decide(GAETA, MoveEvent.class)).isEmpty());
    }

    @Test
    void aHumanWithoutASuspectAccusesNobody() {
        moveTo(Location.ADMIRALS_QUARTERS, FELIX_GAETA);

        assertTrue(policy.propose(decide(GAETA, ActionEvent.class)).isEmpty());
        assertTrue(policy.propose(decide(GAETA, MoveEvent.class)).isEmpty());
    }

    // However sure a seat wants to be, the Cylon it saw is sure enough, for the "Airlock" too.
    @Test
    void aKnownCylonIsAccusedAtAnyThreshold() {
        tuning = new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, Suspicion.CERTAIN);
        moveTo(Location.ADMIRALS_QUARTERS, FELIX_GAETA);
        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);

        val situation = decide(GAETA, ActionEvent.class);
        val proposal = policy.propose(situation).getFirst();

        assertEquals(new BotMove.Submit(new AdmiralsQuartersEvent(GAETA, APOLLO)), proposal.move());
        assertEquals(95, proposal.score());
        assertTrue(new Outcomes(situation).cylon(APOLLO) >= AccusePolicy.executes(situation));
    }
}
