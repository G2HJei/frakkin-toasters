package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.DeclareEmergencyEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.OfferPlayOrPassEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HOTSHOT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.INVESTIGATIVE_COMMITTEE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.POLITICAL_PROWESS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class DisclosureTest {

    @Test
    void aSecretAnswerShowsOnceItPlaysACardFaceUp() {
        val declareEmergency = new DeclareEmergencyEvent(1, new SkillCard(3, DECLARE_EMERGENCY));

        assertFalse(Disclosure.isSecret(declareEmergency));
        assertTrue(Disclosure.isPublic(declareEmergency));
        assertFalse(Disclosure.isSecret(new PoliticalProwessEvent(1, new SkillCard(6, POLITICAL_PROWESS), true)));
    }

    // Each of them would tell the table who was asked, and so who holds a card.
    @Test
    void aPassAnOfferACardFaceDownAndAnAbilityStaySecret() {
        assertTrue(Disclosure.isSecret(DeclareEmergencyEvent.decline(1)));
        assertTrue(Disclosure.isSecret(PoliticalProwessEvent.decline(1)));
        assertTrue(Disclosure.isSecret(new OfferPlayOrPassEvent(1, DECLARE_EMERGENCY)));
        assertTrue(Disclosure.isSecret(new PlayCardsBeforeSkillCheckEvent(1)));
        assertTrue(Disclosure.isSecret(new PlayCardsBeforeSkillCheckEvent(1, new SkillCard(3, INVESTIGATIVE_COMMITTEE))));
        assertTrue(Disclosure.isSecret(PlayInterruptCardEvent.play(1, new SkillCard(4, STRATEGIC_PLANNING))));
        assertTrue(Disclosure.isSecret(UseRollAbilityEvent.use(1, HOTSHOT)));
        assertFalse(Disclosure.isPublic(DeclareEmergencyEvent.decline(1)));
    }

    @Test
    void anEventThatIsNotSecretIsNot() {
        assertFalse(Disclosure.isSecret(new NoOpEvent(1)));
    }
}
