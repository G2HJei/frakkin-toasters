package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.ReligiousVisionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.*;

class CrisisPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2;
    private static final int ADAMA  = 3;

    private final CrisisPolicy policy = new CrisisPolicy();

    private Situation sections(int chooser, CrisisCard card) {
        return choose(chooser, new ChooseCrisisSectionEvent(chooser, card, TOP),
                new ChooseCrisisSectionEvent(chooser, card, BOTTOM));
    }

    private Followup chosen(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return situation.choose().options().get(((BotMove.Choose) proposal.move()).option());
    }

    private Section section(Situation situation) {
        return ((ChooseCrisisSectionEvent) ((Followup.Single) chosen(situation)).event()).section();
    }

    // "Food Shortage": lose 2 food, or lose 1 food and the President discards 5 Skill Cards (the table's rows).
    @Test
    void aHumanTakesTheSectionThatCostsTheHumansLeast() {
        assertEquals(TOP, section(sections(ROSLIN, FOOD_SHORTAGE)));

        food(2); // 2 less food empties it
        assertEquals(BOTTOM, section(sections(ROSLIN, FOOD_SHORTAGE)));
    }

    // "Admiral Grilled": a Politics and Leadership check, or a morale lost. With the table's hands the check is likely
    // to pass, yet at full morale the loss costs about one resource: the table keeps its cards. At 3 morale the loss is
    // really bad, and the check is the better section again.
    @Test
    void aHumanLeavesTheCheckForASectionThatCostsLittle() {
        for (int player = 1; player <= 4; player++) {
            hand(player, new SkillCard(5, SkillCardType.CONSOLIDATE_POWER), new SkillCard(5, SkillCardType.EXECUTIVE_ORDER),
                    new SkillCard(5, SkillCardType.CONSOLIDATE_POWER), new SkillCard(5, SkillCardType.EXECUTIVE_ORDER));
        }
        assertEquals(BOTTOM, section(sections(GAETA, ADMIRAL_GRILLED)));

        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 3);
        assertEquals(TOP, section(sections(GAETA, ADMIRAL_GRILLED)));
    }

    // At 8 food the two sections of "Food Shortage" are close: a judgment call nobody holds against him.
    @Test
    void aHiddenCylonTakesTheWorseSectionWhileTheGapLooksLikeAJudgmentCall() {
        hiddenCylon(ROSLIN);

        assertEquals(BOTTOM, section(sections(ROSLIN, FOOD_SHORTAGE)));
    }

    // "A Verdict of Guilty": the current player is executed and the fleet loses morale, or the fleet loses 2 fuel.
    @Test
    void aHiddenCylonTakesTheBetterSectionWhereTheWorseWouldGiveHimAway() {
        hiddenCylon(ADAMA);

        assertEquals(BOTTOM, section(sections(ADAMA, A_VERDICT_OF_GUILTY)));
    }

    @Test
    void aHiddenCylonTakesTheWorseSectionWhenItDecidesTheGame() {
        hiddenCylon(ROSLIN);
        food(2);

        assertEquals(TOP, section(sections(ROSLIN, FOOD_SHORTAGE)));
    }

    // "Religious Visions": she resolves one of two Crisis Cards and puts the other at the bottom, unseen.
    @Test
    void religiousVisionsResolvesTheCardBetterForTheHumansOrWorseForACylon() {
        food(2);
        val situation = choose(ROSLIN, new ReligiousVisionsEvent(ROSLIN, FOOD_SHORTAGE, AMBUSHED_BY_THE_PRESS),
                new ReligiousVisionsEvent(ROSLIN, AMBUSHED_BY_THE_PRESS, FOOD_SHORTAGE));
        assertEquals(AMBUSHED_BY_THE_PRESS, played(situation));

        hiddenCylon(ROSLIN);
        assertEquals(FOOD_SHORTAGE, played(choose(ROSLIN,
                new ReligiousVisionsEvent(ROSLIN, FOOD_SHORTAGE, AMBUSHED_BY_THE_PRESS),
                new ReligiousVisionsEvent(ROSLIN, AMBUSHED_BY_THE_PRESS, FOOD_SHORTAGE))));
    }

    // "Food Shortage" at 8 food: 2 food, or 1 and the President discards 5 Skill Cards. A hand the limit would cut
    // anyway gives the cards.
    @Test
    void aFullHandDiscardsRatherThanLoseAResource() {
        assertEquals(TOP, section(sections(ROSLIN, FOOD_SHORTAGE)));

        for (int card = 0; card < 10; card++) {
            hand(ROSLIN, new SkillCard(2, SkillCardType.REPAIR));
        }
        assertEquals(BOTTOM, section(sections(ROSLIN, FOOD_SHORTAGE)));
    }

    // "Earth in Ruins": its check, or 1 food and the current player draws a Mutiny Card. With a Mutiny Card in his hand
    // already, the draw would send Gaeta to the "Brig".
    @Test
    void theCurrentPlayerDoesntDrawHimselfIntoTheBrig() {
        val outcomes = new Outcomes(sections(GAETA, EARTH_IN_RUINS));
        val holding = outcomes.section(EARTH_IN_RUINS, BOTTOM);

        player(GAETA).<MutinyCard>pile(PlayerPile.MUTINY).addOnTop(MutinyCard.SEND_A_MESSAGE);
        val overflowing = new Outcomes(sections(GAETA, EARTH_IN_RUINS));
        assertTrue(overflowing.section(EARTH_IN_RUINS, BOTTOM) < holding - Outcomes.SELF_TO_BRIG);
        assertEquals(TOP, section(sections(GAETA, EARTH_IN_RUINS)));
    }

    private CrisisCard played(Situation situation) {
        return ((ReligiousVisionsEvent) ((Followup.Single) chosen(situation)).event()).crisisCardToPlay();
    }
}
