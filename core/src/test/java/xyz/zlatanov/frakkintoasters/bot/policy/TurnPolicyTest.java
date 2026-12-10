package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.HangarDeckEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.WeaponsControlEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;

class TurnPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2;
    private static final int APOLLO = 4;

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

    // Nobody holds a card for the "Brig"'s check, but a fail costs nothing: he tries it rather than let the action go.
    // His "Coup" would take him out first, so it is spent.
    @Test
    void aHumanInTheBrigTriesItsCheckRatherThanLetTheActionGo() {
        moveTo(BRIG, FELIX_GAETA);
        game.player(GAETA).exhaustMiracleToken();

        assertEquals(new BotMove.Choose(0, new BrigEvent(GAETA)),
                move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActionEvent.class), new NoOpEvent(GAETA))));
    }

    // A granted movement or action: staying lets the action go.
    @Test
    void aGrantedMovementOrActionIsNotLetGo() {
        moveTo(RESEARCH_LAB, FELIX_GAETA);

        assertNotEquals(2, ((BotMove.Choose) move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActionEvent.class),
                new PlayerDecisionEvent<>(GAETA, MoveEvent.class), new NoOpEvent(GAETA)))).option());
    }

    // Three raiders beside a civilian ship with the population low: a viper holds off two, the third destroys it, so
    // shooting one saves less than sending the ship back to the deck.
    @Test
    void aViperEscortsTheCivilianShipTheRaidersWouldReach() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 4);
        val viper = viperAt(GALACTICA_SPACE_1);
        val ship = civilianShipAt(GALACTICA_SPACE_1);
        for (int raider = 0; raider < 3; raider++) {
            raiderAt(GALACTICA_SPACE_1);
        }

        assertEquals(new BotMove.Submit(new ActivateViperEvent(GAETA, ViperActivation.escort(viper.id(), ship.id()))),
                move(decide(GAETA, ActivateViperEvent.class)));
    }

    // At "Communications" Gaeta moves the civilian ships from the raiders: an "Executive Order" for him counts more with
    // more of them in danger.
    @Test
    void anExecutiveOrderCountsMoreForTheHumanAtCommunicationsWithMoreCivilianShipsInDanger() {
        moveTo(COMMUNICATIONS, FELIX_GAETA);
        val order = new ExecutiveOrderEvent(ROSLIN, new SkillCard(1, SkillCardType.EXECUTIVE_ORDER), GAETA);
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        val one = value(ROSLIN, order);
        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);

        assertTrue(value(ROSLIN, order) > one, one + " against " + value(ROSLIN, order));
    }

    // Apollo launches from the "Hangar Deck" to escort the civilian ship the raiders are next to.
    @Test
    void aPilotLaunchesForTheCivilianShipsInDanger() {
        civilianShipAt(GALACTICA_SPACE_2);
        raiderAt(GALACTICA_SPACE_1);

        assertEquals(new BotMove.Submit(new HangarDeckEvent(APOLLO)), move(decide(APOLLO, ActionEvent.class)));
    }

    private double value(int seat, Event event) {
        val situation = decide(seat, ActionEvent.class);
        return new ActionValues(situation, new Outcomes(situation)).of(event);
    }
}
