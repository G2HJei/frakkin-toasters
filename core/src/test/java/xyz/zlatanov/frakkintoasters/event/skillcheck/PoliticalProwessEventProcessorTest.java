package xyz.zlatanov.frakkintoasters.event.skillcheck;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.POWER_FAILURE;

// The choice of the player whose "Political Prowess" stood in its interrupt window, which discarded the card.
class PoliticalProwessEventProcessorTest extends EventTestHarness<PoliticalProwessEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
    }

    @Test
    void shouldAutomaticallyPass() {
        game.startSkillCheck(ADMIRALS_QUARTERS);

        execute(new PoliticalProwessEvent(1, true));

        assertEquals(PASS, game.activeSkillCheck().result()); // MakeSkillCheckEvent skips the check
    }

    @Test
    void shouldAutomaticallyFail() {
        game.startSkillCheck(ADMIRALS_QUARTERS);

        execute(new PoliticalProwessEvent(1, false));

        assertEquals(FAIL, game.activeSkillCheck().result());
    }

    @Test
    void shouldNotAllowSkillCheckNotTriggeredByLocation() {
        game.startSkillCheck(POWER_FAILURE);
        assertInvalid(new PoliticalProwessEvent(1, true));
    }

    @Test
    void shouldNotAllowAfterResultIsDetermined() {
        game.startSkillCheck(ADMIRALS_QUARTERS).result(FAIL);
        assertInvalid(new PoliticalProwessEvent(1, true));
    }

    // "Play before making a skill check triggered by a location."
    @Test
    void canBePlayedOnlyBeforeAnyCardIsPlayedOnALocationsCheck() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        assertTrue(PoliticalProwessEventProcessor.canPlay(game));

        game.activeSkillCheck().playedBefore(2, List.of(new SkillCard(3, INVESTIGATIVE_COMMITTEE)));
        assertFalse(PoliticalProwessEventProcessor.canPlay(game));

        game.startSkillCheck(ADMIRALS_QUARTERS).cards().addOnTop(new SkillCard(3, DECLARE_EMERGENCY));
        assertFalse(PoliticalProwessEventProcessor.canPlay(game));

        game.startSkillCheck(ADMIRALS_QUARTERS).matchingPile().addOnTop(new SkillCard(3, DECLARE_EMERGENCY));
        assertFalse(PoliticalProwessEventProcessor.canPlay(game));

        game.startSkillCheck(POWER_FAILURE);
        assertFalse(PoliticalProwessEventProcessor.canPlay(game));
        assertInvalid(new PoliticalProwessEvent(1, true));
    }
}
