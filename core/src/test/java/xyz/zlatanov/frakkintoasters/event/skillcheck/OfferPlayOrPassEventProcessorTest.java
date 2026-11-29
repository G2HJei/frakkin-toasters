package xyz.zlatanov.frakkintoasters.event.skillcheck;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;

class OfferPlayOrPassEventProcessorTest extends EventTestHarness<OfferPlayOrPassEvent> {

    private static final SkillCard DECLARE_EMERGENCY_3 = new SkillCard(3, DECLARE_EMERGENCY);

    private SkillCheck skillCheck;

    @BeforeEach
    void setUp() {
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(LAURA_ROSLIN);
        skillCheck = game.startSkillCheck(ADMIRALS_QUARTERS).totalStrength(5);
    }

    // He answers with the card's event, its pass without the card, and the others don't learn he is asked.
    @Test
    void aHolderIsAskedInSecret() {
        player(1).gainSkillCards(DECLARE_EMERGENCY_3);

        execute(new OfferPlayOrPassEvent(1, DECLARE_EMERGENCY));

        assertFollowup(single(new PlayerDecisionEvent<>(1, DeclareEmergencyEvent.class)));
    }

    // The offer is secret, so not asking him tells the table nothing (F-7c295f).
    @Test
    void aPlayerWithoutTheCardIsNotAsked() {
        player(2).gainSkillCards(new SkillCard(1, REPAIR));

        execute(new OfferPlayOrPassEvent(2, DECLARE_EMERGENCY));

        assertFollowup(Followup.NONE);
    }

    // The offer is built when he is asked: a "Declare Emergency" another player played first leaves him nothing to play.
    @Test
    void aCardThatCanNoLongerBePlayedIsNotOffered() {
        player(1).gainSkillCards(DECLARE_EMERGENCY_3);
        skillCheck.declareEmergency();

        execute(new OfferPlayOrPassEvent(1, DECLARE_EMERGENCY));

        assertFollowup(Followup.NONE);
    }

    @Test
    void onlyForTheCardsPlayedOrPassed() {
        assertInvalid(new OfferPlayOrPassEvent(1, REPAIR));
    }

    @Test
    void notForNoCard() {
        assertInvalid(new OfferPlayOrPassEvent(1, null));
    }
}
