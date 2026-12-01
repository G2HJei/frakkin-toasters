package xyz.zlatanov.frakkintoasters.projection;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HOTSHOT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.INVESTIGATIVE_COMMITTEE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class DisclosureTest {

    // Each of them would tell the table who was asked, and so who holds a card.
    @Test
    void aPassACardFaceDownAndAnAbilityStaySecret() {
        assertTrue(Disclosure.isSecret(PlayInterruptCardEvent.pass(1)));
        assertTrue(Disclosure.isSecret(new PlayCardsBeforeSkillCheckEvent(1)));
        assertTrue(Disclosure.isSecret(new PlayCardsBeforeSkillCheckEvent(1, new SkillCard(3, INVESTIGATIVE_COMMITTEE))));
        assertTrue(Disclosure.isSecret(PlayInterruptCardEvent.play(1, new SkillCard(4, STRATEGIC_PLANNING))));
        assertTrue(Disclosure.isSecret(UseRollAbilityEvent.use(1, HOTSHOT)));
        assertFalse(Disclosure.isPublic(PlayInterruptCardEvent.pass(1)));
    }

    // "Political Prowess" shows its choice once its window revealed the card.
    @Test
    void anEventThatIsNotSecretIsNot() {
        assertFalse(Disclosure.isSecret(new NoOpEvent(1)));
        assertTrue(Disclosure.isPublic(new PoliticalProwessEvent(1, true)));
    }
}
