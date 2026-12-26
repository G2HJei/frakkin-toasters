package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.PreventivePolicyEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;

/**
 * When the Admiral launches a nuke, and when "Preventive Policy" is worth its card.
 */
class NukePolicyTest extends PolicyHarness {

    private static final int GAETA = 1;
    private static final int ADAMA = 3; // the Admiral

    private double nuke() {
        val situation = decide(ADAMA, ActionEvent.class);
        return new ActionValues(situation, new Outcomes(situation)).of(new LaunchNukeEvent(ADAMA, GALACTICA_SPACE_1));
    }

    private double policy(Resource resource) {
        val situation = decide(GAETA, MoveEvent.class);
        return new ActionValues(situation, new Outcomes(situation)).of(new PreventivePolicyEvent(GAETA,
                new SkillCard(1, SkillCardType.PREVENTIVE_POLICY), resource));
    }

    private void jumped(DestinationCard... destinations) {
        for (val destination : destinations) {
            game.reachDestination(destination);
        }
    }

    @BeforeEach
    void aBasestarWithRaiders() {
        basestarAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
    }

    @Test
    void theNukeIsHeldEarlyAndFreerAsTheGameGoesOn() {
        val early = nuke();
        jumped(DestinationCard.ASTEROID_FIELD);
        val later = nuke();
        jumped(DestinationCard.CYLON_AMBUSH, DestinationCard.BARREN_PLANET);
        val late = nuke();

        assertTrue(early < 0, "early " + early);
        assertTrue(early < later && later < late, early + ", " + later + ", " + late);
        assertTrue(late > 0, "late " + late);
    }

    @Test
    void theNukeIsFreerTheMoreCylonShipsThereAre() {
        val few = nuke();
        for (int raider = 0; raider < 6; raider++) {
            raiderAt(GALACTICA_SPACE_4);
        }

        assertTrue(few < nuke(), few + " against " + nuke());
    }

    @Test
    void theCardsForItsRollFreeTheNuke() {
        val alone = nuke();
        hand(ADAMA, new SkillCard(1, SkillCardType.CALCULATIONS));
        val calculated = nuke();
        hand(ADAMA, new SkillCard(3, SkillCardType.STRATEGIC_PLANNING));

        assertTrue(alone < calculated && calculated < nuke(), alone + ", " + calculated + ", " + nuke());
    }

    // An 8 destroys the humans' ships there as well.
    @Test
    void theHumansShipsInTheAreaHoldTheNuke() {
        val clear = nuke();
        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);

        assertTrue(nuke() < clear, nuke() + " against " + clear);
    }

    @Test
    void preventivePolicyKeepsThePopulationWithRaidersAtAnUnguardedCivilianShip() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 8);
        assertTrue(Double.isNaN(policy(Resource.POPULATION)));

        civilianShipAt(GALACTICA_SPACE_2);
        assertTrue(policy(Resource.POPULATION) > 0);

        viperAt(GALACTICA_SPACE_2);
        assertTrue(Double.isNaN(policy(Resource.POPULATION)));
    }

    @Test
    void preventivePolicyKeepsThePopulationForTheJumpFromTheLastSpace() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 8);
        moveTo(FTL_CONTROL, FELIX_GAETA);
        for (int space = 0; space < 3; space++) {
            galacticaBoard.advanceJumpPreparation();
        }
        assertTrue(Double.isNaN(policy(Resource.POPULATION)));

        galacticaBoard.advanceJumpPreparation();
        assertTrue(policy(Resource.POPULATION) > 0);
        moveTo(COMMAND, FELIX_GAETA);
        assertTrue(Double.isNaN(policy(Resource.POPULATION)));

        // the turn's second one for the same resource adds nothing
        moveTo(FTL_CONTROL, FELIX_GAETA);
        game.turn().addLossReduction(Resource.POPULATION);
        assertTrue(Double.isNaN(policy(Resource.POPULATION)));
    }
}
