package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.WeaponsControlEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;

class TurnPolicyTest extends PolicyHarness {

    private static final int GAETA = 1;

    private final TurnPolicy policy = new TurnPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // One space before the jump the roll risks 1 population, against the crises the track would still take.
    @Test
    void aHumanJumpsEarlyFromFtlControl() {
        moveTo(FTL_CONTROL, FELIX_GAETA);
        for (int space = 0; space < 4; space++) {
            galacticaBoard.advanceJumpPreparation();
        }

        assertEquals(new BotMove.Submit(new FTLControlEvent(GAETA)), move(decide(GAETA, ActionEvent.class)));
    }

    // At Kobol's 8 distance the next jump wins, unless the roll's 3 population take the last of it first (rule 16.1).
    @Test
    void theFinalJumpWaitsWhileItsRollMayTakeTheLastPopulation() {
        moveTo(FTL_CONTROL, FELIX_GAETA);
        game.reachDestination(DestinationCard.ASTEROID_FIELD);
        game.reachDestination(DestinationCard.CYLON_AMBUSH);
        game.reachDestination(DestinationCard.BARREN_PLANET);
        for (int space = 0; space < 3; space++) {
            galacticaBoard.advanceJumpPreparation();
        }
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 4);
        assertEquals(new BotMove.Submit(new FTLControlEvent(GAETA)), move(decide(GAETA, ActionEvent.class)));

        galacticaBoard.decreasePopulation(1);
        assertNotEquals(new BotMove.Submit(new FTLControlEvent(GAETA)), move(decide(GAETA, ActionEvent.class)));
    }

    // A raider next to a civilian ship destroys it when it activates; the other one only attacks Galactica.
    @Test
    void weaponsControlShootsTheRaiderThatThreatensACivilianShip() {
        moveTo(WEAPONS_CONTROL, FELIX_GAETA);
        val threat = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_4);

        assertEquals(new BotMove.Submit(new WeaponsControlEvent(GAETA, threat.id(), false)),
                move(decide(GAETA, ActionEvent.class)));
    }

    @Test
    void theMoveGoesWhereTheBestActionIs() {
        raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);

        assertEquals(new BotMove.Submit(new MoveEvent(GAETA, WEAPONS_CONTROL, null)), move(decide(GAETA, MoveEvent.class)));
    }
}
