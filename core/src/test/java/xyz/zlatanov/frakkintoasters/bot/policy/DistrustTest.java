package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisTargetEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.AdministrationEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PressRoomEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ExploitAWeaknessEvent;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;

/**
 * What a human does about a player he takes for a Cylon ({@code BotTuning.distrust}), if not surely enough to accuse him.
 */
class DistrustTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2; // the President
    private static final int ADAMA  = 3; // the Admiral
    private static final int APOLLO = 4;

    private void distrustFrom(double distrust) {
        tuning = new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, Suspicion.CERTAIN, distrust, 0,
                PositionValue.Weights.DEFAULT, Suspicion.Weights.DEFAULT);
    }

    private static BotMove best(Policy policy, Situation situation) {
        return policy.propose(situation).stream().max((a, b) -> Double.compare(a.score(), b.score())).orElseThrow().move();
    }

    private static double worth(Situation situation, Event event) {
        return new ActionValues(situation, new Outcomes(situation)).of(event);
    }

    @Test
    void administrationTakesTheTitleOfAMutinousPresidentHeTakesForACylon() {
        moveTo(ADMINISTRATION, FELIX_GAETA);
        player(ROSLIN).mutinyCards().addOnTop(MutinyCard.PANIC);
        assertTrue(worth(decide(GAETA, ActionEvent.class), new AdministrationEvent(GAETA)) < 0);

        hiddenCylon(ROSLIN);
        looksAt(GAETA, ROSLIN);

        assertTrue(worth(decide(GAETA, ActionEvent.class), new AdministrationEvent(GAETA)) > 1);
    }

    // His own Mutiny Card would send him to the "Brig".
    @Test
    void administrationWaitsWhileItsPlayerHoldsAMutinyCard() {
        moveTo(ADMINISTRATION, FELIX_GAETA);
        player(GAETA).mutinyCards().addOnTop(MutinyCard.FEED_THE_PEOPLE);
        player(ROSLIN).mutinyCards().addOnTop(MutinyCard.PANIC);
        hiddenCylon(ROSLIN);
        looksAt(GAETA, ROSLIN);

        assertEquals(ActionValues.INTO_BRIG, worth(decide(GAETA, ActionEvent.class), new AdministrationEvent(GAETA)));
    }

    @Test
    void thePressRoomGivesThePresidentHeTakesForACylonAMutinyCard() {
        moveTo(PRESS_ROOM, FELIX_GAETA);
        hiddenCylon(ROSLIN);
        looksAt(GAETA, ROSLIN);

        assertEquals(new BotMove.Submit(new PressRoomEvent(GAETA, ROSLIN)),
                best(new TurnPolicy(), decide(GAETA, ActionEvent.class)));
    }

    // Everyone is equally suspect, past the distrust and short of an accusation: only the Admiral loses a title there.
    @Test
    void theAdmiralIsAccusedFromTheDistrustOn() {
        moveTo(ADMIRALS_QUARTERS, FELIX_GAETA);
        assertTrue(new AccusePolicy().propose(decide(GAETA, ActionEvent.class)).isEmpty());

        distrustFrom(0.05);

        assertEquals(new BotMove.Submit(new AdmiralsQuartersEvent(GAETA, ADAMA)),
                best(new AccusePolicy(), decide(GAETA, ActionEvent.class)));
        moveTo(COMMAND, FELIX_GAETA);
        assertEquals(new BotMove.Submit(new MoveEvent(GAETA, ADMIRALS_QUARTERS, null)),
                best(new AccusePolicy(), decide(GAETA, MoveEvent.class)));
    }

    // The holder of a Mutiny Card goes to the "Brig" by the next.
    @Test
    void theMutinyCardsGoToThePlayerHeTakesForACylon() {
        player(ADAMA).mutinyCards().addOnTop(MutinyCard.PANIC);
        player(APOLLO).mutinyCards().addOnTop(MutinyCard.PANIC);
        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);

        assertEquals(new BotMove.Submit(new ExploitAWeaknessEvent(GAETA, APOLLO)),
                best(new AbilityPolicy(), decide(GAETA, ExploitAWeaknessEvent.class)));
        val meeting = choose(GAETA, new ChooseCrisisTargetEvent(GAETA, CrisisCard.SECRET_MEETINGS, ADAMA),
                new ChooseCrisisTargetEvent(GAETA, CrisisCard.SECRET_MEETINGS, APOLLO));
        assertEquals(new BotMove.Choose(1, null), best(new TargetPolicy(), meeting));

        val outcomes = new Outcomes(meeting);
        assertTrue(outcomes.mutinyCardOn(APOLLO) > 1, "" + outcomes.mutinyCardOn(APOLLO));
        assertFalse(outcomes.distrusts(ADAMA));
    }

    // Nobody is suspected more than another: the next card sends its holder to the "Brig", so it goes to the player who
    // holds none.
    @Test
    void aTrustedPlayerWithAMutinyCardIsSparedTheNext() {
        player(ROSLIN).mutinyCards().addOnTop(MutinyCard.PANIC);
        player(ADAMA).mutinyCards().addOnTop(MutinyCard.FEED_THE_PEOPLE);

        assertEquals(new BotMove.Submit(new ExploitAWeaknessEvent(GAETA, APOLLO)),
                best(new AbilityPolicy(), decide(GAETA, ExploitAWeaknessEvent.class)));
    }

    // With everyone one card from the "Brig", he doesn't send himself.
    @Test
    void heDoesntSendHimselfToTheBrig() {
        for (int player = GAETA; player <= APOLLO; player++) {
            player(player).mutinyCards().addOnTop(MutinyCard.PANIC);
        }

        assertNotEquals(new BotMove.Submit(new ExploitAWeaknessEvent(GAETA, GAETA)),
                best(new AbilityPolicy(), decide(GAETA, ExploitAWeaknessEvent.class)));
    }

    // A hidden Cylon and a revealed one distrust nobody: the rules are a human's.
    @Test
    void onlyAHumanDistrusts() {
        distrustFrom(0.05);
        assertTrue(new Outcomes(decide(GAETA, ActionEvent.class)).distrusts(ADAMA));
        hiddenCylon(GAETA);
        assertFalse(new Outcomes(decide(GAETA, ActionEvent.class)).distrusts(ADAMA));
    }
}
