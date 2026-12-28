package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HEADSTRONG;

class DiscardRandomSkillCardsEventProcessorTest extends EventTestHarness<DiscardRandomSkillCardsEvent> {

    @Test
    void shouldDiscardTheNumberOfCards() {
        draw(5);

        execute(new DiscardRandomSkillCardsEvent(1, 3));

        assertEquals(2, player(1).skillCards().size());
        assertEquals(3, politicsDeck.discardSize());
    }

    // "The current player discards 3 random Skill Cards": all of them, with fewer.
    @Test
    void shouldDiscardAllWhenThereAreFewer() {
        draw(2);

        execute(new DiscardRandomSkillCardsEvent(1, 3));

        assertNoSkillCards(1);
    }

    // Not a choice, so "Bait" and "Dradis Contact" don't make the player draw a Mutiny Card (rule A2.3.8.1).
    @Test
    void shouldNotFollowUp() {
        draw(2);

        execute(new DiscardRandomSkillCardsEvent(1, 2));
    }

    @Test
    void headstrongIsUsedWhereItMakesTheDiscardRandom() {
        player(1).character(LEE_APOLLO_ADAMA);
        draw(2);

        execute(new DiscardRandomSkillCardsEvent(1, 1, true));

        assertEquals(1, player(1).skillCards().size());
        assertTrue(game.turn().hasUsed(1, HEADSTRONG));
    }

    @Test
    void headstrongIsNotUsedWhereTheCardSaysRandom() {
        player(1).character(LEE_APOLLO_ADAMA);
        draw(2);

        execute(new DiscardRandomSkillCardsEvent(1, 1));

        assertFalse(game.turn().hasUsed(1, HEADSTRONG));
    }

    @Test
    void headstrongIsNotUsedWithoutACard() {
        player(1).character(LEE_APOLLO_ADAMA);

        execute(new DiscardRandomSkillCardsEvent(1, 1, true));

        assertFalse(game.turn().hasUsed(1, HEADSTRONG));
    }

    private void draw(int count) {
        ops.player(1).drawSkillCards(Collections.<SkillCardColor>nCopies(count, POLITICS));
    }
}
