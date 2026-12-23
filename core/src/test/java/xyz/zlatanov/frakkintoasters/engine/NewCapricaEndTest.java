package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.ShipMoved;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.GalacticaReturnsEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.AssignTitleEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;

/**
 * The end of the New Caprica phase through a whole engine: Galactica's return at "Auto Jump" (rule 14.5), the moves
 * between New Caprica and the ships after it (rule 14.5.3), and the Admiral's order to leave, which ends the game
 * (rule 14.6).
 */
class NewCapricaEndTest extends NewCapricaEngineHarness {

    private static final SkillCard ORDER = new SkillCard(2, EXECUTIVE_ORDER);

    // The fleet marker reaches "Auto Jump" while Galactica is away: Galactica returns instead of the fleet jumping, and no
    // Destination Card is drawn.
    @Test
    void autoJumpBringsGalacticaBack() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, 42, all(
                single(new SetJumpPreparationEvent(JumpPreparation.MINUS_1)),
                single(new IncreaseJumpPreparationEvent()),
                single(new MovementStepEvent()),
                CYLONS_WIN));

        assertEquals(NewCapricaStep.GALACTICA_IN_ORBIT, game().boards().newCaprica().step());
        assertEquals(7, game().distanceTraveled());
        assertEquals(JumpPreparation.START, game().boards().galactica().jumpPreparation());
        assertTrue(facts().stream().noneMatch(fact -> fact instanceof DeckFact.CardsDrawn drawn && drawn.deck() == DeckId.DESTINATION));
        assertEquals(1, facts().stream().filter(NewCapricaFact.GalacticaReturned.class::isInstance).count());
    }

    // After the return a human moves between New Caprica and Galactica for a Skill Card, but never to Colonial One, which
    // stays destroyed (rule 14.5.3).
    @Test
    void aHumanGoesBackToGalacticaForACard() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, 42, all(single(new GiveSkillCardEvent(1, ORDER)),
                single(new GalacticaReturnsEvent()), single(new MovementStepEvent()), CYLONS_WIN));
        play(BattlePlacement::placeTheLastBasestar);

        choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class)));
        assertRefused(1, new MoveEvent(1, COMMAND, null));
        assertRefused(1, new MoveEvent(1, ADMINISTRATION, ORDER));
        assertRefused(1, new MoveEvent(1, CAPRICA, ORDER));
        play(engine -> engine.submit(1, new MoveEvent(1, COMMAND, ORDER)));

        assertEquals(COMMAND, game().locate(KARA_STARBUCK_THRACE).orElseThrow());
        assertEquals(List.of(), game().player(1).skillCards().cards());
    }

    // A Cylon player moves between New Caprica and the Cylon locations, for a Skill Card too (rule 14.5.3).
    @Test
    void aCylonGoesBackToTheCylonLocationsForACard() {
        startAwayFromAJump(CAVIL, 42, all(single(new GiveSkillCardEvent(1, ORDER)),
                single(new GalacticaReturnsEvent()), single(new MovementStepEvent()), CYLONS_WIN));
        play(BattlePlacement::placeTheLastBasestar);

        choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class)));
        assertRefused(1, new MoveEvent(1, CAPRICA, null));
        assertRefused(1, new MoveEvent(1, COMMAND, ORDER));
        play(engine -> engine.submit(1, new MoveEvent(1, CAPRICA, ORDER)));

        assertEquals(CAPRICA, game().locate(CAVIL).orElseThrow());
    }

    // The Admiral, on Galactica, orders it to leave: every ship of the stacks is lost, the three humans at "Resistance HQ"
    // are executed without new characters, and the End Game decides who won (rules 14.6, 16).
    @Test
    void theAdmiralsOrderEndsTheGame() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, 42, all(
                single(new GalacticaReturnsEvent()),
                single(new AssignTitleEvent(Title.ADMIRAL, KARA_STARBUCK_THRACE)),
                single(new MoveCharacterEvent(KARA_STARBUCK_THRACE, COMMAND)),
                single(new ActionStepEvent())));
        play(BattlePlacement::placeTheLastBasestar);
        val locked = game().boards().newCaprica().lockedShips();
        val prepared = game().boards().newCaprica().preparedShips();
        assertFalse(locked.isEmpty());

        choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class)));
        play(engine -> engine.submit(1, new OrderGalacticaToLeaveEvent(1)));

        val galactica = game().boards().galactica();
        val depleted = galactica.fuel() <= 0 || galactica.food() <= 0 || galactica.morale() <= 0 || galactica.population() <= 0;
        val winner = depleted ? Team.CYLONS : Team.HUMANS;
        assertEquals(new Finished(winner), engine.status(1));
        assertEquals(NewCapricaStep.LEFT, game().boards().newCaprica().step());
        assertEquals(KARA_STARBUCK_THRACE, game().player(1).character());
        for (val left : List.of(2, 3, 4)) {
            assertNull(game().player(left).character(), "player " + left);
        }
        val facts = facts();
        val leftAt = facts.indexOf(new NewCapricaFact.GalacticaLeft());
        val lost = facts.stream()
                .filter(fact -> fact instanceof ShipMoved moved && moved.to() == ShipZone.REMOVED)
                .toList();
        assertEquals(locked.size(), lost.size());
        assertTrue(leftAt < facts.indexOf(lost.getFirst()));
        assertTrue(facts.indexOf(lost.getLast()) < facts.indexOf(facts.stream()
                .filter(GameFact.GameEnded.class::isInstance).findFirst().orElseThrow()));
        assertEquals(winner == Team.HUMANS ? List.of(1, 2, 3, 4) : List.of(), game().winners());

        // the results tell who ordered it, the ships it left behind and what they cost
        val leaving = GameReport.of(engine.journal().entries()).orElseThrow().story().stream()
                .filter(moment -> moment.kind() == MomentKind.LEFT_NEW_CAPRICA)
                .toList();
        assertEquals(1, leaving.size());
        assertEquals(KARA_STARBUCK_THRACE, leaving.getFirst().character());
        assertEquals(Map.of(ShipType.CIVILIAN, locked.size() + prepared.size()), leaving.getFirst().destroyed());
        val cost = new EnumMap<Resource, Integer>(Resource.class);
        Stream.concat(locked.stream(), prepared.stream()).map(CivilianShip.class::cast).forEach(ship -> {
            cost.merge(Resource.FUEL, ship.fuelCost(), Integer::sum);
            cost.merge(Resource.MORALE, ship.moraleCost(), Integer::sum);
            cost.merge(Resource.POPULATION, ship.populationCost(), Integer::sum);
        });
        cost.values().removeIf(amount -> amount == 0);
        assertEquals(cost, leaving.getFirst().losses());
    }
}
