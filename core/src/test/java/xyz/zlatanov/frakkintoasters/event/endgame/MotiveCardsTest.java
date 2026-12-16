package xyz.zlatanov.frakkintoasters.event.endgame;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.DEEP_SPACE;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.ICY_MOON;
import static xyz.zlatanov.frakkintoasters.state.card.MotiveCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.track.JumpPreparation.*;

// The requirements printed on the 14 Motive Cards (rule A2.3.4), each just missed and just met.
class MotiveCardsTest extends TestHarness {

    // the others say "if the game is over"
    private static final Set<MotiveCard> DURING_THE_GAME = EnumSet.of(A_JUSTIFIED_RESPONSE, NO_UNNECESSARY_FORCE,
            END_THE_CHASE, MAKE_AN_ALLY);

    @BeforeEach
    void players() {
        player(1).character(CAVIL);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
    }

    // "Reveal this card if the game is over and morale is at 3 or more."
    @Test
    void aFalseSenseOfSecurity() {
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 2);
        assertNotMet(A_FALSE_SENSE_OF_SECURITY);

        galacticaBoard.increaseMorale(1);
        assertMet(A_FALSE_SENSE_OF_SECURITY);
    }

    // "Reveal this card if the fleet marker is on a blue space of the Jump Preparation track and there are no raiders,
    // heavy raiders or basestars on the main game board." (rule A2.3.4.1)
    @Test
    void aJustifiedResponse() {
        while (galacticaBoard.jumpPreparation() != POSITION_2) {
            galacticaBoard.advanceJumpPreparation();
        }
        assertNotMet(A_JUSTIFIED_RESPONSE);
        galacticaBoard.advanceJumpPreparation();
        assertEquals(MINUS_3, galacticaBoard.jumpPreparation());
        assertMet(A_JUSTIFIED_RESPONSE);

        val raider = raiderAt(GALACTICA_SPACE_1);
        assertNotMet(A_JUSTIFIED_RESPONSE);
        galacticaBoard.remove(raider);
        val heavyRaider = heavyRaiderAt(GALACTICA_SPACE_1);
        assertNotMet(A_JUSTIFIED_RESPONSE);
        galacticaBoard.remove(heavyRaider);
        val basestar = basestarAt(GALACTICA_SPACE_1);
        assertNotMet(A_JUSTIFIED_RESPONSE);
        galacticaBoard.remove(basestar);

        galacticaBoard.advanceJumpPreparation();
        assertEquals(MINUS_1, galacticaBoard.jumpPreparation());
        assertMet(A_JUSTIFIED_RESPONSE);
    }

    // "Reveal this card if the game is over and you have at least 3 Treachery Cards in your hand of Skill Cards."
    @Test
    void fightWithHonor() {
        player(1).skillCards().addOnTop(new SkillCard(0, DRADIS_CONTACT), new SkillCard(0, DRADIS_CONTACT),
                new SkillCard(1, EVASIVE_MANOEUVRES));
        assertNotMet(FIGHT_WITH_HONOR);

        player(1).skillCards().addOnTop(new SkillCard(3, PERSONAL_VICES));
        assertMet(FIGHT_WITH_HONOR);
    }

    // "Reveal this card if the game is over and food is at 2 or more."
    @Test
    void harvestTheirResources() {
        galacticaBoard.decreaseFood(galacticaBoard.food() - 1);
        assertNotMet(HARVEST_THEIR_RESOURCES);

        galacticaBoard.increaseFood(1);
        assertMet(HARVEST_THEIR_RESOURCES);
    }

    // "Reveal this card if 5 or more distance has been traveled and no centurions are on the Boarding Party track."
    @Test
    void noUnnecessaryForce() {
        travel(4);
        assertNotMet(NO_UNNECESSARY_FORCE);
        travel(1);
        assertMet(NO_UNNECESSARY_FORCE);

        galacticaBoard.boardGalactica(centurion());
        assertNotMet(NO_UNNECESSARY_FORCE);
    }

    // "Reveal this card if the game is over and 7 or more distance has been traveled."
    @Test
    void savorTheirDemise() {
        travel(6);
        assertNotMet(SAVOR_THEIR_DEMISE);

        travel(1);
        assertMet(SAVOR_THEIR_DEMISE);
    }

    // "Reveal this card if the game is over and population is at 4 or more."
    @Test
    void subjectsForStudy() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 3);
        assertNotMet(SUBJECTS_TO_STUDY);

        galacticaBoard.increasePopulation(1);
        assertMet(SUBJECTS_TO_STUDY);
    }

    // "Reveal this card if "FTL Control" or "Admiral's Quarters" is damaged."
    @Test
    void endTheChase() {
        galacticaBoard.damage(COMMAND);
        assertNotMet(END_THE_CHASE);

        galacticaBoard.damage(FTL_CONTROL);
        assertMet(END_THE_CHASE);

        galacticaBoard.repair(FTL_CONTROL).damage(ADMIRALS_QUARTERS);
        assertMet(END_THE_CHASE);
    }

    // "Reveal this card if the game is over and you have at least 1 politics card, 1 tactics card, and 1 engineering card
    // in your hand of Skill Cards."
    @Test
    void improveEfficiency() {
        player(1).skillCards().addOnTop(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, LAUNCH_SCOUT),
                new SkillCard(1, EXECUTIVE_ORDER));
        assertNotMet(IMPROVE_EFFICIENCY);

        player(1).skillCards().addOnTop(new SkillCard(1, REPAIR));
        assertMet(IMPROVE_EFFICIENCY);
    }

    // "Reveal this card if the game is over and food is 4 or less."
    @Test
    void keepThemDocile() {
        galacticaBoard.decreaseFood(galacticaBoard.food() - 5);
        assertNotMet(KEEP_THEM_DOCILE);

        galacticaBoard.decreaseFood(1);
        assertMet(KEEP_THEM_DOCILE);
    }

    // "Reveal this card if the game is over and population is 6 or less."
    @Test
    void learnToCherish() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 7);
        assertNotMet(LEARN_TO_CHERISH);

        galacticaBoard.decreasePopulation(1);
        assertMet(LEARN_TO_CHERISH);
    }

    // "Reveal this card if another player is in the "Brig" and you have a Mutiny Card."
    @Test
    void makeAnAlly() {
        player(1).mutinyCards().addOnTop(MutinyCard.CLIPPED_WINGS);
        moveTo(BRIG, CAVIL);
        assertNotMet(MAKE_AN_ALLY);

        moveTo(BRIG, LAURA_ROSLIN);
        assertMet(MAKE_AN_ALLY);

        player(1).mutinyCards().draw(1);
        assertNotMet(MAKE_AN_ALLY);
    }

    // "Reveal this card if the game is over and morale is 5 or less."
    @Test
    void pressureTheirLeaders() {
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 6);
        assertNotMet(PRESSURE_THEIR_LEADERS);

        galacticaBoard.decreaseMorale(1);
        assertMet(PRESSURE_THEIR_LEADERS);
    }

    // "Reveal this card if the game is over and at least 4 vipers are damaged or destroyed." The four Mark VIIs that start
    // damaged meet it until one is repaired, and a destroyed assault raptor counts as a viper (rule 11.3.2.2).
    @Test
    void removeTheThreat() {
        assertMet(REMOVE_THE_THREAT);
        galacticaBoard.removeFromDamagedShips(ViperMarkVII.class).orElseThrow();
        assertNotMet(REMOVE_THE_THREAT);

        ops.ship(assaultRaptorAt(GALACTICA_SPACE_2).id()).destroy();
        assertMet(REMOVE_THE_THREAT);

        galacticaBoard.removeFromDamagedShips(ViperMarkVII.class).orElseThrow();
        assertNotMet(REMOVE_THE_THREAT);
        ops.ship(viperAt(GALACTICA_SPACE_1).id()).damage();
        assertMet(REMOVE_THE_THREAT);
    }

    private void assertMet(MotiveCard card) {
        assertTrue(MotiveCards.canRevealAtTheEnd(game, player(1), card));
        assertEquals(DURING_THE_GAME.contains(card), MotiveCards.canReveal(game, player(1), card));
    }

    private void assertNotMet(MotiveCard card) {
        assertFalse(MotiveCards.canRevealAtTheEnd(game, player(1), card));
    }

    private void travel(int distance) {
        for (var left = distance; left > 0; left -= left == 1 ? 1 : 2) {
            game.reachDestination(left == 1 ? ICY_MOON : DEEP_SPACE);
        }
    }
}
