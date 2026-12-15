package xyz.zlatanov.frakkintoasters.event.action.character;

import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.DANNA_BIERS;

class EndInfiltrationEventProcessorTest extends EventTestHarness<EndInfiltrationEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(DANNA_BIERS);
        moveTo(HUMAN_FLEET, DANNA_BIERS);
    }

    @Test
    void endsTheInfiltrationAtTheResurrectionShip() {
        ops.player(1).infiltrateGalactica(COMMAND);

        execute(new EndInfiltrationEvent(1));

        assertFalse(player(1).isInfiltrating());
        assertEquals(RESURRECTION_SHIP, locate(DANNA_BIERS));
    }

    @Test
    void nothingWhenItEndedAlready() {
        execute(new EndInfiltrationEvent(1));

        assertEquals(HUMAN_FLEET, locate(DANNA_BIERS));
    }

    // "Visions" from the "Brig" isn't the return action: she keeps all her Skill Cards (FAQ, rule 6.2.3.5).
    @Test
    void keepsHerSkillCardsFromTheBrig() {
        ops.player(1).infiltrateGalactica(COMMAND);
        moveTo(BRIG, DANNA_BIERS);
        player(1).gainSkillCards(new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(2, CONSOLIDATE_POWER),
                new SkillCard(3, REPAIR), new SkillCard(4, REPAIR));

        execute(new EndInfiltrationEvent(1));

        assertFalse(player(1).isInfiltrating());
        assertEquals(RESURRECTION_SHIP, locate(DANNA_BIERS));
        assertEquals(4, player(1).skillCards().size());
        assertFollowup(NONE);
    }
}
