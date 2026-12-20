package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.BreedersCanyonCylonEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardCylonEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DetainHumanEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PlaceLockedShipEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PutCrisisCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActivateCylonShipsStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.DEMANDED_SURRENDER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.MAXIMUM_FIREPOWER;

/**
 * The New Caprica actions through a whole engine: the attack with its reroll, the detention of a human, and the Cylon
 * Actions that draw a Crisis Card and look at a ship.
 */
class NewCapricaActionsTest extends NewCapricaEngineHarness {

    private static final SkillCard FIREPOWER = new SkillCard(3, MAXIMUM_FIREPOWER);

    // The attack fails, and "Maximum Firepower" rolls again. No toggle passes for that card (agents/engine.md).
    @ParameterizedTest
    @CsvSource({"17, 2, 7, 0", "10, 3, 2, 1"})
    void anAttackIsRerolled(long seed, int first, int second, int left) {
        actAt(KARA_STARBUCK_THRACE, SHIPYARD, seed, all(single(new SetOccupationForcesEvent(SHIPYARD, 1)),
                single(new GiveSkillCardEvent(1, FIREPOWER))), CYLONS_WIN);
        play(engine -> engine.submit(1, new AttackOccupationForcesEvent(1)));
        assertEquals(first, game().turn().dieRoll().result());
        assertEquals(List.of(), ((Decide) project(Viewer.player(1)).input()).passToggles());

        play(engine -> engine.submit(1, new PlayInterruptCardEvent(1, List.of(FIREPOWER), null)));

        assertEquals(second, game().turn().dieRoll().result());
        assertEquals(left, game().boards().newCaprica().occupationForces(SHIPYARD));
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    @ParameterizedTest
    @CsvSource({"2, 2, DETENTION", "9, 4, MEDICAL_CENTER", "5, 8, SHIPYARD"})
    void aCylonDetainsAHuman(long seed, int roll, Location place) {
        actAt(CAVIL, SHIPYARD, seed, all(single(new SetOccupationForcesEvent(SHIPYARD, 1)),
                single(new MoveCharacterEvent(CHIEF_GALEN_TYROL, SHIPYARD))), CYLONS_WIN);
        play(engine -> engine.submit(1, new DetainHumanEvent(1, 4)));

        assertEquals(roll, game().turn().dieRoll().result());
        assertEquals(place, game().locate(CHIEF_GALEN_TYROL).orElseThrow());
        assertEquals(1, game().boards().newCaprica().occupationForces(SHIPYARD));
    }

    // "Draw and resolve a Crisis Card, skip the Prepare for Jump step": the Crisis Card of his own turn activates its
    // icons, the occupation forces one too, and the jump track stays.
    @Test
    void aCylonsCrisisCardAtBreedersCanyon() {
        actAt(CAVIL, BREEDERS_CANYON, 42, single(new PutCrisisCardOnTopEvent(DEMANDED_SURRENDER)),
                all(single(new ActivateCylonShipsStepEvent()), single(new PrepareForJumpStepEvent()), CYLONS_WIN));

        play(engine -> engine.submit(1, new BreedersCanyonCylonEvent(1)));
        choose(3, single(new ChooseCrisisSectionEvent(3, DEMANDED_SURRENDER, Section.BOTTOM)));

        assertEquals(List.of(DEMANDED_SURRENDER), game().turn().crisisCards());
        assertEquals(1, game().boards().newCaprica().occupationForces(OCCUPATION_AUTHORITY));
        assertEquals(1, count(GameFact.PrepareForJumpSkipped.class));
        assertEquals(1, count(GameFact.CardActivationAdded.class));
        assertEquals(JumpPreparation.START, game().boards().galactica().jumpPreparation());
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    // Nobody else learns which ship he saw, nor where he put it: not while he chooses, nor in the log after it.
    @Test
    void onlyTheCylonSeesTheShipOfTheShipyard() {
        actAt(CAVIL, SHIPYARD, 42, Followup.NONE, all(single(new ActionStepEvent()), CYLONS_WIN));
        val top = game().boards().newCaprica().lockedShips().getFirst();

        play(engine -> engine.submit(1, new ShipyardCylonEvent(1)));

        assertTrue(log(1).contains(top.toString()));
        assertFalse(log(2).contains(top.toString()));
        assertFalse(project(Viewer.player(2)).input().toString().contains("CivilianShip"));
        choose(1, single(new PlaceLockedShipEvent(1, null, top)));

        assertEquals(top, game().boards().newCaprica().lockedShips().getLast());
        assertTrue(log(1).contains(new NewCapricaFact.LockedShipPutBack(1, false).toString()));
        for (val other : List.of(2, 3, 4)) {
            assertFalse(log(other).contains(top.toString()), log(other));
            assertFalse(log(other).contains(new NewCapricaFact.LockedShipPutBack(1, false).toString()));
        }
    }

    // The character stands there in his Action step, with the game as the preparation leaves it.
    private void actAt(Character character, Location location, long seed, Followup preparation, Followup then) {
        startAwayFromAJump(character, seed, all(single(new MoveCharacterEvent(character, location)), preparation,
                single(new ActionStepEvent()), then));
        choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class)));
    }

    private GameProjection project(Viewer viewer) {
        return GameProjection.of(engine.view(), engine.pendingInput(), viewer);
    }

    private String log(int player) {
        return LiveUpdateProjection.of(engine.journal().entries(), Viewer.player(player)).toString();
    }

    private long count(Class<? extends Fact> type) {
        return facts().stream().filter(type::isInstance).count();
    }
}
