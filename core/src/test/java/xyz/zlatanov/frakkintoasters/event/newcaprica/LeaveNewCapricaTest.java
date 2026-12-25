package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.ShipMoved;
import xyz.zlatanov.frakkintoasters.event.action.Actions;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.MotiveCards;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.Team.HUMANS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.MotiveCard.PRESSURE_THEIR_LEADERS;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * The Admiral orders Galactica to leave New Caprica (rules 14.3.3, 14.6): the ships of both stacks are lost, the humans
 * on New Caprica are executed, and the End Game decides who won.
 * <p>
 * Galactica is in orbit. Kara "Starbuck" Thrace is player 1 and the current player, at "Command". William Adama, the
 * Admiral, is player 2 at "Resistance HQ", Laura Roslin player 3 at the "Shipyard", and Cavil, a Cylon Leader who isn't
 * Infiltrating, player 4 at "Occupation Authority". The humans hold a "You Are Not a Cylon" card each.
 */
class LeaveNewCapricaTest extends NewCapricaHarness {

    private static final CivilianShip FUEL       = new CivilianShip(2001, 1, 0, 0);
    private static final CivilianShip MORALE     = new CivilianShip(2002, 0, 1, 0);
    private static final CivilianShip POPULATION = new CivilianShip(2003, 0, 0, 2);

    @BeforeEach
    void setUp() {
        newGame(4);
        orbit();
        seats();
    }

    private void seats() {
        seat(1, KARA_STARBUCK_THRACE, COMMAND);
        seat(2, WILLIAM_ADAMA, RESISTANCE_HQ);
        seat(3, LAURA_ROSLIN, SHIPYARD);
        seat(4, CAVIL, OCCUPATION_AUTHORITY);
        for (int human = 1; human <= 3; human++) {
            player(human).loyaltyCards().addOnTop(NOT_CYLON);
        }
        admiral(WILLIAM_ADAMA);
        board().lock(List.of());
    }

    // "At any point after Galactica's return, the Admiral may, as an action, order Galactica to leave" (rule 14.6)
    @Test
    void theAdmiralOrdersGalacticaToLeave() {
        assertTrue(Actions.canTakeOtherAction(game, player(2)));
        assertEquals(single(new LeaveNewCapricaEvent()), run(new OrderGalacticaToLeaveEvent(2)));
        assertRefused(new OrderGalacticaToLeaveEvent(1));
    }

    // From anywhere, "Detention" too, where he is left behind with the others (choices.md).
    @Test
    void fromDetentionToo() {
        moveTo(DETENTION, WILLIAM_ADAMA);

        prepare(new OrderGalacticaToLeaveEvent(2));
    }

    @Test
    void notBeforeGalacticaReturns() {
        newGame(4);
        seats();
        assertRefused(new OrderGalacticaToLeaveEvent(2)); // before the phase

        occupy();
        assertRefused(new OrderGalacticaToLeaveEvent(2));
        assertRefused(new LeaveNewCapricaEvent());
    }

    // The ships of both stacks are destroyed, each losing its resources (rules 14.3.3, 11.7.1.3): the Locked ones from
    // the top, then the Prepared ones (choices.md).
    @Test
    void theStacksAreLostTopFirst() {
        board().lock(List.of(FUEL, MORALE, POPULATION));
        play(new PrepareCivilianShipEvent(1));
        moveTo(COMMAND, WILLIAM_ADAMA);
        moveTo(COMMAND, LAURA_ROSLIN);
        val fuel = galacticaBoard.fuel();
        val morale = galacticaBoard.morale();
        val population = galacticaBoard.population();

        play(new LeaveNewCapricaEvent());

        val lost = journal.facts().stream()
                .filter(ShipMoved.class::isInstance)
                .map(ShipMoved.class::cast)
                .filter(moved -> moved.to() == ShipZone.REMOVED)
                .map(ShipMoved::shipId)
                .toList();
        assertEquals(List.of(MORALE.id(), POPULATION.id(), FUEL.id()), lost);
        assertEquals(List.of(), board().lockedShips());
        assertEquals(List.of(), board().preparedShips());
        assertEquals(fuel - 1, galacticaBoard.fuel());
        assertEquals(morale - 1, galacticaBoard.morale());
        assertEquals(population - 2, galacticaBoard.population());
        assertEquals(NewCapricaStep.LEFT, board().step());
    }

    // Every human player on a New Caprica location is executed (rule 14.6), clockwise from the current player, and
    // chooses no new character; a revealed Cylon stays where he is. The End Game comes after them (choices.md).
    @Test
    void theHumansOnNewCapricaAreExecuted() {
        game.turn().currentPlayerNumber(3);

        assertEquals(all(
                new ExecuteEvent(3, false, false, false, true),
                new ExecuteEvent(2, false, false, false, true),
                new EndGameEvent()
        ), run(new LeaveNewCapricaEvent()));
    }

    // Each execution costs a morale and takes the character out of the game (rule 7.1), and the humans win all the same,
    // the players left behind among them: they chose no new character only because the game ended (choices.md).
    @Test
    void theHumansWinWithThePlayersLeftBehind() {
        val morale = galacticaBoard.morale();

        play(new LeaveNewCapricaEvent());

        assertEquals(KARA_STARBUCK_THRACE, player(1).character());
        assertNull(player(2).character());
        assertNull(player(3).character());
        assertAt(OCCUPATION_AUTHORITY, CAVIL);
        assertEquals(morale - 2, galacticaBoard.morale());
        assertEquals(Optional.of(HUMANS), game.outcome());
        assertEquals(List.of(1, 2, 3), game.winners());
    }

    // What stays behind may take a resource to 0: then the Cylons win (rule 14.1).
    @Test
    void whatIsLeftBehindMayCostTheGame() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 2);
        board().lock(List.of(POPULATION));

        play(new LeaveNewCapricaEvent());

        assertEquals(0, galacticaBoard.population());
        assertEquals(Optional.of(CYLONS), game.outcome());
    }

    // An unrevealed Cylon left behind reveals as any executed one, and an Infiltrating Cylon Leader's Infiltration ends,
    // at the "Resurrection Ship" now that Galactica is back (rule 7.1). Neither chooses a new character.
    @Test
    void theCylonsLeftBehind() {
        player(3).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);
        ops.player(4).infiltrateGalactica(SHIPYARD);

        assertEquals(one(new RevealCylonOnExecutionEvent(3, CYLON_REDUCE_MORALE)),
                run(new ExecuteEvent(3, false, false, false, true)));
        play(new ExecuteEvent(4, false, false, false, true));
        assertAt(RESURRECTION_SHIP, CAVIL);
        assertEquals(CAVIL, player(4).character());
    }

    // The morale of the ships left behind executes Dee first ("Emotionally Fragile"), which reveals her as a Cylon: her
    // execution with the others, already queued, does nothing.
    @Test
    void aCylonRevealedBeforeHerExecution() {
        ops.player(3).removeCharacter();
        seat(3, ANASTASIA_DEE_DUALLA, SHIPYARD);
        player(3).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);
        run(new ExecuteEvent(3, true));
        run(new RevealCylonOnExecutionEvent(3, CYLON_REDUCE_MORALE));
        assertTrue(player(3).isRevealedCylon());
        val morale = galacticaBoard.morale();

        assertEquals(NONE, run(new ExecuteEvent(3, false, false, false, true)));
        assertEquals(morale, galacticaBoard.morale());
        assertEquals(ANASTASIA_DEE_DUALLA, player(3).character());
    }

    // With every human left behind, the President's reveal at the last execution hands the title to nobody: it stays
    // vacant until the End Game, which the Cylons win with no human left.
    @Test
    void aCylonPresidentLeftBehindLast() {
        moveTo(RESISTANCE_HQ, KARA_STARBUCK_THRACE);
        president(LAURA_ROSLIN);
        player(3).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);

        play(new ExecuteEvent(1, false, false, false, true));
        play(new ExecuteEvent(2, false, false, false, true));
        run(new ExecuteEvent(3, false, false, false, true));
        play(new RevealCylonOnExecutionEvent(3, CYLON_REDUCE_MORALE));

        assertNull(game.president());
        assertTrue(player(3).isRevealedCylon());
    }

    // The Personal Goal of a human left behind goes with his Loyalty Cards as he is executed (rule 7.1), so only the
    // others' count (rule 16.2).
    @Test
    void onlyThePersonalGoalsOfThoseWhoLeftCount() {
        player(1).loyaltyCards().addOnTop(NOT_CYLON_SACRIFICE);
        player(3).loyaltyCards().addOnTop(NOT_CYLON_STAND_AND_FIGHT);
        val fuel = galacticaBoard.fuel();
        val population = galacticaBoard.population();

        play(new LeaveNewCapricaEvent());

        assertEquals(fuel - 1, galacticaBoard.fuel());
        assertEquals(population, galacticaBoard.population());
    }

    // The Motive Cards that wait for the end are revealed after the ships and the executions (rule 16.3.1.1): the morale
    // the executions cost lets "Pressure Their Leaders" be revealed.
    @Test
    void theMotiveCardsComeAfterTheExecutions() {
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 7);
        player(4).motiveCards().addOnTop(PRESSURE_THEIR_LEADERS);
        assertFalse(MotiveCards.canRevealAtTheEnd(game, player(4), PRESSURE_THEIR_LEADERS));

        play(new LeaveNewCapricaEvent());

        assertEquals(5, galacticaBoard.morale());
        assertEquals(List.of(PRESSURE_THEIR_LEADERS), game.player(4).motiveCards().revealedCards());
    }
}
